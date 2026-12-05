-- =====================================================================
-- Base de datos completa del sistema de inventario (PostgreSQL 16)
-- Generada el 05/12/2026 con scripts/exportar-base.sh a partir de la base 'inventario_exportacion'.
--
-- Contiene: las tablas, índices, funciones y disparadores de las migraciones
-- V1 a V4 (src/main/resources/db/migration), los datos de demostración
-- (src/main/resources/db/demo) y el historial de Flyway.
--
-- La aplicación NO necesita este archivo: crea y actualiza la base sola con
-- Flyway al arrancar. Sirve para revisar la base completa o para cargarla a
-- mano en una base VACÍA, con psql o con la herramienta de consultas de pgAdmin:
--   createdb inventario  &&  psql -d inventario -f base-de-datos/inventario_completo.sql
--
-- Solo para desarrollo: incluye los usuarios de demostración (lperez,
-- dmorales, cruiz y mtorres; contraseña Tienda2026) y las fechas de los
-- datos quedan fijas en el día en que se generó el archivo.
-- =====================================================================

--
-- PostgreSQL database dump
--


-- Dumped from database version 16.16
-- Dumped by pg_dump version 16.16

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: fn_lote_evento_agotamiento(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_lote_evento_agotamiento() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_existencia NUMERIC(14,2);
BEGIN
    SELECT coalesce(sum(cantidad_actual), 0) INTO v_existencia
      FROM lote
     WHERE producto_id = NEW.producto_id
       AND estado = 'VIGENTE';

    IF v_existencia = 0 THEN
        INSERT INTO evento_agotamiento (producto_id, inicio)
        VALUES (NEW.producto_id, now())
        ON CONFLICT (producto_id) WHERE fin IS NULL DO NOTHING;
    ELSE
        UPDATE evento_agotamiento
           SET fin = now()
         WHERE producto_id = NEW.producto_id
           AND fin IS NULL;
    END IF;
    RETURN NULL;
END;
$$;


--
-- Name: fn_lote_proteger_existencia(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_lote_proteger_existencia() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.cantidad_actual <> 0 THEN
            RAISE EXCEPTION 'Un lote nuevo empieza con existencia 0: registre su entrada como movimiento'
                USING ERRCODE = 'IN004';
        END IF;
    ELSIF NEW.cantidad_actual IS DISTINCT FROM OLD.cantidad_actual
          AND coalesce(current_setting('inventario.movimiento_en_curso', true), 'no') <> 'si' THEN
        RAISE EXCEPTION 'La existencia del lote % solo cambia registrando un movimiento', OLD.id
            USING ERRCODE = 'IN004';
    END IF;
    RETURN NEW;
END;
$$;


--
-- Name: fn_movimiento_aplicar(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_movimiento_aplicar() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_lote    lote%ROWTYPE;
    v_rol     VARCHAR(20);
    v_delta   NUMERIC(12,2);
    v_nueva   NUMERIC(12,2);
    v_estado  VARCHAR(15);
BEGIN
    IF NEW.cantidad IS NULL OR NEW.cantidad <= 0 THEN
        RAISE EXCEPTION 'La cantidad del movimiento debe ser mayor que cero'
            USING ERRCODE = 'check_violation';
    END IF;

    -- Bloquea el lote para que dos operaciones simultáneas no lo descuenten a la vez.
    SELECT * INTO v_lote FROM lote WHERE id = NEW.lote_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'El lote % no existe', NEW.lote_id
            USING ERRCODE = 'foreign_key_violation';
    END IF;

    CASE NEW.tipo
        WHEN 'ENTRADA' THEN
            IF EXISTS (SELECT 1 FROM movimiento WHERE lote_id = NEW.lote_id AND tipo = 'ENTRADA') THEN
                RAISE EXCEPTION 'El lote % ya tiene registrada su entrada', NEW.lote_id
                    USING ERRCODE = 'IN005';
            END IF;
            IF NEW.cantidad <> v_lote.cantidad_inicial THEN
                RAISE EXCEPTION 'La entrada (%) debe ser igual a la cantidad inicial del lote (%)',
                    NEW.cantidad, v_lote.cantidad_inicial
                    USING ERRCODE = 'IN005';
            END IF;
            v_delta := NEW.cantidad;

        WHEN 'SALIDA_VENTA' THEN
            -- RN-01 y RN-03: solo se vende de lotes vigentes.
            IF v_lote.estado <> 'VIGENTE' THEN
                RAISE EXCEPTION 'El lote % está en estado % y no se puede vender', NEW.lote_id, v_lote.estado
                    USING ERRCODE = 'IN002';
            END IF;
            v_delta := -NEW.cantidad;

        WHEN 'BAJA_VENCIMIENTO', 'BAJA_DANO', 'BAJA_OTRO' THEN
            -- RN-03: un lote vencido solo sale por baja por vencimiento.
            IF v_lote.estado = 'VENCIDO' AND NEW.tipo <> 'BAJA_VENCIMIENTO' THEN
                RAISE EXCEPTION 'El lote % está vencido: solo admite baja por vencimiento', NEW.lote_id
                    USING ERRCODE = 'IN002';
            END IF;
            IF NEW.tipo = 'BAJA_VENCIMIENTO' AND v_lote.fecha_vencimiento IS NULL THEN
                RAISE EXCEPTION 'El lote % no tiene fecha de vencimiento', NEW.lote_id
                    USING ERRCODE = 'IN002';
            END IF;
            v_delta := -NEW.cantidad;

        WHEN 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO' THEN
            -- RF-18: los ajustes son exclusivos del administrador.
            SELECT rol INTO v_rol FROM usuario WHERE id = NEW.usuario_id;
            IF v_rol IS DISTINCT FROM 'ADMIN' THEN
                RAISE EXCEPTION 'Solo el administrador registra ajustes de inventario'
                    USING ERRCODE = 'IN006';
            END IF;
            v_delta := CASE WHEN NEW.tipo = 'AJUSTE_POSITIVO' THEN NEW.cantidad ELSE -NEW.cantidad END;

        ELSE
            RAISE EXCEPTION 'Tipo de movimiento no válido: %', NEW.tipo
                USING ERRCODE = 'check_violation';
    END CASE;

    -- RN-02: ninguna operación deja existencia negativa.
    v_nueva := v_lote.cantidad_actual + v_delta;
    IF v_nueva < 0 THEN
        RAISE EXCEPTION 'Existencia insuficiente en el lote %: disponible %, solicitado %',
            NEW.lote_id, v_lote.cantidad_actual, NEW.cantidad
            USING ERRCODE = 'IN001';
    END IF;

    -- RN-09: AGOTADO si llegó a cero por ventas, DADO_DE_BAJA si fue por bajas.
    v_estado := v_lote.estado;
    IF v_nueva = 0 THEN
        v_estado := CASE
            WHEN NEW.tipo IN ('BAJA_VENCIMIENTO', 'BAJA_DANO', 'BAJA_OTRO') THEN 'DADO_DE_BAJA'
            WHEN v_lote.estado = 'VENCIDO' THEN 'DADO_DE_BAJA'
            ELSE 'AGOTADO'
        END;
    ELSIF v_lote.estado IN ('AGOTADO', 'DADO_DE_BAJA') THEN
        -- Un ajuste positivo devuelve existencia a un lote que estaba en cero.
        v_estado := 'VIGENTE';
    END IF;

    PERFORM set_config('inventario.movimiento_en_curso', 'si', true);
    UPDATE lote
       SET cantidad_actual = v_nueva,
           estado = v_estado,
           version = version + 1
     WHERE id = NEW.lote_id;
    PERFORM set_config('inventario.movimiento_en_curso', 'no', true);

    RETURN NEW;
END;
$$;


--
-- Name: fn_movimiento_inmutable(); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.fn_movimiento_inmutable() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    RAISE EXCEPTION 'Los movimientos no se modifican ni se eliminan: corrija con un ajuste'
        USING ERRCODE = 'IN003';
    RETURN NULL;
END;
$$;


--
-- Name: marcar_lotes_vencidos(date); Type: FUNCTION; Schema: public; Owner: -
--

CREATE FUNCTION public.marcar_lotes_vencidos(p_hoy date) RETURNS integer
    LANGUAGE plpgsql
    AS $$
DECLARE
    v_marcados INTEGER;
BEGIN
    UPDATE lote
       SET estado = 'VENCIDO'
     WHERE estado = 'VIGENTE'
       AND fecha_vencimiento < p_hoy;
    GET DIAGNOSTICS v_marcados = ROW_COUNT;
    RETURN v_marcados;
END;
$$;


SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: categoria; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.categoria (
    id bigint NOT NULL,
    nombre character varying(60) NOT NULL,
    activa boolean DEFAULT true NOT NULL
);


--
-- Name: categoria_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.categoria ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.categoria_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: evento_agotamiento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.evento_agotamiento (
    id bigint NOT NULL,
    producto_id bigint NOT NULL,
    inicio timestamp with time zone NOT NULL,
    fin timestamp with time zone,
    solicitudes_no_atendidas integer DEFAULT 0 NOT NULL,
    CONSTRAINT ck_evento_agotamiento_fechas CHECK (((fin IS NULL) OR (fin >= inicio))),
    CONSTRAINT ck_evento_agotamiento_solicitudes CHECK ((solicitudes_no_atendidas >= 0))
);


--
-- Name: evento_agotamiento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.evento_agotamiento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.evento_agotamiento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: flyway_schema_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.flyway_schema_history (
    installed_rank integer NOT NULL,
    version character varying(50),
    description character varying(200) NOT NULL,
    type character varying(20) NOT NULL,
    script character varying(1000) NOT NULL,
    checksum integer,
    installed_by character varying(100) NOT NULL,
    installed_on timestamp without time zone DEFAULT now() NOT NULL,
    execution_time integer NOT NULL,
    success boolean NOT NULL
);


--
-- Name: lote; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.lote (
    id bigint NOT NULL,
    producto_id bigint NOT NULL,
    proveedor_id bigint,
    codigo_lote character varying(40),
    fecha_vencimiento date,
    fecha_ingreso timestamp with time zone DEFAULT now() NOT NULL,
    cantidad_inicial numeric(12,2) NOT NULL,
    cantidad_actual numeric(12,2) DEFAULT 0 NOT NULL,
    costo_unitario numeric(12,0),
    estado character varying(15) DEFAULT 'VIGENTE'::character varying NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT ck_lote_cantidad_actual CHECK ((cantidad_actual >= (0)::numeric)),
    CONSTRAINT ck_lote_cantidad_inicial CHECK ((cantidad_inicial > (0)::numeric)),
    CONSTRAINT ck_lote_costo CHECK (((costo_unitario IS NULL) OR (costo_unitario >= (0)::numeric))),
    CONSTRAINT ck_lote_estado CHECK (((estado)::text = ANY ((ARRAY['VIGENTE'::character varying, 'AGOTADO'::character varying, 'VENCIDO'::character varying, 'DADO_DE_BAJA'::character varying])::text[])))
);


--
-- Name: lote_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.lote ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.lote_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: movimiento; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.movimiento (
    id bigint NOT NULL,
    lote_id bigint NOT NULL,
    tipo character varying(20) NOT NULL,
    cantidad numeric(12,2) NOT NULL,
    referencia uuid NOT NULL,
    movimiento_origen_id bigint,
    observacion character varying(255),
    usuario_id bigint NOT NULL,
    fecha_hora timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_movimiento_cantidad CHECK ((cantidad > (0)::numeric)),
    CONSTRAINT ck_movimiento_observacion CHECK ((((tipo)::text <> ALL ((ARRAY['BAJA_OTRO'::character varying, 'AJUSTE_POSITIVO'::character varying, 'AJUSTE_NEGATIVO'::character varying])::text[])) OR (length(btrim((COALESCE(observacion, ''::character varying))::text)) > 0))),
    CONSTRAINT ck_movimiento_tipo CHECK (((tipo)::text = ANY ((ARRAY['ENTRADA'::character varying, 'SALIDA_VENTA'::character varying, 'BAJA_VENCIMIENTO'::character varying, 'BAJA_DANO'::character varying, 'BAJA_OTRO'::character varying, 'AJUSTE_POSITIVO'::character varying, 'AJUSTE_NEGATIVO'::character varying])::text[])))
);


--
-- Name: movimiento_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.movimiento ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.movimiento_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: parametro_sistema; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.parametro_sistema (
    clave character varying(60) NOT NULL,
    valor character varying(255) NOT NULL,
    descripcion character varying(255)
);


--
-- Name: producto; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.producto (
    id bigint NOT NULL,
    codigo character varying(40) NOT NULL,
    nombre character varying(120) NOT NULL,
    categoria_id bigint NOT NULL,
    proveedor_id bigint,
    unidad_medida character varying(5) NOT NULL,
    stock_minimo numeric(12,2) DEFAULT 0 NOT NULL,
    perecedero boolean DEFAULT true NOT NULL,
    alta_rotacion boolean DEFAULT false NOT NULL,
    precio_venta numeric(12,0),
    activo boolean DEFAULT true NOT NULL,
    CONSTRAINT ck_producto_precio CHECK (((precio_venta IS NULL) OR (precio_venta >= (0)::numeric))),
    CONSTRAINT ck_producto_stock_minimo CHECK ((stock_minimo >= (0)::numeric)),
    CONSTRAINT ck_producto_unidad CHECK (((unidad_medida)::text = ANY ((ARRAY['UND'::character varying, 'KG'::character varying, 'LB'::character varying, 'L'::character varying])::text[])))
);


--
-- Name: producto_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.producto ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.producto_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: proveedor; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.proveedor (
    id bigint NOT NULL,
    nombre character varying(120) NOT NULL,
    documento character varying(30),
    telefono character varying(30),
    contacto character varying(120),
    activo boolean DEFAULT true NOT NULL
);


--
-- Name: proveedor_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.proveedor ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.proveedor_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: usuario; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuario (
    id bigint NOT NULL,
    nombre_completo character varying(120) NOT NULL,
    username character varying(40) NOT NULL,
    password_hash character varying(100) NOT NULL,
    rol character varying(20) NOT NULL,
    activo boolean DEFAULT true NOT NULL,
    debe_cambiar_clave boolean DEFAULT true NOT NULL,
    creado_en timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_usuario_rol CHECK (((rol)::text = ANY ((ARRAY['ADMIN'::character varying, 'OPERADOR'::character varying])::text[]))),
    CONSTRAINT ck_usuario_username_sin_espacios CHECK (((username)::text !~ '\s'::text))
);


--
-- Name: usuario_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.usuario ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.usuario_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Data for Name: categoria; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (1, 'Lácteos y huevos', true);
INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (2, 'Panadería', true);
INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (3, 'Granos y abarrotes', true);
INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (4, 'Bebidas', true);
INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (5, 'Aseo y hogar', true);
INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (6, 'Carnes frías', true);
INSERT INTO public.categoria (id, nombre, activa) OVERRIDING SYSTEM VALUE VALUES (7, 'Frutas y verduras', true);


--
-- Data for Name: evento_agotamiento; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.evento_agotamiento (id, producto_id, inicio, fin, solicitudes_no_atendidas) OVERRIDING SYSTEM VALUE VALUES (6, 1, '2026-11-14 23:30:00+00', '2026-11-16 12:30:00+00', 4);
INSERT INTO public.evento_agotamiento (id, producto_id, inicio, fin, solicitudes_no_atendidas) OVERRIDING SYSTEM VALUE VALUES (7, 4, '2026-12-03 23:00:00+00', NULL, 3);
INSERT INTO public.evento_agotamiento (id, producto_id, inicio, fin, solicitudes_no_atendidas) OVERRIDING SYSTEM VALUE VALUES (8, 5, '2026-11-16 00:00:00+00', '2026-11-22 11:30:00+00', 6);
INSERT INTO public.evento_agotamiento (id, producto_id, inicio, fin, solicitudes_no_atendidas) OVERRIDING SYSTEM VALUE VALUES (9, 13, '2026-11-22 22:00:00+00', '2026-11-24 14:00:00+00', 0);
INSERT INTO public.evento_agotamiento (id, producto_id, inicio, fin, solicitudes_no_atendidas) OVERRIDING SYSTEM VALUE VALUES (10, 16, '2026-12-03 21:00:00+00', NULL, 1);


--
-- Data for Name: flyway_schema_history; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES (1, '1', 'esquema inicial', 'SQL', 'V1__esquema_inicial.sql', 801140987, 'inventario', '2026-12-05 03:06:56.143293', 180, true);
INSERT INTO public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES (2, '2', 'disparadores', 'SQL', 'V2__disparadores.sql', -1434278714, 'inventario', '2026-12-05 03:06:56.366671', 15, true);
INSERT INTO public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES (3, '3', 'datos iniciales', 'SQL', 'V3__datos_iniciales.sql', 1347294575, 'inventario', '2026-12-05 03:06:56.41116', 5, true);
INSERT INTO public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES (4, '4', 'solicitudes no atendidas', 'SQL', 'V4__solicitudes_no_atendidas.sql', -1772155787, 'inventario', '2026-12-05 03:06:56.432808', 5, true);
INSERT INTO public.flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, installed_on, execution_time, success) VALUES (5, NULL, 'datos de demostracion', 'SQL', 'R__datos_de_demostracion.sql', -1931232656, 'inventario', '2026-12-05 03:06:56.452197', 154, true);


--
-- Data for Name: lote; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (1, 1, 1, 'LCH-01', '2026-11-08', '2026-11-01 12:30:00+00', 30.00, 0.00, 3400, 'DADO_DE_BAJA', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (2, 1, 1, 'LCH-02', '2026-11-17', '2026-11-08 12:30:00+00', 30.00, 0.00, 3450, 'AGOTADO', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (3, 1, 1, 'LCH-03', '2026-11-26', '2026-11-16 12:30:00+00', 36.00, 0.00, 3450, 'DADO_DE_BAJA', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (4, 1, 1, 'LCH-04', '2026-12-07', '2026-11-25 12:30:00+00', 30.00, 6.00, 3500, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (5, 1, 1, 'LCH-05', '2026-12-17', '2026-12-04 13:00:00+00', 4.00, 4.00, 3500, 'VIGENTE', 1);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (6, 4, 4, 'HUE-01', '2026-12-03', '2026-11-05 13:00:00+00', 12.00, 0.00, 13500, 'AGOTADO', 6);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (7, 4, 4, 'HUE-02', '2026-12-21', '2026-11-21 13:00:00+00', 12.00, 0.00, 13800, 'AGOTADO', 6);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (8, 5, 3, 'PAN-01', '2026-11-14', '2026-11-07 11:30:00+00', 20.00, 0.00, 3600, 'DADO_DE_BAJA', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (9, 5, 3, 'PAN-02', '2026-11-29', '2026-11-22 11:30:00+00', 15.00, 0.00, 3600, 'DADO_DE_BAJA', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (11, 5, 3, 'PAN-04', '2026-12-11', '2026-12-04 11:30:00+00', 10.00, 10.00, 3700, 'VIGENTE', 1);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (10, 5, 3, 'PAN-03', '2026-12-06', '2026-11-29 11:30:00+00', 15.00, 3.00, 3700, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (12, 7, 5, 'ARZ-01', NULL, '2026-10-31 14:00:00+00', 50.00, 0.00, 3100, 'AGOTADO', 7);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (13, 7, 5, 'ARZ-02', NULL, '2026-11-20 14:00:00+00', 50.00, 18.00, 3200, 'VIGENTE', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (14, 13, 2, 'GCO-01', '2027-02-03', '2026-11-05 13:30:00+00', 48.00, 0.00, 4100, 'AGOTADO', 6);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (15, 13, 2, 'GCO-02', '2027-03-05', '2026-11-24 14:00:00+00', 24.00, 6.00, 4150, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (17, 2, 1, 'YOG-02', '2026-12-15', '2026-12-03 13:00:00+00', 6.00, 6.00, 5700, 'VIGENTE', 1);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (18, 3, 1, 'QSO-01', '2026-12-10', '2026-11-26 13:00:00+00', 8.00, 2.00, 7200, 'VIGENTE', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (19, 6, 3, 'ARE-01', '2026-12-08', '2026-12-01 11:30:00+00', 12.00, 7.00, 3000, 'VIGENTE', 3);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (20, 8, 5, 'FRJ-01', NULL, '2026-11-10 14:00:00+00', 30.00, 10.00, 4300, 'VIGENTE', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (21, 9, 5, 'AZU-01', NULL, '2026-11-15 14:00:00+00', 25.00, 4.50, 3300, 'VIGENTE', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (22, 10, 5, 'ACE-01', NULL, '2026-11-14 14:00:00+00', 12.00, 4.00, 10400, 'VIGENTE', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (23, 11, 5, 'PNL-01', NULL, '2026-11-17 14:00:00+00', 24.00, 10.00, 2600, 'VIGENTE', 5);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (24, 12, 5, 'CAF-01', '2027-04-04', '2026-11-09 14:00:00+00', 10.00, 5.00, 7400, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (25, 14, 2, 'AGU-01', '2027-10-01', '2026-11-20 14:00:00+00', 48.00, 18.00, 1100, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (26, 15, 5, 'JAB-01', NULL, '2026-11-11 14:00:00+00', 12.00, 6.00, 2800, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (27, 16, 5, 'PAP-01', NULL, '2026-11-13 14:00:00+00', 10.00, 0.00, 5900, 'AGOTADO', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (28, 17, 5, 'SAL-01', '2026-12-25', '2026-11-24 14:00:00+00', 6.00, 4.00, 6500, 'VIGENTE', 2);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (30, 18, NULL, 'TOM-02', '2026-12-09', '2026-12-04 11:30:00+00', 15.00, 15.00, 1700, 'VIGENTE', 1);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (31, 19, NULL, 'CEB-01', '2026-12-15', '2026-11-27 11:30:00+00', 15.00, 5.00, 1300, 'VIGENTE', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (16, 2, 1, 'YOG-01', '2026-12-02', '2026-11-19 13:00:00+00', 10.00, 5.00, 5600, 'VENCIDO', 4);
INSERT INTO public.lote (id, producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial, cantidad_actual, costo_unitario, estado, version) OVERRIDING SYSTEM VALUE VALUES (29, 18, NULL, 'TOM-01', '2026-12-04', '2026-11-30 11:30:00+00', 20.00, 8.50, 1600, 'VENCIDO', 3);


--
-- Data for Name: movimiento; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (1, 1, 'ENTRADA', 30.00, 'b4f109b0-90f5-4fd6-b338-5f6979b1f2ff', NULL, NULL, 1, '2026-11-01 12:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (2, 1, 'SALIDA_VENTA', 10.00, '95ba8d03-51f1-408d-9e2c-e81a38546669', NULL, NULL, 2, '2026-11-02 14:15:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (3, 1, 'SALIDA_VENTA', 12.00, '91b1180d-d376-4222-b71c-423602782cf5', NULL, NULL, 3, '2026-11-04 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (4, 1, 'SALIDA_VENTA', 6.00, '466f43c8-8f9a-4b3f-9a3c-7f6b7c5a0f7e', NULL, NULL, 2, '2026-11-06 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (5, 2, 'ENTRADA', 30.00, '4282af62-3e23-4b9e-83f1-57b811386abe', NULL, NULL, 1, '2026-11-08 12:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (6, 1, 'BAJA_VENCIMIENTO', 2.00, '8f54f32b-c02c-461b-af11-81713b75912d', NULL, NULL, 2, '2026-11-09 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (7, 2, 'SALIDA_VENTA', 12.00, 'f1a799e9-e1e9-4503-9d80-16e29edd37d1', NULL, NULL, 2, '2026-11-10 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (8, 2, 'SALIDA_VENTA', 10.00, '45fdb971-bc0b-4176-b173-bed4b972cda9', NULL, NULL, 3, '2026-11-12 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (9, 2, 'SALIDA_VENTA', 8.00, 'e9f263d4-620a-4314-8c03-ba25f35aceed', NULL, NULL, 2, '2026-11-14 23:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (10, 3, 'ENTRADA', 36.00, '1f59bea0-9d36-48be-abf8-3da9fdc9658f', NULL, NULL, 1, '2026-11-16 12:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (11, 3, 'SALIDA_VENTA', 14.00, '5c47bb18-31c3-4113-b080-4122f78142d4', NULL, NULL, 3, '2026-11-18 16:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (12, 3, 'SALIDA_VENTA', 12.00, '4e0b1559-c2f0-4749-bf75-02c180adbf5d', NULL, NULL, 2, '2026-11-21 21:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (13, 3, 'SALIDA_VENTA', 6.00, '59eacafc-1ef2-43a8-938f-7bf7880bb05c', NULL, NULL, 3, '2026-11-23 15:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (14, 4, 'ENTRADA', 30.00, '3e0fa1c6-e56e-4ac5-a5dc-555583c525cf', NULL, NULL, 1, '2026-11-25 12:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (15, 3, 'BAJA_VENCIMIENTO', 4.00, 'deee8a27-bf5e-4774-90bf-f965d23ac659', NULL, NULL, 2, '2026-11-27 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (16, 4, 'SALIDA_VENTA', 10.00, 'b74c53f1-3b0d-453b-b25b-902c53b21b38', NULL, NULL, 2, '2026-11-28 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (17, 4, 'SALIDA_VENTA', 8.00, '013da531-857a-4111-a81c-75c725cbd9d7', NULL, NULL, 3, '2026-11-30 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (18, 4, 'SALIDA_VENTA', 6.00, '673b7f01-858f-4149-b38c-c7eb5fcd0bb4', NULL, NULL, 2, '2026-12-03 16:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (19, 5, 'ENTRADA', 4.00, '827b6c9f-cd67-4796-a1b1-3bedf7bf9702', NULL, NULL, 3, '2026-12-04 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (20, 6, 'ENTRADA', 12.00, '3ceb3c91-2aeb-4162-8546-8e61a54a51b7', NULL, NULL, 1, '2026-11-05 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (21, 6, 'SALIDA_VENTA', 3.00, '476da0e0-2643-430d-bb1f-1994186a827c', NULL, NULL, 2, '2026-11-07 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (22, 6, 'SALIDA_VENTA', 3.00, '8481ec8d-33fb-4ff0-90fe-448b69a97f78', NULL, NULL, 3, '2026-11-11 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (23, 6, 'SALIDA_VENTA', 2.00, '2ae39456-45e0-454f-8c81-683dcbc19406', NULL, NULL, 2, '2026-11-15 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (24, 6, 'SALIDA_VENTA', 2.00, '8f3a408a-c623-4ced-a305-3379f40eda00', NULL, NULL, 3, '2026-11-19 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (25, 7, 'ENTRADA', 12.00, 'c83dcbe2-6ee0-4885-88e9-aa560faa6962', NULL, NULL, 1, '2026-11-21 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (26, 6, 'SALIDA_VENTA', 2.00, '8de0b415-506a-42c0-9631-5354be3f51ff', NULL, NULL, 2, '2026-11-23 15:15:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (27, 7, 'SALIDA_VENTA', 1.00, '8de0b415-506a-42c0-9631-5354be3f51ff', NULL, NULL, 2, '2026-11-23 15:15:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (28, 7, 'SALIDA_VENTA', 3.00, '569ff556-0b68-43f8-80cd-4c55a62a1c6b', NULL, NULL, 3, '2026-11-26 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (29, 7, 'SALIDA_VENTA', 3.00, '912a03e2-642c-43ee-9119-7fd7cb52d23c', NULL, NULL, 2, '2026-11-29 14:45:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (30, 7, 'SALIDA_VENTA', 3.00, '0c331490-3fd0-45eb-83c7-2ea7595bf67b', NULL, NULL, 3, '2026-12-01 23:15:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (31, 7, 'SALIDA_VENTA', 2.00, '96e824c7-de4d-4850-865e-8434dd079e28', NULL, NULL, 2, '2026-12-03 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (32, 8, 'ENTRADA', 20.00, 'be81aea6-0423-4482-94a8-34b840eee266', NULL, NULL, 3, '2026-11-07 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (33, 8, 'SALIDA_VENTA', 6.00, '738f5af2-a47f-4f83-9075-79be94109f36', NULL, NULL, 2, '2026-11-08 13:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (34, 8, 'SALIDA_VENTA', 6.00, 'a488b20f-d472-4eac-8c9d-24c7413258db', NULL, NULL, 3, '2026-11-10 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (35, 8, 'SALIDA_VENTA', 5.00, 'fb29a1fd-f8dd-4a3e-8a21-230724621cfa', NULL, NULL, 2, '2026-11-12 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (36, 8, 'BAJA_VENCIMIENTO', 3.00, 'c29240f3-f85d-4347-9f81-5ded88d57e8b', NULL, NULL, 2, '2026-11-16 00:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (37, 9, 'ENTRADA', 15.00, '823d0205-69e4-43cd-b927-f0b3f46d3550', NULL, NULL, 3, '2026-11-22 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (38, 9, 'SALIDA_VENTA', 5.00, 'a6577b09-9773-4225-873d-b82e738533ca', NULL, NULL, 2, '2026-11-23 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (39, 9, 'SALIDA_VENTA', 4.00, 'd96b14b4-053a-45c3-a6c8-a3cb3075d9b4', NULL, NULL, 3, '2026-11-25 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (40, 9, 'SALIDA_VENTA', 4.00, '8e52e965-1e62-4f45-9542-d84c5a53371f', NULL, NULL, 2, '2026-11-27 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (41, 10, 'ENTRADA', 15.00, 'e53a3452-d339-4d98-8862-e44403e47d06', NULL, NULL, 3, '2026-11-29 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (42, 9, 'BAJA_VENCIMIENTO', 2.00, '0a37ef32-c528-4148-8486-7caea7616187', NULL, NULL, 2, '2026-11-30 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (43, 10, 'SALIDA_VENTA', 4.00, '59360285-e0eb-4da8-b0a0-6bc88b6d53d9', NULL, NULL, 3, '2026-11-30 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (44, 10, 'SALIDA_VENTA', 5.00, '19bcfff6-02d4-422a-9957-d7e6a18a220f', NULL, NULL, 2, '2026-12-02 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (45, 11, 'ENTRADA', 10.00, '68f4179e-7f57-440c-a6dc-0bf2e0262c0a', NULL, NULL, 3, '2026-12-04 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (46, 10, 'SALIDA_VENTA', 3.00, '8f1d0007-1f71-4989-8892-80fce9509467', NULL, NULL, 3, '2026-12-04 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (47, 12, 'ENTRADA', 50.00, '215f1688-bd46-4c70-af48-f3512bc67188', NULL, NULL, 1, '2026-10-31 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (48, 12, 'SALIDA_VENTA', 8.50, '1e1fee1f-e9b8-4058-9b88-610c855211ec', NULL, NULL, 2, '2026-11-03 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (49, 12, 'SALIDA_VENTA', 10.00, '349f7b5e-3c2f-4b1d-8318-f0a0c3f6d879', NULL, NULL, 3, '2026-11-07 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (50, 12, 'SALIDA_VENTA', 9.50, '8d577cba-8070-4d0f-96ac-fad88dc1f794', NULL, NULL, 2, '2026-11-11 16:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (51, 12, 'SALIDA_VENTA', 12.00, 'b3771517-c23e-4eb0-97af-b9c12876bd14', NULL, NULL, 3, '2026-11-15 23:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (52, 12, 'SALIDA_VENTA', 7.50, '61c98027-7893-4467-a9ca-6fe00e04fa4b', NULL, NULL, 2, '2026-11-19 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (53, 13, 'ENTRADA', 50.00, 'facd4183-2a28-466b-85da-f141e0f68236', NULL, NULL, 1, '2026-11-20 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (54, 12, 'SALIDA_VENTA', 2.50, '809cd171-5a57-4b93-ac60-1a40a25fdc20', NULL, NULL, 3, '2026-11-23 21:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (55, 13, 'SALIDA_VENTA', 3.50, '809cd171-5a57-4b93-ac60-1a40a25fdc20', NULL, NULL, 3, '2026-11-23 21:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (56, 13, 'SALIDA_VENTA', 10.00, '3328f5ba-9697-4808-b424-37b9e5f88d02', NULL, NULL, 2, '2026-11-27 15:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (57, 13, 'SALIDA_VENTA', 11.50, 'd3825c8d-5f5c-49ac-8ae2-acc7d612a0bb', NULL, NULL, 3, '2026-12-01 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (58, 13, 'SALIDA_VENTA', 7.00, 'ac198b1c-cb37-4aac-bd45-2189f5f82eb3', NULL, NULL, 2, '2026-12-04 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (59, 14, 'ENTRADA', 48.00, '2cb8e864-6917-4206-88fb-0d0d3cba0c40', NULL, NULL, 1, '2026-11-05 13:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (60, 14, 'SALIDA_VENTA', 12.00, 'fba9706b-3c40-438b-8f8a-48b000cd5b96', NULL, NULL, 3, '2026-11-07 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (61, 14, 'SALIDA_VENTA', 10.00, '94e04aad-1044-41ef-b4d5-da6578bc5e4b', NULL, NULL, 2, '2026-11-11 16:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (62, 14, 'SALIDA_VENTA', 12.00, '54108c91-f4be-4999-8072-b5718b1129d8', NULL, NULL, 3, '2026-11-14 23:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (63, 14, 'SALIDA_VENTA', 8.00, 'a4c62941-6f40-4d2a-9094-28d8124a9aef', NULL, NULL, 2, '2026-11-18 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (64, 14, 'SALIDA_VENTA', 6.00, '37b1f877-5dfc-416e-b2a2-c17676747965', NULL, NULL, 3, '2026-11-22 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (65, 15, 'ENTRADA', 24.00, '57c1eca9-370c-40e8-81d3-28f8435e20da', NULL, NULL, 1, '2026-11-24 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (66, 15, 'SALIDA_VENTA', 8.00, '1db2aed9-ba22-445e-b261-f86b6d6bbf4b', NULL, NULL, 2, '2026-11-27 16:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (67, 15, 'SALIDA_VENTA', 6.00, 'bc8efd53-7f13-43dc-82b2-6d85ec482414', NULL, NULL, 3, '2026-12-01 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (68, 15, 'SALIDA_VENTA', 4.00, 'b0f1f2ac-9c02-48d7-b25e-1c4b7dad65c6', NULL, NULL, 2, '2026-12-04 17:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (69, 16, 'ENTRADA', 10.00, '6d2ed65c-7a8a-49bf-8d7b-46e5bd24cfd7', NULL, NULL, 1, '2026-11-19 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (70, 16, 'SALIDA_VENTA', 2.00, 'd083d11e-29a5-4fa5-b1e2-8cb04aa87f98', NULL, NULL, 2, '2026-11-21 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (71, 16, 'SALIDA_VENTA', 2.00, 'a07086a6-7cda-4838-a5fc-a6e2b37b23ae', NULL, NULL, 3, '2026-11-25 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (72, 16, 'SALIDA_VENTA', 1.00, 'd1ee9e33-88fc-43ce-bd54-a9f85606e5cb', NULL, NULL, 2, '2026-11-29 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (73, 17, 'ENTRADA', 6.00, 'acab3173-6a3c-412f-b7fa-a73e71274844', NULL, NULL, 1, '2026-12-03 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (74, 18, 'ENTRADA', 8.00, '1d1b7396-f19d-415d-b1d0-b0a247e84817', NULL, NULL, 1, '2026-11-26 13:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (75, 18, 'SALIDA_VENTA', 2.00, '2db559f2-861f-421e-99e9-8e3fe7cf1f15', NULL, NULL, 3, '2026-11-28 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (76, 18, 'SALIDA_VENTA', 2.00, 'bda2027d-7ba3-4639-a03a-61513d80489f', NULL, NULL, 2, '2026-12-01 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (77, 18, 'BAJA_DANO', 1.00, '79a21713-4c48-4ff3-b8b9-bf1de272a3cb', NULL, NULL, 2, '2026-12-02 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (78, 18, 'SALIDA_VENTA', 1.00, '3b20ff86-a4e6-4a5d-a9df-dc1e89aa7377', NULL, NULL, 3, '2026-12-03 23:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (79, 19, 'ENTRADA', 12.00, '222dcda3-49a0-4141-989f-58314d307ac2', NULL, NULL, 3, '2026-12-01 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (80, 19, 'SALIDA_VENTA', 3.00, '1c9d00ab-48e8-46ae-bbd0-90c9b28c0cb0', NULL, NULL, 2, '2026-12-02 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (81, 19, 'SALIDA_VENTA', 2.00, '33de684c-916c-4a85-9189-967302da90c0', NULL, NULL, 3, '2026-12-04 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (82, 20, 'ENTRADA', 30.00, '2a42fe70-2798-457d-81f5-194c6bc2abb4', NULL, NULL, 1, '2026-11-10 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (83, 20, 'SALIDA_VENTA', 4.00, '63c4a436-1fa7-4bf0-a826-13f338e38e12', NULL, NULL, 2, '2026-11-13 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (84, 20, 'SALIDA_VENTA', 5.50, '746d9c0b-36cb-4b3e-8782-6bf5fbbc1043', NULL, NULL, 3, '2026-11-20 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (85, 20, 'SALIDA_VENTA', 6.00, 'ea5f71a8-f904-4bcb-b5f6-7c0fb0e1feda', NULL, NULL, 2, '2026-11-26 16:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (86, 20, 'SALIDA_VENTA', 4.50, 'db11db36-5024-4a95-9627-4cfdaf0ef9fa', NULL, NULL, 3, '2026-12-02 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (87, 21, 'ENTRADA', 25.00, '7948b297-f8ac-49a0-b5c7-8a266c62c6b3', NULL, NULL, 1, '2026-11-15 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (88, 21, 'SALIDA_VENTA', 5.00, 'a62e9301-adf3-4e55-8594-9c8974a33de5', NULL, NULL, 2, '2026-11-17 15:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (89, 21, 'SALIDA_VENTA', 6.00, '62518296-a452-4e6b-b800-f2cd127216ed', NULL, NULL, 3, '2026-11-24 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (90, 21, 'SALIDA_VENTA', 5.50, '9e1c1ae1-eb28-462f-9b4b-e87a735f16e0', NULL, NULL, 2, '2026-11-29 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (91, 21, 'SALIDA_VENTA', 4.00, 'e84558b7-0105-45dd-9e11-f3f706f438d2', NULL, NULL, 3, '2026-12-03 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (92, 22, 'ENTRADA', 12.00, 'e5e5ccc5-2fc2-4505-8655-5273bbda9414', NULL, NULL, 1, '2026-11-14 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (93, 22, 'SALIDA_VENTA', 2.00, '14b3e3af-2d10-49dd-8b8b-de66bb97f0fe', NULL, NULL, 3, '2026-11-16 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (94, 22, 'SALIDA_VENTA', 3.00, '24099bb9-4923-4226-9cea-d03647225172', NULL, NULL, 2, '2026-11-23 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (95, 22, 'SALIDA_VENTA', 2.00, 'ceed1841-6cf1-4973-acac-312dced45ee6', NULL, NULL, 3, '2026-11-30 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (96, 22, 'AJUSTE_NEGATIVO', 1.00, '5b15dd72-eff3-467e-b52a-2870f81fd220', NULL, 'Conteo semanal: falta una botella en la estantería', 1, '2026-12-04 00:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (97, 23, 'ENTRADA', 24.00, '8377e143-3c1d-4921-94e4-44b88716bfae', NULL, NULL, 1, '2026-11-17 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (98, 23, 'SALIDA_VENTA', 6.00, '4d3a2241-b2f8-4fa2-a457-3c253a0ac16d', NULL, NULL, 2, '2026-11-19 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (99, 23, 'SALIDA_VENTA', 5.00, '7a9145c5-f763-4344-bbd5-23486ef5226b', NULL, NULL, 3, '2026-11-26 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (100, 23, 'SALIDA_VENTA', 4.00, '4d2ff91e-1569-4f25-925b-9dfe4e2b99fa', NULL, NULL, 2, '2026-12-01 16:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (101, 23, 'AJUSTE_POSITIVO', 1.00, 'ecc02bef-032b-4cdc-8d0d-320f2d342574', 100, 'Conteo: la venta se registró con 4 unidades y eran 3', 1, '2026-12-05 00:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (102, 24, 'ENTRADA', 10.00, '5512e759-1fa0-4880-9028-b887b036e23b', NULL, NULL, 1, '2026-11-09 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (103, 24, 'SALIDA_VENTA', 2.00, '31bd7455-c0a1-47d9-b948-895f5c940702', NULL, NULL, 2, '2026-11-15 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (104, 24, 'SALIDA_VENTA', 2.00, 'fbd5d198-25f7-4401-bc0e-d720f7986293', NULL, NULL, 3, '2026-11-25 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (105, 24, 'SALIDA_VENTA', 1.00, 'ae57b353-3a8e-4146-868a-42ee713667ee', NULL, NULL, 2, '2026-12-02 14:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (106, 25, 'ENTRADA', 48.00, 'ca4612c5-4a54-4b23-8357-8c43c891ab2a', NULL, NULL, 1, '2026-11-20 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (107, 25, 'SALIDA_VENTA', 10.00, '2bd2ec1a-adeb-46ab-abad-582482919990', NULL, NULL, 3, '2026-11-23 22:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (108, 25, 'SALIDA_VENTA', 12.00, '7b79d61d-4e36-4005-b259-cef136e94f78', NULL, NULL, 2, '2026-11-28 16:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (109, 25, 'SALIDA_VENTA', 8.00, 'b60c8032-f709-486a-8ff3-267871ebe4a9', NULL, NULL, 3, '2026-12-03 23:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (110, 26, 'ENTRADA', 12.00, '30d3c6e5-756f-41eb-a793-52ac3bfc2022', NULL, NULL, 1, '2026-11-11 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (111, 26, 'SALIDA_VENTA', 2.00, '198f333f-edbd-4e7f-8215-3cc57967b5d8', NULL, NULL, 2, '2026-11-18 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (112, 26, 'SALIDA_VENTA', 3.00, '9d1f5fe0-474d-4ba4-921e-81aa913d4d2c', NULL, NULL, 3, '2026-11-27 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (113, 26, 'BAJA_OTRO', 1.00, '260eef09-f787-47dc-b80c-1206fc1cae66', NULL, 'Se usó para la limpieza de la tienda', 2, '2026-11-29 13:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (114, 27, 'ENTRADA', 10.00, '088b5fb7-dcf8-4b3a-b2f1-d94838cf17a0', NULL, NULL, 1, '2026-11-13 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (115, 27, 'SALIDA_VENTA', 3.00, '724f17ca-6522-4958-8a03-35e4d5b1b84a', NULL, NULL, 3, '2026-11-21 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (116, 27, 'SALIDA_VENTA', 4.00, 'dc881d38-621d-4a4e-83de-5ba316035977', NULL, NULL, 2, '2026-11-28 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (117, 27, 'SALIDA_VENTA', 3.00, 'f466eb41-2370-46be-acd2-0eebafb7f658', NULL, NULL, 3, '2026-12-03 21:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (118, 28, 'ENTRADA', 6.00, 'cfb95765-27ed-496c-bb7c-ac764d92ff52', NULL, NULL, 1, '2026-11-24 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (119, 28, 'SALIDA_VENTA', 2.00, '2d0e6b44-fe54-4e1f-8dba-535b67616fc1', NULL, NULL, 2, '2026-11-29 15:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (120, 29, 'ENTRADA', 20.00, 'd03d8eb3-2a52-4c82-92c2-c39f11f1c5a8', NULL, NULL, 3, '2026-11-30 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (121, 29, 'SALIDA_VENTA', 6.00, 'e0d77a4f-d6b5-478d-982e-f922e0f33cab', NULL, NULL, 2, '2026-12-01 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (122, 29, 'SALIDA_VENTA', 5.50, '49df554f-3287-45b6-96a5-24ae315dc5eb', NULL, NULL, 3, '2026-12-03 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (123, 30, 'ENTRADA', 15.00, '3cc754c4-b2f8-461d-a7b3-51ecfcbf1b58', NULL, NULL, 3, '2026-12-04 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (124, 31, 'ENTRADA', 15.00, '87296464-aa0d-4989-890b-a498fcc7199c', NULL, NULL, 3, '2026-11-27 11:30:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (125, 31, 'SALIDA_VENTA', 3.00, '416418b6-8a68-4663-b401-4dd56941fb76', NULL, NULL, 2, '2026-11-29 14:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (126, 31, 'SALIDA_VENTA', 4.50, '795fb281-8226-44ad-9086-2a1a8852d18b', NULL, NULL, 3, '2026-12-02 22:00:00+00');
INSERT INTO public.movimiento (id, lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora) OVERRIDING SYSTEM VALUE VALUES (127, 31, 'SALIDA_VENTA', 2.50, '2c898534-b41d-4b93-9d20-f035b7f4b61a', NULL, NULL, 2, '2026-12-04 15:00:00+00');


--
-- Data for Name: parametro_sistema; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.parametro_sistema (clave, valor, descripcion) VALUES ('dias_alerta_vencimiento', '7', 'Días de anticipación para las alertas de vencimiento (RF-21).');
INSERT INTO public.parametro_sistema (clave, valor, descripcion) VALUES ('datos_demostracion', '2026-12-05', 'Fecha en que se cargaron los datos de demostración (solo en desarrollo).');


--
-- Data for Name: producto; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (1, '7709990000011', 'Leche entera 1 L', 1, 1, 'UND', 12.00, true, true, 4200, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (2, '7709990000028', 'Yogur de fresa 1 L', 1, 1, 'UND', 4.00, true, false, 7500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (3, '7709990000035', 'Queso campesino 500 g', 1, 1, 'UND', 3.00, true, false, 9800, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (4, '7709990000042', 'Huevos AA x 30', 1, 4, 'UND', 5.00, true, true, 16500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (5, '7709990000059', 'Pan tajado 500 g', 2, 3, 'UND', 6.00, true, true, 5200, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (6, '7709990000066', 'Arepas de maíz x 10', 2, 3, 'UND', 5.00, true, false, 4500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (7, '7709990000073', 'Arroz blanco', 3, 5, 'KG', 10.00, false, true, 4000, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (8, '7709990000080', 'Fríjol bola roja', 3, 5, 'LB', 5.00, false, false, 5800, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (9, '7709990000097', 'Azúcar', 3, 5, 'KG', 5.00, false, false, 4200, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (10, '7709990000103', 'Aceite de girasol 1 L', 3, 5, 'UND', 4.00, false, false, 12900, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (11, '7709990000110', 'Panela 500 g', 3, 5, 'UND', 6.00, false, false, 3500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (12, '7709990000127', 'Café molido 250 g', 3, 5, 'UND', 3.00, true, false, 9500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (13, '7709990000134', 'Gaseosa cola 1,5 L', 4, 2, 'UND', 12.00, true, true, 5500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (14, '7709990000141', 'Agua sin gas 600 ml', 4, 2, 'UND', 12.00, true, false, 1800, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (15, '7709990000158', 'Jabón de barra 300 g', 5, 5, 'UND', 4.00, false, false, 3900, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (16, '7709990000165', 'Papel higiénico x 4', 5, 5, 'UND', 4.00, false, false, 7800, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (17, '7709990000172', 'Salchichón 450 g', 6, 5, 'UND', 3.00, true, false, 8900, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (18, '7709990000189', 'Tomate chonto', 7, NULL, 'LB', 5.00, true, false, 2500, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (19, '7709990000196', 'Cebolla cabezona', 7, NULL, 'LB', 5.00, true, false, 2000, true);
INSERT INTO public.producto (id, codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero, alta_rotacion, precio_venta, activo) OVERRIDING SYSTEM VALUE VALUES (20, '7709990000202', 'Gaseosa naranja 400 ml', 4, 2, 'UND', 6.00, true, false, 2500, false);


--
-- Data for Name: proveedor; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.proveedor (id, nombre, documento, telefono, contacto, activo) OVERRIDING SYSTEM VALUE VALUES (1, 'Lácteos del Norte S.A.S.', '900123456-1', '607 568 1001', 'Sandra Vera', true);
INSERT INTO public.proveedor (id, nombre, documento, telefono, contacto, activo) OVERRIDING SYSTEM VALUE VALUES (2, 'Bebidas del Oriente', '900567890-5', '607 568 1005', 'Lucía Pabón', true);
INSERT INTO public.proveedor (id, nombre, documento, telefono, contacto, activo) OVERRIDING SYSTEM VALUE VALUES (3, 'Panadería La Espiga', '900234567-2', '607 568 1002', 'Jorge Rincón', true);
INSERT INTO public.proveedor (id, nombre, documento, telefono, contacto, activo) OVERRIDING SYSTEM VALUE VALUES (4, 'Avícola San Pedro', '900456789-4', '607 568 1004', 'Hernán Gómez', true);
INSERT INTO public.proveedor (id, nombre, documento, telefono, contacto, activo) OVERRIDING SYSTEM VALUE VALUES (5, 'Distribuidora Santander de Abarrotes', '900345678-3', '607 568 1003', 'Paola Durán', true);


--
-- Data for Name: usuario; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.usuario (id, nombre_completo, username, password_hash, rol, activo, debe_cambiar_clave, creado_en) OVERRIDING SYSTEM VALUE VALUES (1, 'Luis Pérez', 'lperez', '$2a$10$TC4NbpawESWn7K8beTETG.Dj7tCLDoo5ZatZ4IhBiOogT9cy3u/4i', 'ADMIN', true, false, '2026-10-26 13:00:00+00');
INSERT INTO public.usuario (id, nombre_completo, username, password_hash, rol, activo, debe_cambiar_clave, creado_en) OVERRIDING SYSTEM VALUE VALUES (2, 'Diana Morales', 'dmorales', '$2a$10$TC4NbpawESWn7K8beTETG.Dj7tCLDoo5ZatZ4IhBiOogT9cy3u/4i', 'OPERADOR', true, false, '2026-10-26 13:30:00+00');
INSERT INTO public.usuario (id, nombre_completo, username, password_hash, rol, activo, debe_cambiar_clave, creado_en) OVERRIDING SYSTEM VALUE VALUES (3, 'Carlos Ruiz', 'cruiz', '$2a$10$TC4NbpawESWn7K8beTETG.Dj7tCLDoo5ZatZ4IhBiOogT9cy3u/4i', 'OPERADOR', true, false, '2026-10-26 14:00:00+00');
INSERT INTO public.usuario (id, nombre_completo, username, password_hash, rol, activo, debe_cambiar_clave, creado_en) OVERRIDING SYSTEM VALUE VALUES (4, 'Marta Torres', 'mtorres', '$2a$10$TC4NbpawESWn7K8beTETG.Dj7tCLDoo5ZatZ4IhBiOogT9cy3u/4i', 'OPERADOR', false, false, '2026-10-26 14:30:00+00');


--
-- Name: categoria_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.categoria_id_seq', 7, true);


--
-- Name: evento_agotamiento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.evento_agotamiento_id_seq', 10, true);


--
-- Name: lote_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.lote_id_seq', 31, true);


--
-- Name: movimiento_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.movimiento_id_seq', 127, true);


--
-- Name: producto_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.producto_id_seq', 20, true);


--
-- Name: proveedor_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.proveedor_id_seq', 5, true);


--
-- Name: usuario_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.usuario_id_seq', 4, true);


--
-- Name: categoria categoria_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.categoria
    ADD CONSTRAINT categoria_pkey PRIMARY KEY (id);


--
-- Name: evento_agotamiento evento_agotamiento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_agotamiento
    ADD CONSTRAINT evento_agotamiento_pkey PRIMARY KEY (id);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: lote lote_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.lote
    ADD CONSTRAINT lote_pkey PRIMARY KEY (id);


--
-- Name: movimiento movimiento_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimiento
    ADD CONSTRAINT movimiento_pkey PRIMARY KEY (id);


--
-- Name: parametro_sistema parametro_sistema_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.parametro_sistema
    ADD CONSTRAINT parametro_sistema_pkey PRIMARY KEY (clave);


--
-- Name: producto producto_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT producto_pkey PRIMARY KEY (id);


--
-- Name: proveedor proveedor_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.proveedor
    ADD CONSTRAINT proveedor_pkey PRIMARY KEY (id);


--
-- Name: producto uk_producto_codigo; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT uk_producto_codigo UNIQUE (codigo);


--
-- Name: usuario usuario_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT usuario_pkey PRIMARY KEY (id);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: ix_evento_agotamiento_inicio; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_evento_agotamiento_inicio ON public.evento_agotamiento USING btree (inicio);


--
-- Name: ix_lote_fefo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_lote_fefo ON public.lote USING btree (producto_id, estado, fecha_vencimiento);


--
-- Name: ix_movimiento_fecha; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_movimiento_fecha ON public.movimiento USING btree (fecha_hora);


--
-- Name: ix_movimiento_lote; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_movimiento_lote ON public.movimiento USING btree (lote_id);


--
-- Name: ix_movimiento_referencia; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_movimiento_referencia ON public.movimiento USING btree (referencia);


--
-- Name: ix_producto_categoria; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_producto_categoria ON public.producto USING btree (categoria_id);


--
-- Name: ix_producto_nombre; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_producto_nombre ON public.producto USING btree (nombre);


--
-- Name: uk_categoria_nombre; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_categoria_nombre ON public.categoria USING btree (lower((nombre)::text));


--
-- Name: uk_evento_agotamiento_abierto; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_evento_agotamiento_abierto ON public.evento_agotamiento USING btree (producto_id) WHERE (fin IS NULL);


--
-- Name: uk_usuario_username; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX uk_usuario_username ON public.usuario USING btree (lower((username)::text));


--
-- Name: lote tg_lote_evento_agotamiento; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER tg_lote_evento_agotamiento AFTER UPDATE OF cantidad_actual, estado ON public.lote FOR EACH ROW WHEN (((old.cantidad_actual IS DISTINCT FROM new.cantidad_actual) OR ((old.estado)::text IS DISTINCT FROM (new.estado)::text))) EXECUTE FUNCTION public.fn_lote_evento_agotamiento();


--
-- Name: lote tg_lote_proteger_existencia; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER tg_lote_proteger_existencia BEFORE INSERT OR UPDATE ON public.lote FOR EACH ROW EXECUTE FUNCTION public.fn_lote_proteger_existencia();


--
-- Name: movimiento tg_movimiento_aplicar; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER tg_movimiento_aplicar BEFORE INSERT ON public.movimiento FOR EACH ROW EXECUTE FUNCTION public.fn_movimiento_aplicar();


--
-- Name: movimiento tg_movimiento_inmutable; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER tg_movimiento_inmutable BEFORE DELETE OR UPDATE ON public.movimiento FOR EACH ROW EXECUTE FUNCTION public.fn_movimiento_inmutable();


--
-- Name: movimiento tg_movimiento_sin_truncate; Type: TRIGGER; Schema: public; Owner: -
--

CREATE TRIGGER tg_movimiento_sin_truncate BEFORE TRUNCATE ON public.movimiento FOR EACH STATEMENT EXECUTE FUNCTION public.fn_movimiento_inmutable();


--
-- Name: evento_agotamiento evento_agotamiento_producto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.evento_agotamiento
    ADD CONSTRAINT evento_agotamiento_producto_id_fkey FOREIGN KEY (producto_id) REFERENCES public.producto(id);


--
-- Name: lote lote_producto_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.lote
    ADD CONSTRAINT lote_producto_id_fkey FOREIGN KEY (producto_id) REFERENCES public.producto(id);


--
-- Name: lote lote_proveedor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.lote
    ADD CONSTRAINT lote_proveedor_id_fkey FOREIGN KEY (proveedor_id) REFERENCES public.proveedor(id);


--
-- Name: movimiento movimiento_lote_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimiento
    ADD CONSTRAINT movimiento_lote_id_fkey FOREIGN KEY (lote_id) REFERENCES public.lote(id);


--
-- Name: movimiento movimiento_movimiento_origen_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimiento
    ADD CONSTRAINT movimiento_movimiento_origen_id_fkey FOREIGN KEY (movimiento_origen_id) REFERENCES public.movimiento(id);


--
-- Name: movimiento movimiento_usuario_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimiento
    ADD CONSTRAINT movimiento_usuario_id_fkey FOREIGN KEY (usuario_id) REFERENCES public.usuario(id);


--
-- Name: producto producto_categoria_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT producto_categoria_id_fkey FOREIGN KEY (categoria_id) REFERENCES public.categoria(id);


--
-- Name: producto producto_proveedor_id_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.producto
    ADD CONSTRAINT producto_proveedor_id_fkey FOREIGN KEY (proveedor_id) REFERENCES public.proveedor(id);


--
-- PostgreSQL database dump complete
--



-- =====================================================================
-- V2 · Disparadores de inventario
--
-- Los eventos del inventario ocurren en la base de datos, dentro de la
-- misma transacción que registra el movimiento:
--   1. Cada movimiento se aplica a su lote: cantidad y estado.   RN-02, RN-03, RN-09
--   2. La existencia de un lote solo cambia con un movimiento.   RNF-07
--   3. Los movimientos no se modifican ni se eliminan.           RN-06
--   4. Se abre o se cierra el evento de agotamiento.             RF-28
--   5. Función para marcar lotes vencidos (tarea diaria).        RF-22
--
-- Códigos de error (SQLSTATE) que la aplicación traduce a mensajes:
--   IN001 existencia insuficiente          IN004 cambio directo de existencia
--   IN002 lote no disponible para la operación   IN005 regla de la entrada
--   IN003 movimiento inmutable             IN006 ajuste sin permiso
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. Aplicar el movimiento a su lote (antes de guardar el movimiento)
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_movimiento_aplicar() RETURNS trigger
LANGUAGE plpgsql AS $$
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

CREATE TRIGGER tg_movimiento_aplicar
    BEFORE INSERT ON movimiento
    FOR EACH ROW EXECUTE FUNCTION fn_movimiento_aplicar();

-- ---------------------------------------------------------------------
-- 2. La existencia del lote solo la cambia un movimiento
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_lote_proteger_existencia() RETURNS trigger
LANGUAGE plpgsql AS $$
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

CREATE TRIGGER tg_lote_proteger_existencia
    BEFORE INSERT OR UPDATE ON lote
    FOR EACH ROW EXECUTE FUNCTION fn_lote_proteger_existencia();

-- ---------------------------------------------------------------------
-- 3. Movimientos inmutables (RN-06): los errores se corrigen con ajustes
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_movimiento_inmutable() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Los movimientos no se modifican ni se eliminan: corrija con un ajuste'
        USING ERRCODE = 'IN003';
    RETURN NULL;
END;
$$;

CREATE TRIGGER tg_movimiento_inmutable
    BEFORE UPDATE OR DELETE ON movimiento
    FOR EACH ROW EXECUTE FUNCTION fn_movimiento_inmutable();

CREATE TRIGGER tg_movimiento_sin_truncate
    BEFORE TRUNCATE ON movimiento
    FOR EACH STATEMENT EXECUTE FUNCTION fn_movimiento_inmutable();

-- ---------------------------------------------------------------------
-- 4. Evento de agotamiento (RF-28)
--    Existencia del producto = suma de sus lotes VIGENTES (RF-15).
--    Se abre cuando llega a 0 y se cierra cuando vuelve a tener existencia.
-- ---------------------------------------------------------------------
CREATE FUNCTION fn_lote_evento_agotamiento() RETURNS trigger
LANGUAGE plpgsql AS $$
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

CREATE TRIGGER tg_lote_evento_agotamiento
    AFTER UPDATE OF cantidad_actual, estado ON lote
    FOR EACH ROW
    WHEN (OLD.cantidad_actual IS DISTINCT FROM NEW.cantidad_actual
          OR OLD.estado IS DISTINCT FROM NEW.estado)
    EXECUTE FUNCTION fn_lote_evento_agotamiento();

-- ---------------------------------------------------------------------
-- 5. Marcar lotes vencidos (RF-22). La tarea diaria de la aplicación la
--    llama con la fecha de hoy en America/Bogota. Devuelve cuántos marcó.
-- ---------------------------------------------------------------------
CREATE FUNCTION marcar_lotes_vencidos(p_hoy DATE) RETURNS INTEGER
LANGUAGE plpgsql AS $$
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

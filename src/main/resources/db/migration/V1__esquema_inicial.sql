-- =====================================================================
-- V1 · Esquema inicial
-- Control de existencias y vencimientos · PostgreSQL 16
-- Modelo: docs/ARQUITECTURA.md §5 · Reglas: docs/REQUISITOS.md §5
--
-- Lo aplica Flyway al arrancar la aplicación. Para ejecutarlo a mano
-- (psql o pgAdmin) corra V1, V2 y V3 en orden sobre una base vacía.
-- =====================================================================

-- ---------------------------------------------------------------------
-- Usuarios del sistema (RF-01 a RF-04)
-- ---------------------------------------------------------------------
CREATE TABLE usuario (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre_completo     VARCHAR(120) NOT NULL,
    username            VARCHAR(40)  NOT NULL,
    password_hash       VARCHAR(100) NOT NULL,
    rol                 VARCHAR(20)  NOT NULL,
    activo              BOOLEAN      NOT NULL DEFAULT TRUE,
    debe_cambiar_clave  BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_usuario_rol CHECK (rol IN ('ADMIN', 'OPERADOR')),
    CONSTRAINT ck_usuario_username_sin_espacios CHECK (username !~ '\s')
);
CREATE UNIQUE INDEX uk_usuario_username ON usuario (lower(username));

-- ---------------------------------------------------------------------
-- Catálogo: categorías, proveedores y productos (RF-06 a RF-08)
-- ---------------------------------------------------------------------
CREATE TABLE categoria (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre  VARCHAR(60) NOT NULL,
    activa  BOOLEAN     NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX uk_categoria_nombre ON categoria (lower(nombre));

CREATE TABLE proveedor (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre     VARCHAR(120) NOT NULL,
    documento  VARCHAR(30),
    telefono   VARCHAR(30),
    contacto   VARCHAR(120),
    activo     BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE producto (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo         VARCHAR(40)   NOT NULL,
    nombre         VARCHAR(120)  NOT NULL,
    categoria_id   BIGINT        NOT NULL REFERENCES categoria (id),
    proveedor_id   BIGINT        REFERENCES proveedor (id),
    unidad_medida  VARCHAR(5)    NOT NULL,
    stock_minimo   NUMERIC(12,2) NOT NULL DEFAULT 0,
    perecedero     BOOLEAN       NOT NULL DEFAULT TRUE,
    alta_rotacion  BOOLEAN       NOT NULL DEFAULT FALSE,
    precio_venta   NUMERIC(12,0),
    activo         BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_producto_codigo UNIQUE (codigo),
    CONSTRAINT ck_producto_unidad CHECK (unidad_medida IN ('UND', 'KG', 'LB', 'L')),
    CONSTRAINT ck_producto_stock_minimo CHECK (stock_minimo >= 0),
    CONSTRAINT ck_producto_precio CHECK (precio_venta IS NULL OR precio_venta >= 0)
);
CREATE INDEX ix_producto_nombre ON producto (nombre);
CREATE INDEX ix_producto_categoria ON producto (categoria_id);

-- ---------------------------------------------------------------------
-- Lotes (RF-10, RF-11). cantidad_actual solo la cambian los
-- disparadores de V2 al registrar un movimiento.
-- ---------------------------------------------------------------------
CREATE TABLE lote (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    producto_id        BIGINT        NOT NULL REFERENCES producto (id),
    proveedor_id       BIGINT        REFERENCES proveedor (id),
    codigo_lote        VARCHAR(40),
    fecha_vencimiento  DATE,
    fecha_ingreso      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    cantidad_inicial   NUMERIC(12,2) NOT NULL,
    cantidad_actual    NUMERIC(12,2) NOT NULL DEFAULT 0,
    costo_unitario     NUMERIC(12,0),
    estado             VARCHAR(15)   NOT NULL DEFAULT 'VIGENTE',
    version            BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ck_lote_cantidad_inicial CHECK (cantidad_inicial > 0),
    CONSTRAINT ck_lote_cantidad_actual CHECK (cantidad_actual >= 0),
    CONSTRAINT ck_lote_costo CHECK (costo_unitario IS NULL OR costo_unitario >= 0),
    CONSTRAINT ck_lote_estado CHECK (estado IN ('VIGENTE', 'AGOTADO', 'VENCIDO', 'DADO_DE_BAJA'))
);
-- Orden FEFO: lotes del producto por estado y fecha de vencimiento.
CREATE INDEX ix_lote_fefo ON lote (producto_id, estado, fecha_vencimiento);

-- ---------------------------------------------------------------------
-- Movimientos: libro mayor inmutable del inventario (RN-06, RN-08)
-- ---------------------------------------------------------------------
CREATE TABLE movimiento (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lote_id               BIGINT        NOT NULL REFERENCES lote (id),
    tipo                  VARCHAR(20)   NOT NULL,
    cantidad              NUMERIC(12,2) NOT NULL,
    referencia            UUID          NOT NULL,
    movimiento_origen_id  BIGINT        REFERENCES movimiento (id),
    observacion           VARCHAR(255),
    usuario_id            BIGINT        NOT NULL REFERENCES usuario (id),
    fecha_hora            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_movimiento_tipo CHECK (tipo IN ('ENTRADA', 'SALIDA_VENTA', 'BAJA_VENCIMIENTO',
        'BAJA_DANO', 'BAJA_OTRO', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO')),
    CONSTRAINT ck_movimiento_cantidad CHECK (cantidad > 0),
    -- RF-14: baja por "otro" con observación; RF-18: ajuste con motivo.
    CONSTRAINT ck_movimiento_observacion CHECK (
        tipo NOT IN ('BAJA_OTRO', 'AJUSTE_POSITIVO', 'AJUSTE_NEGATIVO')
        OR length(btrim(coalesce(observacion, ''))) > 0)
);
CREATE INDEX ix_movimiento_fecha ON movimiento (fecha_hora);
CREATE INDEX ix_movimiento_lote ON movimiento (lote_id);
CREATE INDEX ix_movimiento_referencia ON movimiento (referencia);

-- ---------------------------------------------------------------------
-- Eventos de agotamiento (RF-28): base del indicador AG del piloto.
-- Los abren y cierran los disparadores de V2.
-- ---------------------------------------------------------------------
CREATE TABLE evento_agotamiento (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    producto_id  BIGINT      NOT NULL REFERENCES producto (id),
    inicio       TIMESTAMPTZ NOT NULL,
    fin          TIMESTAMPTZ,
    CONSTRAINT ck_evento_agotamiento_fechas CHECK (fin IS NULL OR fin >= inicio)
);
-- Un producto tiene como máximo un evento abierto.
CREATE UNIQUE INDEX uk_evento_agotamiento_abierto ON evento_agotamiento (producto_id) WHERE fin IS NULL;
CREATE INDEX ix_evento_agotamiento_inicio ON evento_agotamiento (inicio);

-- ---------------------------------------------------------------------
-- Parámetros configurables (RF-21)
-- ---------------------------------------------------------------------
CREATE TABLE parametro_sistema (
    clave        VARCHAR(60)  PRIMARY KEY,
    valor        VARCHAR(255) NOT NULL,
    descripcion  VARCHAR(255)
);

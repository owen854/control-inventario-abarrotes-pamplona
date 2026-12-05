-- =====================================================================
-- Datos de demostración (SOLO DESARROLLO)
--
-- Flyway lo carga únicamente con el perfil dev (application-dev.properties
-- agrega classpath:db/demo). En producción y en las pruebas no se carga.
-- Se ejecuta una sola vez por base: el parámetro 'datos_demostracion'
-- marca que ya se cargó. Para empezar de cero: docker compose down -v.
--
-- Usuarios de demostración (contraseña de todos: Tienda2026, solo local):
--   lperez    Luis Pérez     Administrador
--   dmorales  Diana Morales  Operador
--   cruiz     Carlos Ruiz    Operador
--   mtorres   Marta Torres   Operador desactivado (no puede ingresar)
--
-- Las fechas son relativas al día de la carga (hora de Colombia): un mes
-- de entradas, ventas FEFO, bajas y ajustes que dejan agotados, productos
-- bajo el mínimo, lotes por vencer, lotes vencidos e historial para los
-- indicadores PV y AG.
-- =====================================================================

CREATE OR REPLACE FUNCTION pg_temp.demo_hoy() RETURNS date
LANGUAGE sql AS $fn$
    SELECT (now() AT TIME ZONE 'America/Bogota')::date
$fn$;

-- Hace p_dias días, a la hora p_hora (7.5 = 7:30 a. m.), en hora de Colombia.
CREATE OR REPLACE FUNCTION pg_temp.demo_momento(p_dias integer, p_hora numeric) RETURNS timestamptz
LANGUAGE sql AS $fn$
    SELECT ((pg_temp.demo_hoy() - p_dias) + make_interval(mins => round(p_hora * 60)::integer))
           AT TIME ZONE 'America/Bogota'
$fn$;

CREATE OR REPLACE FUNCTION pg_temp.demo_movimiento(p_lote bigint, p_tipo text, p_cantidad numeric, p_usuario text,
        p_dias integer, p_hora numeric, p_observacion text DEFAULT NULL, p_referencia uuid DEFAULT NULL,
        p_origen bigint DEFAULT NULL) RETURNS bigint
LANGUAGE sql AS $fn$
    INSERT INTO movimiento (lote_id, tipo, cantidad, referencia, movimiento_origen_id, observacion, usuario_id, fecha_hora)
    VALUES (p_lote, p_tipo, p_cantidad, coalesce(p_referencia, gen_random_uuid()), p_origen, p_observacion,
            (SELECT id FROM usuario WHERE lower(username) = lower(p_usuario)), pg_temp.demo_momento(p_dias, p_hora))
    RETURNING id
$fn$;

CREATE OR REPLACE FUNCTION pg_temp.demo_venta(p_lote bigint, p_cantidad numeric, p_usuario text, p_dias integer,
        p_hora numeric, p_referencia uuid DEFAULT NULL) RETURNS bigint
LANGUAGE sql AS $fn$
    SELECT pg_temp.demo_movimiento(p_lote, 'SALIDA_VENTA', p_cantidad, p_usuario, p_dias, p_hora, NULL, p_referencia)
$fn$;

-- Crea el lote (en 0) y su entrada, como RF-12. p_vence: días desde hoy (negativo = ya pasó; NULL = sin fecha).
CREATE OR REPLACE FUNCTION pg_temp.demo_entrada(p_producto text, p_codigo_lote text, p_vence integer, p_cantidad numeric,
        p_costo numeric, p_usuario text, p_dias integer, p_hora numeric) RETURNS bigint
LANGUAGE plpgsql AS $fn$
DECLARE
    v_producto RECORD;
    v_lote     bigint;
BEGIN
    SELECT id, proveedor_id INTO STRICT v_producto FROM producto WHERE codigo = p_producto;
    INSERT INTO lote (producto_id, proveedor_id, codigo_lote, fecha_vencimiento, fecha_ingreso, cantidad_inicial,
                      costo_unitario)
    VALUES (v_producto.id, v_producto.proveedor_id, p_codigo_lote, pg_temp.demo_hoy() + p_vence,
            pg_temp.demo_momento(p_dias, p_hora), p_cantidad, p_costo)
    RETURNING id INTO v_lote;
    PERFORM pg_temp.demo_movimiento(v_lote, 'ENTRADA', p_cantidad, p_usuario, p_dias, p_hora);
    RETURN v_lote;
END;
$fn$;

DO $demo$
DECLARE
    -- Contraseña Tienda2026 cifrada con BCrypt, como la guarda la aplicación.
    v_clave CONSTANT varchar := '$2a$10$TC4NbpawESWn7K8beTETG.Dj7tCLDoo5ZatZ4IhBiOogT9cy3u/4i';
    v_ref   uuid;
    v_venta bigint;
    le1 bigint; le2 bigint; le3 bigint; le4 bigint;
    hu1 bigint; hu2 bigint;
    pt0 bigint; pt1 bigint; pt2 bigint;
    ar1 bigint; ar2 bigint;
    gc1 bigint; gc2 bigint;
    yo1 bigint; qc1 bigint; am1 bigint; fr1 bigint; az1 bigint; ac1 bigint; pa1 bigint; ca1 bigint;
    aw1 bigint; jb1 bigint; ph1 bigint; sa1 bigint; to1 bigint; ce1 bigint;
BEGIN
    IF EXISTS (SELECT 1 FROM parametro_sistema WHERE clave = 'datos_demostracion') THEN
        RAISE NOTICE 'Los datos de demostración ya estaban cargados.';
        RETURN;
    END IF;

    -- ------------------------------------------------------------------ Usuarios
    INSERT INTO usuario (nombre_completo, username, password_hash, rol, activo, debe_cambiar_clave, creado_en)
    VALUES ('Luis Pérez',    'lperez',   v_clave, 'ADMIN',    TRUE,  FALSE, pg_temp.demo_momento(40, 8)),
           ('Diana Morales', 'dmorales', v_clave, 'OPERADOR', TRUE,  FALSE, pg_temp.demo_momento(40, 8.5)),
           ('Carlos Ruiz',   'cruiz',    v_clave, 'OPERADOR', TRUE,  FALSE, pg_temp.demo_momento(40, 9)),
           ('Marta Torres',  'mtorres',  v_clave, 'OPERADOR', FALSE, FALSE, pg_temp.demo_momento(40, 9.5))
    ON CONFLICT DO NOTHING;

    -- ------------------------------------------------------------------ Catálogo
    INSERT INTO categoria (nombre)
    VALUES ('Lácteos y huevos'), ('Panadería'), ('Granos y abarrotes'), ('Bebidas'), ('Aseo y hogar'),
           ('Carnes frías'), ('Frutas y verduras')
    ON CONFLICT DO NOTHING;

    INSERT INTO proveedor (nombre, documento, telefono, contacto)
    SELECT v.nombre, v.documento, v.telefono, v.contacto
      FROM (VALUES ('Lácteos del Norte S.A.S.',             '900123456-1', '607 568 1001', 'Sandra Vera'),
                   ('Panadería La Espiga',                  '900234567-2', '607 568 1002', 'Jorge Rincón'),
                   ('Distribuidora Santander de Abarrotes', '900345678-3', '607 568 1003', 'Paola Durán'),
                   ('Avícola San Pedro',                    '900456789-4', '607 568 1004', 'Hernán Gómez'),
                   ('Bebidas del Oriente',                  '900567890-5', '607 568 1005', 'Lucía Pabón'))
           AS v (nombre, documento, telefono, contacto)
     WHERE NOT EXISTS (SELECT 1 FROM proveedor p WHERE p.nombre = v.nombre);

    INSERT INTO producto (codigo, nombre, categoria_id, proveedor_id, unidad_medida, stock_minimo, perecedero,
                          alta_rotacion, precio_venta, activo)
    SELECT v.codigo, v.nombre,
           (SELECT min(c.id) FROM categoria c WHERE lower(c.nombre) = lower(v.categoria)),
           (SELECT min(p.id) FROM proveedor p WHERE p.nombre = v.proveedor),
           v.unidad, v.minimo, v.perecedero, v.alta, v.precio, v.activo
      FROM (VALUES
            ('7709990000011', 'Leche entera 1 L',         'Lácteos y huevos',   'Lácteos del Norte S.A.S.',             'UND', 12, TRUE,  TRUE,  4200,  TRUE),
            ('7709990000028', 'Yogur de fresa 1 L',       'Lácteos y huevos',   'Lácteos del Norte S.A.S.',             'UND',  4, TRUE,  FALSE, 7500,  TRUE),
            ('7709990000035', 'Queso campesino 500 g',    'Lácteos y huevos',   'Lácteos del Norte S.A.S.',             'UND',  3, TRUE,  FALSE, 9800,  TRUE),
            ('7709990000042', 'Huevos AA x 30',           'Lácteos y huevos',   'Avícola San Pedro',                    'UND',  5, TRUE,  TRUE,  16500, TRUE),
            ('7709990000059', 'Pan tajado 500 g',         'Panadería',          'Panadería La Espiga',                  'UND',  6, TRUE,  TRUE,  5200,  TRUE),
            ('7709990000066', 'Arepas de maíz x 10',      'Panadería',          'Panadería La Espiga',                  'UND',  5, TRUE,  FALSE, 4500,  TRUE),
            ('7709990000073', 'Arroz blanco',             'Granos y abarrotes', 'Distribuidora Santander de Abarrotes', 'KG',  10, FALSE, TRUE,  4000,  TRUE),
            ('7709990000080', 'Fríjol bola roja',         'Granos y abarrotes', 'Distribuidora Santander de Abarrotes', 'LB',   5, FALSE, FALSE, 5800,  TRUE),
            ('7709990000097', 'Azúcar',                   'Granos y abarrotes', 'Distribuidora Santander de Abarrotes', 'KG',   5, FALSE, FALSE, 4200,  TRUE),
            ('7709990000103', 'Aceite de girasol 1 L',    'Granos y abarrotes', 'Distribuidora Santander de Abarrotes', 'UND',  4, FALSE, FALSE, 12900, TRUE),
            ('7709990000110', 'Panela 500 g',             'Granos y abarrotes', 'Distribuidora Santander de Abarrotes', 'UND',  6, FALSE, FALSE, 3500,  TRUE),
            ('7709990000127', 'Café molido 250 g',        'Granos y abarrotes', 'Distribuidora Santander de Abarrotes', 'UND',  3, TRUE,  FALSE, 9500,  TRUE),
            ('7709990000134', 'Gaseosa cola 1,5 L',       'Bebidas',            'Bebidas del Oriente',                  'UND', 12, TRUE,  TRUE,  5500,  TRUE),
            ('7709990000141', 'Agua sin gas 600 ml',      'Bebidas',            'Bebidas del Oriente',                  'UND', 12, TRUE,  FALSE, 1800,  TRUE),
            ('7709990000158', 'Jabón de barra 300 g',     'Aseo y hogar',       'Distribuidora Santander de Abarrotes', 'UND',  4, FALSE, FALSE, 3900,  TRUE),
            ('7709990000165', 'Papel higiénico x 4',      'Aseo y hogar',       'Distribuidora Santander de Abarrotes', 'UND',  4, FALSE, FALSE, 7800,  TRUE),
            ('7709990000172', 'Salchichón 450 g',         'Carnes frías',       'Distribuidora Santander de Abarrotes', 'UND',  3, TRUE,  FALSE, 8900,  TRUE),
            ('7709990000189', 'Tomate chonto',            'Frutas y verduras',  NULL,                                   'LB',   5, TRUE,  FALSE, 2500,  TRUE),
            ('7709990000196', 'Cebolla cabezona',         'Frutas y verduras',  NULL,                                   'LB',   5, TRUE,  FALSE, 2000,  TRUE),
            ('7709990000202', 'Gaseosa naranja 400 ml',   'Bebidas',            'Bebidas del Oriente',                  'UND',  6, TRUE,  FALSE, 2500,  FALSE))
           AS v (codigo, nombre, categoria, proveedor, unidad, minimo, perecedero, alta, precio, activo)
    ON CONFLICT DO NOTHING;

    -- ------------------------------------------------------------------ Movimientos
    -- Cada producto en orden cronológico; los disparadores de V2 aplican cada movimiento a su lote.

    -- Leche (alta rotación): dos bajas por vencimiento, un agotamiento y queda bajo el mínimo (10 de 12).
    le1 := pg_temp.demo_entrada('7709990000011', 'LCH-01', -27, 30, 3400, 'lperez', 34, 7.5);
    PERFORM pg_temp.demo_venta(le1, 10, 'dmorales', 33, 9.25);
    PERFORM pg_temp.demo_venta(le1, 12, 'cruiz', 31, 17.5);
    PERFORM pg_temp.demo_venta(le1, 6, 'dmorales', 29, 10);
    le2 := pg_temp.demo_entrada('7709990000011', 'LCH-02', -18, 30, 3450, 'lperez', 27, 7.5);
    PERFORM pg_temp.demo_movimiento(le1, 'BAJA_VENCIMIENTO', 2, 'dmorales', 26, 8);
    PERFORM pg_temp.demo_venta(le2, 12, 'dmorales', 25, 9.5);
    PERFORM pg_temp.demo_venta(le2, 10, 'cruiz', 23, 18);
    PERFORM pg_temp.demo_venta(le2, 8, 'dmorales', 21, 18.5);
    le3 := pg_temp.demo_entrada('7709990000011', 'LCH-03', -9, 36, 3450, 'lperez', 19, 7.5);
    PERFORM pg_temp.demo_venta(le3, 14, 'cruiz', 17, 11);
    PERFORM pg_temp.demo_venta(le3, 12, 'dmorales', 14, 16);
    PERFORM pg_temp.demo_venta(le3, 6, 'cruiz', 12, 10.5);
    le4 := pg_temp.demo_entrada('7709990000011', 'LCH-04', 2, 30, 3500, 'lperez', 10, 7.5);
    PERFORM pg_temp.demo_movimiento(le3, 'BAJA_VENCIMIENTO', 4, 'dmorales', 8, 8);
    PERFORM pg_temp.demo_venta(le4, 10, 'dmorales', 7, 9);
    PERFORM pg_temp.demo_venta(le4, 8, 'cruiz', 5, 17);
    PERFORM pg_temp.demo_venta(le4, 6, 'dmorales', 2, 11.5);
    PERFORM pg_temp.demo_entrada('7709990000011', 'LCH-05', 12, 4, 3500, 'cruiz', 1, 8);

    -- Huevos (alta rotación): una venta repartida entre dos lotes por FEFO; hoy están agotados.
    hu1 := pg_temp.demo_entrada('7709990000042', 'HUE-01', -2, 12, 13500, 'lperez', 30, 8);
    PERFORM pg_temp.demo_venta(hu1, 3, 'dmorales', 28, 10);
    PERFORM pg_temp.demo_venta(hu1, 3, 'cruiz', 24, 17);
    PERFORM pg_temp.demo_venta(hu1, 2, 'dmorales', 20, 9.5);
    PERFORM pg_temp.demo_venta(hu1, 2, 'cruiz', 16, 18);
    hu2 := pg_temp.demo_entrada('7709990000042', 'HUE-02', 16, 12, 13800, 'lperez', 14, 8);
    v_ref := gen_random_uuid();
    PERFORM pg_temp.demo_venta(hu1, 2, 'dmorales', 12, 10.25, v_ref);
    PERFORM pg_temp.demo_venta(hu2, 1, 'dmorales', 12, 10.25, v_ref);
    PERFORM pg_temp.demo_venta(hu2, 3, 'cruiz', 9, 17.5);
    PERFORM pg_temp.demo_venta(hu2, 3, 'dmorales', 6, 9.75);
    PERFORM pg_temp.demo_venta(hu2, 3, 'cruiz', 4, 18.25);
    PERFORM pg_temp.demo_venta(hu2, 2, 'dmorales', 2, 18);

    -- Pan tajado (alta rotación): bajas por vencimiento, un agotamiento y lotes que vencen mañana y en 6 días.
    pt0 := pg_temp.demo_entrada('7709990000059', 'PAN-01', -21, 20, 3600, 'cruiz', 28, 6.5);
    PERFORM pg_temp.demo_venta(pt0, 6, 'dmorales', 27, 8.5);
    PERFORM pg_temp.demo_venta(pt0, 6, 'cruiz', 25, 17);
    PERFORM pg_temp.demo_venta(pt0, 5, 'dmorales', 23, 9);
    PERFORM pg_temp.demo_movimiento(pt0, 'BAJA_VENCIMIENTO', 3, 'dmorales', 20, 19);
    pt1 := pg_temp.demo_entrada('7709990000059', 'PAN-02', -6, 15, 3600, 'cruiz', 13, 6.5);
    PERFORM pg_temp.demo_venta(pt1, 5, 'dmorales', 12, 9);
    PERFORM pg_temp.demo_venta(pt1, 4, 'cruiz', 10, 17.5);
    PERFORM pg_temp.demo_venta(pt1, 4, 'dmorales', 8, 9.5);
    pt2 := pg_temp.demo_entrada('7709990000059', 'PAN-03', 1, 15, 3700, 'cruiz', 6, 6.5);
    PERFORM pg_temp.demo_movimiento(pt1, 'BAJA_VENCIMIENTO', 2, 'dmorales', 5, 8);
    PERFORM pg_temp.demo_venta(pt2, 4, 'cruiz', 5, 17);
    PERFORM pg_temp.demo_venta(pt2, 5, 'dmorales', 3, 9);
    PERFORM pg_temp.demo_entrada('7709990000059', 'PAN-04', 6, 10, 3700, 'cruiz', 1, 6.5);
    PERFORM pg_temp.demo_venta(pt2, 3, 'cruiz', 1, 17.5);

    -- Arroz a granel (alta rotación, sin vencimiento): FEFO por fecha de ingreso entre dos lotes.
    ar1 := pg_temp.demo_entrada('7709990000073', 'ARZ-01', NULL, 50, 3100, 'lperez', 35, 9);
    PERFORM pg_temp.demo_venta(ar1, 8.5, 'dmorales', 32, 10);
    PERFORM pg_temp.demo_venta(ar1, 10, 'cruiz', 28, 17);
    PERFORM pg_temp.demo_venta(ar1, 9.5, 'dmorales', 24, 11);
    PERFORM pg_temp.demo_venta(ar1, 12, 'cruiz', 20, 18.5);
    PERFORM pg_temp.demo_venta(ar1, 7.5, 'dmorales', 16, 9.5);
    ar2 := pg_temp.demo_entrada('7709990000073', 'ARZ-02', NULL, 50, 3200, 'lperez', 15, 9);
    v_ref := gen_random_uuid();
    PERFORM pg_temp.demo_venta(ar1, 2.5, 'cruiz', 12, 16.5, v_ref);
    PERFORM pg_temp.demo_venta(ar2, 3.5, 'cruiz', 12, 16.5, v_ref);
    PERFORM pg_temp.demo_venta(ar2, 10, 'dmorales', 8, 10.5);
    PERFORM pg_temp.demo_venta(ar2, 11.5, 'cruiz', 4, 17);
    PERFORM pg_temp.demo_venta(ar2, 7, 'dmorales', 1, 10);

    -- Gaseosa cola (alta rotación): un agotamiento y queda bajo el mínimo (6 de 12).
    gc1 := pg_temp.demo_entrada('7709990000134', 'GCO-01', 60, 48, 4100, 'lperez', 30, 8.5);
    PERFORM pg_temp.demo_venta(gc1, 12, 'cruiz', 28, 18);
    PERFORM pg_temp.demo_venta(gc1, 10, 'dmorales', 24, 11.5);
    PERFORM pg_temp.demo_venta(gc1, 12, 'cruiz', 21, 18.5);
    PERFORM pg_temp.demo_venta(gc1, 8, 'dmorales', 17, 10);
    PERFORM pg_temp.demo_venta(gc1, 6, 'cruiz', 13, 17);
    gc2 := pg_temp.demo_entrada('7709990000134', 'GCO-02', 90, 24, 4150, 'lperez', 11, 9);
    PERFORM pg_temp.demo_venta(gc2, 8, 'dmorales', 8, 11);
    PERFORM pg_temp.demo_venta(gc2, 6, 'cruiz', 4, 18);
    PERFORM pg_temp.demo_venta(gc2, 4, 'dmorales', 1, 12);

    -- Yogur: un lote vencido con existencia, pendiente de baja.
    yo1 := pg_temp.demo_entrada('7709990000028', 'YOG-01', -3, 10, 5600, 'lperez', 16, 8);
    PERFORM pg_temp.demo_venta(yo1, 2, 'dmorales', 14, 10);
    PERFORM pg_temp.demo_venta(yo1, 2, 'cruiz', 10, 17);
    PERFORM pg_temp.demo_venta(yo1, 1, 'dmorales', 6, 9);
    PERFORM pg_temp.demo_entrada('7709990000028', 'YOG-02', 10, 6, 5700, 'lperez', 2, 8);

    -- Queso: una baja por daño; vence en 5 días y queda bajo el mínimo (2 de 3).
    qc1 := pg_temp.demo_entrada('7709990000035', 'QSO-01', 5, 8, 7200, 'lperez', 9, 8);
    PERFORM pg_temp.demo_venta(qc1, 2, 'cruiz', 7, 17);
    PERFORM pg_temp.demo_venta(qc1, 2, 'dmorales', 4, 10);
    PERFORM pg_temp.demo_movimiento(qc1, 'BAJA_DANO', 1, 'dmorales', 3, 9);
    PERFORM pg_temp.demo_venta(qc1, 1, 'cruiz', 2, 18.5);

    -- Arepas: vencen en 3 días.
    am1 := pg_temp.demo_entrada('7709990000066', 'ARE-01', 3, 12, 3000, 'cruiz', 4, 6.5);
    PERFORM pg_temp.demo_venta(am1, 3, 'dmorales', 3, 9.5);
    PERFORM pg_temp.demo_venta(am1, 2, 'cruiz', 1, 17);

    -- Fríjol por libra.
    fr1 := pg_temp.demo_entrada('7709990000080', 'FRJ-01', NULL, 30, 4300, 'lperez', 25, 9);
    PERFORM pg_temp.demo_venta(fr1, 4, 'dmorales', 22, 10);
    PERFORM pg_temp.demo_venta(fr1, 5.5, 'cruiz', 15, 17.5);
    PERFORM pg_temp.demo_venta(fr1, 6, 'dmorales', 9, 11);
    PERFORM pg_temp.demo_venta(fr1, 4.5, 'cruiz', 3, 18);

    -- Azúcar: queda bajo el mínimo (4,5 kg de 5).
    az1 := pg_temp.demo_entrada('7709990000097', 'AZU-01', NULL, 25, 3300, 'lperez', 20, 9);
    PERFORM pg_temp.demo_venta(az1, 5, 'dmorales', 18, 10.5);
    PERFORM pg_temp.demo_venta(az1, 6, 'cruiz', 11, 17);
    PERFORM pg_temp.demo_venta(az1, 5.5, 'dmorales', 6, 10);
    PERFORM pg_temp.demo_venta(az1, 4, 'cruiz', 2, 17.5);

    -- Aceite: ajuste negativo por conteo físico (RF-18).
    ac1 := pg_temp.demo_entrada('7709990000103', 'ACE-01', NULL, 12, 10400, 'lperez', 21, 9);
    PERFORM pg_temp.demo_venta(ac1, 2, 'cruiz', 19, 17);
    PERFORM pg_temp.demo_venta(ac1, 3, 'dmorales', 12, 9.5);
    PERFORM pg_temp.demo_venta(ac1, 2, 'cruiz', 5, 18);
    PERFORM pg_temp.demo_movimiento(ac1, 'AJUSTE_NEGATIVO', 1, 'lperez', 2, 19,
            'Conteo semanal: falta una botella en la estantería');

    -- Panela: ajuste positivo que corrige una venta registrada de más (RN-06).
    pa1 := pg_temp.demo_entrada('7709990000110', 'PNL-01', NULL, 24, 2600, 'lperez', 18, 9);
    PERFORM pg_temp.demo_venta(pa1, 6, 'dmorales', 16, 10);
    PERFORM pg_temp.demo_venta(pa1, 5, 'cruiz', 9, 17);
    v_venta := pg_temp.demo_venta(pa1, 4, 'dmorales', 4, 11);
    PERFORM pg_temp.demo_movimiento(pa1, 'AJUSTE_POSITIVO', 1, 'lperez', 1, 19,
            'Conteo: la venta se registró con 4 unidades y eran 3', NULL, v_venta);

    -- Café.
    ca1 := pg_temp.demo_entrada('7709990000127', 'CAF-01', 120, 10, 7400, 'lperez', 26, 9);
    PERFORM pg_temp.demo_venta(ca1, 2, 'dmorales', 20, 10);
    PERFORM pg_temp.demo_venta(ca1, 2, 'cruiz', 10, 17);
    PERFORM pg_temp.demo_venta(ca1, 1, 'dmorales', 3, 9.5);

    -- Agua.
    aw1 := pg_temp.demo_entrada('7709990000141', 'AGU-01', 300, 48, 1100, 'lperez', 15, 9);
    PERFORM pg_temp.demo_venta(aw1, 10, 'cruiz', 12, 17.5);
    PERFORM pg_temp.demo_venta(aw1, 12, 'dmorales', 7, 11);
    PERFORM pg_temp.demo_venta(aw1, 8, 'cruiz', 2, 18);

    -- Jabón: una baja con motivo «Otro».
    jb1 := pg_temp.demo_entrada('7709990000158', 'JAB-01', NULL, 12, 2800, 'lperez', 24, 9);
    PERFORM pg_temp.demo_venta(jb1, 2, 'dmorales', 17, 10);
    PERFORM pg_temp.demo_venta(jb1, 3, 'cruiz', 8, 17);
    PERFORM pg_temp.demo_movimiento(jb1, 'BAJA_OTRO', 1, 'dmorales', 6, 8.5, 'Se usó para la limpieza de la tienda');

    -- Papel higiénico: agotado.
    ph1 := pg_temp.demo_entrada('7709990000165', 'PAP-01', NULL, 10, 5900, 'lperez', 22, 9);
    PERFORM pg_temp.demo_venta(ph1, 3, 'cruiz', 14, 17);
    PERFORM pg_temp.demo_venta(ph1, 4, 'dmorales', 7, 10);
    PERFORM pg_temp.demo_venta(ph1, 3, 'cruiz', 2, 16);

    -- Salchichón.
    sa1 := pg_temp.demo_entrada('7709990000172', 'SAL-01', 20, 6, 6500, 'lperez', 11, 9);
    PERFORM pg_temp.demo_venta(sa1, 2, 'dmorales', 6, 10);

    -- Tomate por libra: un lote vencido con existencia y otro que vence en 4 días.
    to1 := pg_temp.demo_entrada('7709990000189', 'TOM-01', -1, 20, 1600, 'cruiz', 5, 6.5);
    PERFORM pg_temp.demo_venta(to1, 6, 'dmorales', 4, 9);
    PERFORM pg_temp.demo_venta(to1, 5.5, 'cruiz', 2, 17);
    PERFORM pg_temp.demo_entrada('7709990000189', 'TOM-02', 4, 15, 1700, 'cruiz', 1, 6.5);

    -- Cebolla: queda justo en el mínimo (5 lb).
    ce1 := pg_temp.demo_entrada('7709990000196', 'CEB-01', 10, 15, 1300, 'cruiz', 8, 6.5);
    PERFORM pg_temp.demo_venta(ce1, 3, 'dmorales', 6, 9);
    PERFORM pg_temp.demo_venta(ce1, 4.5, 'cruiz', 3, 17);
    PERFORM pg_temp.demo_venta(ce1, 2.5, 'dmorales', 1, 10);

    -- Lo que hace la tarea diaria (RF-22): los lotes con fecha pasada quedan VENCIDO.
    PERFORM marcar_lotes_vencidos(pg_temp.demo_hoy());

    -- Los disparadores registran los agotamientos con la hora de la carga; aquí quedan con las fechas de la historia
    -- y con los clientes que pidieron el producto sin poder comprarlo (RF-32). La gaseosa no tuvo solicitudes: su
    -- agotamiento no cuenta para AG.
    DELETE FROM evento_agotamiento
     WHERE producto_id IN (SELECT id FROM producto WHERE codigo LIKE '77099900%');
    INSERT INTO evento_agotamiento (producto_id, inicio, fin, solicitudes_no_atendidas)
    SELECT p.id, pg_temp.demo_momento(e.dias_inicio, e.hora_inicio),
           CASE WHEN e.dias_fin IS NULL THEN NULL ELSE pg_temp.demo_momento(e.dias_fin, e.hora_fin) END,
           e.solicitudes
      FROM (VALUES ('7709990000011', 21, 18.5, 19,   7.5,  4),
                   ('7709990000059', 20, 19.0, 13,   6.5,  6),
                   ('7709990000134', 13, 17.0, 11,   9.0,  0),
                   ('7709990000042',  2, 18.0, NULL, NULL, 3),
                   ('7709990000165',  2, 16.0, NULL, NULL, 1))
           AS e (codigo, dias_inicio, hora_inicio, dias_fin, hora_fin, solicitudes)
      JOIN producto p ON p.codigo = e.codigo;

    INSERT INTO parametro_sistema (clave, valor, descripcion)
    VALUES ('datos_demostracion', to_char(pg_temp.demo_hoy(), 'YYYY-MM-DD'),
            'Fecha en que se cargaron los datos de demostración (solo en desarrollo).');
END;
$demo$;

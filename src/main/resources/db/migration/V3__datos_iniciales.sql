-- =====================================================================
-- V3 · Datos iniciales
--
-- El primer administrador NO se crea aquí: ninguna contraseña va en un
-- archivo versionado. Lo creará la aplicación al arrancar con las variables
-- ADMIN_USER_INICIAL y ADMIN_PASSWORD_INICIAL cuando el inicio de sesión
-- use la tabla usuario (Sprint 1, RF-01 y RF-03; docs/ARQUITECTURA.md §7).
-- =====================================================================

INSERT INTO parametro_sistema (clave, valor, descripcion) VALUES
    ('dias_alerta_vencimiento', '7',
     'Días de anticipación para las alertas de vencimiento (RF-21).');

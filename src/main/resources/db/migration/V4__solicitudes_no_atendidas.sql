-- =====================================================================
-- V4: solicitudes no atendidas en cada agotamiento (RF-32)
--
-- El indicador AG del instrumento de medición (Tabla 7.1 del anteproyecto,
-- REQUISITOS §7) cuenta un agotamiento de un producto de alta rotación solo
-- si al menos un cliente pidió el producto y no se le pudo vender.
-- Cada vez que pasa, el usuario pulsa «Un cliente lo pidió» en Alertas y el
-- contador del agotamiento abierto del producto sube en uno.
-- =====================================================================
ALTER TABLE evento_agotamiento
    ADD COLUMN solicitudes_no_atendidas INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_evento_agotamiento_solicitudes CHECK (solicitudes_no_atendidas >= 0);

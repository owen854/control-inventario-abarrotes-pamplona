#!/usr/bin/env bash
# Exporta la base completa (tablas, funciones, disparadores, índices y datos) como un script SQL legible,
# con INSERT por fila, que se puede ejecutar con psql o en la herramienta de consultas de pgAdmin.
#
# Uso:  scripts/exportar-base.sh [archivo]     (por defecto base-de-datos/inventario_completo.sql)
# La conexión se configura como en scripts/conexion.sh (normalmente, la base de .env).
# Para regenerar base-de-datos/inventario_completo.sql, exporta una base recién creada por la aplicación
# con el perfil dev (solo esquema y datos de demostración), no la base en la que has estado trabajando.
set -euo pipefail
. "$(dirname "$0")/conexion.sh"

destino="${1:-$RAIZ/base-de-datos/inventario_completo.sql}"
mkdir -p "$(dirname "$destino")"
parcial="$destino.parcial"
trap 'rm -f "$parcial"' EXIT

{
	cat <<EOF
-- =====================================================================
-- Base de datos completa del sistema de inventario (PostgreSQL 16)
-- Generada el $(date +%d/%m/%Y) con scripts/exportar-base.sh a partir de la base '$BASE'.
--
-- Contiene: las tablas, índices, funciones y disparadores de las migraciones
-- V1 a V3 (src/main/resources/db/migration), los datos de demostración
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

EOF
	# Las líneas \restrict y \unrestrict son órdenes exclusivas de psql: se quitan para que también sirva en pgAdmin.
	ejecutar_pg pg_dump --format=plain --column-inserts --no-owner --no-privileges --dbname="$(uri_conexion)" </dev/null |
		tr -d '\r' | grep -v -E '^\\(un)?restrict '
} >"$parcial"

grep -q 'CREATE TABLE public.movimiento' "$parcial" || fallar "la exportación quedó incompleta; no se guardó."
mv "$parcial" "$destino"
echo "Base exportada en $destino ($(grep -c '^INSERT INTO' "$destino") filas de datos)."

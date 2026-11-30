#!/usr/bin/env bash
# Restaura un respaldo de scripts/respaldo.sh y verifica que los datos cuadren (RNF-10).
#
# Uso:  scripts/restaurar.sh <archivo.dump> [base_destino]
#   Por defecto restaura en <base>_restauracion, una base aparte: sirve para probar el respaldo sin tocar
#   la base de trabajo. Si la base destino ya existe, se detiene.
#   Para reemplazar una base existente (por ejemplo la de la aplicación, después de detenerla):
#     REEMPLAZAR=si scripts/restaurar.sh <archivo.dump> <base>
# El usuario de la conexión necesita permiso para crear bases de datos.
set -euo pipefail
. "$(dirname "$0")/conexion.sh"

archivo="${1:-}"
[ -n "$archivo" ] || fallar "indique el archivo de respaldo. Uso: scripts/restaurar.sh <archivo.dump> [base_destino]"
[ -f "$archivo" ] || fallar "no existe el archivo $archivo."
destino="${2:-${BASE}_restauracion}"
[[ "$destino" =~ ^[a-z_][a-z0-9_]{0,62}$ ]] || fallar "nombre de base no válido: $destino (minúsculas, números y _)."

if [ "$(consulta postgres "SELECT count(*) FROM pg_database WHERE datname = '$destino'")" != "0" ]; then
	[ "${REEMPLAZAR:-no}" = "si" ] ||
		fallar "la base $destino ya existe. Elija otro nombre o, si de verdad quiere reemplazarla, use REEMPLAZAR=si."
	echo "Reemplazando la base $destino..."
	consulta postgres "DROP DATABASE \"$destino\" WITH (FORCE)" >/dev/null
fi
consulta postgres "CREATE DATABASE \"$destino\"" >/dev/null

ejecutar_pg pg_restore --no-owner --no-privileges --exit-on-error --dbname="$(uri_conexion "$destino")" <"$archivo"
echo "Respaldo restaurado en la base $destino."

# Verificación: conteos y la invariante de RNF-07 (la existencia de cada lote = suma de sus movimientos).
resumen="$(consulta "$destino" "SELECT (SELECT count(*) FROM producto) || ' productos, ' || (SELECT count(*) FROM lote)
	|| ' lotes, ' || (SELECT count(*) FROM movimiento) || ' movimientos, ' || (SELECT count(*) FROM usuario) || ' usuarios'")"
descuadres="$(consulta "$destino" "SELECT count(*) FROM lote l WHERE l.cantidad_actual <> coalesce((SELECT sum(CASE WHEN
	m.tipo IN ('ENTRADA', 'AJUSTE_POSITIVO') THEN m.cantidad ELSE -m.cantidad END) FROM movimiento m WHERE m.lote_id = l.id), 0)")"
echo "Contenido: $resumen."
[ "$descuadres" = "0" ] || fallar "$descuadres lotes no cuadran con sus movimientos."
echo "Verificación correcta: todos los lotes cuadran con sus movimientos."

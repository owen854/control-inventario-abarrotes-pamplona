#!/usr/bin/env bash
# Respaldo de la base de datos con pg_dump (RNF-10): un archivo comprimido por ejecución.
#
# Uso:  scripts/respaldo.sh [carpeta]
#   carpeta          dónde guardar el respaldo (por defecto ./respaldos, fuera de git).
#   RETENCION_DIAS   días que se conservan los respaldos de la carpeta (por defecto 30, el mínimo del piloto).
# La conexión se configura como en scripts/conexion.sh. Programación diaria: docs/OPERACION.md.
set -euo pipefail
. "$(dirname "$0")/conexion.sh"

carpeta="${1:-$RAIZ/respaldos}"
retencion="${RETENCION_DIAS:-30}"
[[ "$retencion" =~ ^[0-9]+$ ]] && [ "$retencion" -ge 30 ] || fallar "RETENCION_DIAS debe ser un número de 30 o más."
mkdir -p "$carpeta"

archivo="$carpeta/${BASE}_$(date +%Y-%m-%d_%H%M%S).dump"
parcial="$archivo.parcial"
trap 'rm -f "$parcial"' EXIT

ejecutar_pg pg_dump --format=custom --no-owner --no-privileges --dbname="$(uri_conexion)" </dev/null >"$parcial"
# Un respaldo que pg_restore no puede leer no sirve: se revisa antes de darlo por bueno.
objetos="$(ejecutar_pg pg_restore --list <"$parcial" | grep -c ' TABLE DATA ' || true)"
[ "$objetos" -gt 0 ] || fallar "el respaldo quedó vacío o dañado; no se guardó."
mv "$parcial" "$archivo"
echo "Respaldo creado: $archivo ($(du -h "$archivo" | cut -f1), $objetos tablas con datos)"

# Retención: solo borra respaldos .dump de esta carpeta con más días que RETENCION_DIAS.
find "$carpeta" -maxdepth 1 -type f -name "${BASE}_*.dump" -mtime +"$retencion" -print -delete |
	sed 's/^/Respaldo antiguo eliminado: /'

# Funciones comunes de scripts/respaldo.sh y scripts/restaurar.sh (no se ejecuta solo).
#
# Conexión: DB_URL (jdbc:postgresql://host:puerto/base?parametros, la misma de la aplicación) o DB_HOST,
# DB_PORT y DB_NAME; usuario y clave en DB_USER y DB_PASSWORD. Se leen del entorno y, si faltan, del archivo .env.
# Herramientas: por defecto pg_dump, pg_restore y psql de la imagen Docker PG_IMAGEN (postgres:16-alpine, la
# misma versión del servidor). Con PG_HERRAMIENTAS=local se usan las instaladas en el equipo.

RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export MSYS_NO_PATHCONV=1

fallar() {
	echo "Error: $*" >&2
	exit 1
}

cargar_variables() {
	local archivo="$RAIZ/.env" linea clave
	[ -f "$archivo" ] || return 0
	while IFS= read -r linea || [ -n "$linea" ]; do
		linea="${linea%$'\r'}"
		clave="${linea%%=*}"
		case "$clave" in
			DB_URL | DB_HOST | DB_PORT | DB_NAME | DB_USER | DB_PASSWORD)
				# Lo que ya está en el entorno tiene prioridad sobre .env.
				if [ -z "${!clave+x}" ]; then
					export "$clave=${linea#*=}"
				fi
				;;
		esac
	done <"$archivo"
}

cargar_variables
[ -n "${DB_USER:-}" ] || fallar "falta DB_USER (en el entorno o en .env)."
export PGUSER="$DB_USER" PGPASSWORD="${DB_PASSWORD:-}"

if [ "${PG_HERRAMIENTAS:-docker}" = "docker" ]; then
	command -v docker >/dev/null 2>&1 || fallar "no se encontró docker. Instálelo o use PG_HERRAMIENTAS=local."
	PG_IMAGEN="${PG_IMAGEN:-postgres:16-alpine}"
fi

# Servidor, base y parámetros de la conexión, a partir de DB_URL o de DB_HOST, DB_PORT y DB_NAME.
if [ -n "${DB_URL:-}" ]; then
	resto="${DB_URL#jdbc:postgresql://}"
	SERVIDOR="${resto%%/*}"
	resto="${resto#*/}"
	BASE="${resto%%\?*}"
	PARAMETROS=""
	case "$resto" in *\?*) PARAMETROS="?${resto#*\?}" ;; esac
else
	SERVIDOR="${DB_HOST:-localhost}:${DB_PORT:-5433}"
	BASE="${DB_NAME:-inventario}"
	PARAMETROS=""
fi
# Desde un contenedor, el equipo local se llama host.docker.internal.
if [ "${PG_HERRAMIENTAS:-docker}" = "docker" ]; then
	SERVIDOR="$(printf '%s' "$SERVIDOR" | sed -E 's/^(localhost|127\.0\.0\.1)(:|$)/host.docker.internal\2/')"
fi

# uri_conexion [base]: URI de libpq sin usuario ni clave (van en PGUSER y PGPASSWORD).
uri_conexion() {
	printf 'postgresql://%s/%s%s' "$SERVIDOR" "${1:-$BASE}" "$PARAMETROS"
}

# ejecutar_pg <herramienta> [argumentos...]: la entrada y la salida estándar pasan sin cambios.
ejecutar_pg() {
	if [ "${PG_HERRAMIENTAS:-docker}" = "docker" ]; then
		docker run --rm -i -e PGUSER -e PGPASSWORD --add-host=host.docker.internal:host-gateway "$PG_IMAGEN" "$@"
	else
		command -v "$1" >/dev/null 2>&1 || fallar "no se encontró $1. Instale el cliente de PostgreSQL 16 o use Docker."
		"$@"
	fi
}

# consulta <base> <sql>: imprime el resultado sin encabezados.
consulta() {
	ejecutar_pg psql -X -A -t -q -v ON_ERROR_STOP=1 -d "$(uri_conexion "$1")" -c "$2" </dev/null | tr -d '\r'
}

# Operación: imagen Docker, respaldo y restauración

**Base:** RNF-04, RNF-05, RNF-09 y RNF-10 de `docs/REQUISITOS.md`; paquetes 5.2.1 (despliegue con inventario inicial) y 5.3.1 (registros del piloto) de `docs/PLAN_DE_FASES.md`.
**Responsable:** Jeison Clavijo (calidad y despliegue).

---

## 1. Imagen de producción (RNF-09)

El `Dockerfile` compila con el Maven Wrapper y deja una imagen con solo el JRE 17 y la aplicación en capas, que corre con un usuario sin privilegios. La imagen no lleva credenciales: todo llega por variables de entorno.

```bash
docker build -t inventario .
docker run -d --name inventario --env-file .env \
  -e DB_URL=jdbc:postgresql://<host>:<puerto>/<base>?sslmode=require \
  -p 8080:8080 inventario
```

| Variable | Uso |
|---|---|
| `DB_URL` | Conexión JDBC completa. En producción reemplaza a `DB_PORT` y `DB_NAME`. |
| `DB_USER`, `DB_PASSWORD` | Usuario y clave de PostgreSQL. |
| `ADMIN_USER_INICIAL`, `ADMIN_PASSWORD_INICIAL` | Primer administrador, solo si la base no tiene ninguno. Debe cambiar la clave en su primer ingreso. |
| `SPRING_PROFILES_ACTIVE` | La imagen trae `prod`: HTTPS lo termina el proxy del proveedor y la aplicación respeta `X-Forwarded-Proto`. Con `prod`, la cookie de sesión solo viaja por HTTPS (`Secure`), así que el sistema debe usarse con `https://`. |

**Comprobado (30/11/2026):**
- Con el perfil `prod`, la imagen arranca en unos 8 s; Flyway crea el esquema en una base vacía o valida uno existente.
- Detrás de un proxy HTTPS, redirige a `https://…/login`, envía la cabecera HSTS y marca la cookie de sesión como `Secure`.

## 2. Despliegue (5.2.1)

Hay dos caminos, paso a paso, en `docs/PUESTA_EN_MARCHA.md` §3:

- **Servidor propio con Docker:** `compose.produccion.yaml` levanta tres servicios: la aplicación, PostgreSQL 16 sin puertos publicados y Caddy. Caddy recibe el tráfico en 80 y 443, obtiene y renueva el certificado de Let's Encrypt para `DOMINIO` y pasa las peticiones a la aplicación. Probado de punta a punta en local con `DOMINIO=localhost`.
- **Plataforma con PostgreSQL gestionado:** el proveedor construye el `Dockerfile` y las variables del punto 1 se definen en su panel.

Falta elegir el alojamiento (`docs/ARQUITECTURA.md` §10). Después siguen la carga inicial, el primer respaldo con su prueba de restauración y la etiqueta `v1.0.0` (hito H4).

## 3. Respaldo diario (RNF-10)

`scripts/respaldo.sh` guarda un archivo `<base>_<fecha>_<hora>.dump` (formato comprimido de `pg_dump`), revisa que `pg_restore` pueda leerlo y borra los respaldos de esa carpeta con más de 30 días.

```bash
scripts/respaldo.sh                 # en ./respaldos (fuera de git)
scripts/respaldo.sh /ruta/segura    # en otra carpeta
RETENCION_DIAS=45 scripts/respaldo.sh
```

- **Conexión:** usa `DB_URL` (o `DB_HOST`, `DB_PORT`, `DB_NAME`), `DB_USER` y `DB_PASSWORD`, del entorno o del archivo `.env`.
- **Herramientas:** por defecto usa `pg_dump` de la imagen `postgres:16-alpine` (Docker), que coincide con la versión del servidor. Hay dos alternativas:
  - `PG_HERRAMIENTAS=compose` ejecuta las herramientas dentro del contenedor `db` de `compose.produccion.yaml`. Es la opción para el servidor propio, donde la base no publica puertos.
  - `PG_HERRAMIENTAS=local` usa las herramientas instaladas en el equipo, que deben ser versión 16 o superior.
- **En Windows**, se ejecuta desde Git Bash.
- **Copia fuera del equipo:** los respaldos contienen los datos de la tienda. Durante el piloto, copia la carpeta a un segundo lugar (memoria USB o la unidad en la nube del equipo) al menos una vez por semana.

**Programarlo todos los días al cierre de la tienda:**

- Linux (`crontab -e`):
  ```
  30 21 * * * cd /ruta/al/proyecto && scripts/respaldo.sh >> respaldos/respaldo.log 2>&1
  ```
- Windows (Programador de tareas → Crear tarea básica → Diariamente, 9:30 p. m. → Iniciar un programa):
  - Programa: `C:\Program Files\Git\bin\bash.exe`
  - Argumentos: `-lc "cd /c/ruta/al/proyecto && scripts/respaldo.sh >> respaldos/respaldo.log 2>&1"`

Revisa `respaldos/respaldo.log` cada mañana y anota en la bitácora del piloto cualquier día sin respaldo.

## 4. Restauración

`scripts/restaurar.sh` restaura un respaldo y verifica el resultado: cuenta productos, lotes, movimientos y usuarios, y comprueba que la existencia de cada lote sea igual a la suma de sus movimientos (RNF-07).

**Prueba antes del piloto (obligatoria por RNF-10).** Restaura en una base aparte, sin tocar la de trabajo:

```bash
scripts/restaurar.sh respaldos/inventario_2026-12-01_213000.dump
# Respaldo restaurado en la base inventario_restauracion.
# Contenido: 2 productos, 4 lotes, 7 movimientos, 2 usuarios.
# Verificación correcta: todos los lotes cuadran con sus movimientos.
```

Compara los conteos con los de la aplicación y anota el resultado en la bitácora. Si la base destino ya existe, el script se detiene. Para repetir la prueba, bórrala primero o restaura con otro nombre (`scripts/restaurar.sh <archivo> otra_base`).

**Recuperación real** (la base de la aplicación se dañó o se perdió):

1. Detener la aplicación.
2. `REEMPLAZAR=si scripts/restaurar.sh <último respaldo bueno> <base de la aplicación>`. Esto borra la base actual y la reemplaza por el respaldo.
3. Arrancar la aplicación y revisar Existencias y el historial de Movimientos.
4. Registrar la caída en la bitácora de disponibilidad (RNF-04). Todo lo que se registró después del respaldo hay que volver a ingresarlo.

El usuario de la conexión necesita permiso para crear bases de datos. Si el proveedor no lo da, crea la base vacía desde su panel y restaura en ella con `REEMPLAZAR=si`.

**Comprobado (30/11/2026)** con la base de Docker:

- el respaldo y la restauración en una base aparte dieron los mismos conteos y ningún lote descuadrado;
- el script se negó a sobrescribir una base existente sin `REEMPLAZAR=si`;
- la retención borró solo los respaldos propios de más de 30 días;
- la imagen de producción arrancó sobre la base restaurada.

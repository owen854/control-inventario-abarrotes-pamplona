# Guía de puesta en marcha

Cómo poner a correr el sistema, desde el computador de un integrante hasta el servidor del piloto. Detalle técnico de la imagen, los respaldos y la restauración en `docs/OPERACION.md`; uso de cada pantalla en `docs/MANUAL_DE_USUARIO.md`.

| Necesitas… | Sigue |
|---|---|
| Programar o mostrar el sistema en tu computador | Sección 1 |
| Ensayar la versión de producción en tu computador | Sección 2 |
| Publicarlo para la tienda (piloto) | Sección 3 y luego las secciones 4 y 5 |

---

## 1. En tu computador (entorno local)

**Requisitos:** Git, JDK 17 o superior (por ejemplo, Eclipse Temurin) y Docker Desktop.

### 1.1 Arrancar en un paso

Desde la carpeta del proyecto, en PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\iniciar-local.ps1
```

El script hace todo en orden:

1. Crea `.env` a partir de `.env.example` si no existe.
2. Abre Docker Desktop si está cerrado y levanta PostgreSQL. Espera a que la base responda.
3. Arranca la aplicación en <http://localhost:8080>. La primera vez descarga Maven y las dependencias, así que tarda unos minutos.

Para detenerla, presiona `Ctrl + C`.

**Paso a paso a mano** (lo mismo que hace el script): abre Docker Desktop y espera a que diga *Engine running*. Luego ejecuta:

```powershell
docker compose up -d
```
```powershell
.\mvnw.cmd spring-boot:run
```

Si te sale `Connection to localhost:5433 refused`, es que la base no está corriendo: Docker Desktop está cerrado o faltó `docker compose up -d` (sección 6).

### 1.2 Dónde van las credenciales: el archivo `.env`

Todo se configura en **un solo archivo: `.env`**, en la raíz del proyecto. Lo leen dos programas:

- **Docker Compose** (`compose.yaml`) lo lee para crear la base, el usuario y la clave de PostgreSQL.
- **La aplicación** lo lee al arrancar (`spring.config.import=optional:file:.env` en `application.properties`) para conectarse con esos mismos datos.

`.env.example` es **solo la plantilla** que está en git: nada lo lee. `.env` no se sube a git (está en `.gitignore`), así que cada integrante tiene el suyo.

| Variable | Para qué | Valor típico en local |
|---|---|---|
| `DB_NAME` | Nombre de la base | `inventario` |
| `DB_USER` | Usuario de PostgreSQL | `inventario` |
| `DB_PASSWORD` | Clave de ese usuario | la que quieras |
| `DB_PORT` | Puerto de la base en tu equipo | `5433` (Docker) o `5432` (PostgreSQL de Windows, sección 1.5) |
| `ADMIN_USER_INICIAL`, `ADMIN_PASSWORD_INICIAL` | Primer administrador, solo si la base no tiene ninguno | `admin` y una clave |
| `DOMINIO` | Solo para la versión de producción (secciones 2 y 3) | `localhost` |

No escribas credenciales en `application.properties` ni en otro archivo versionado: ese archivo solo trae valores por defecto (`${DB_PORT:5433}`…) que se reemplazan con los de `.env`.

Ten en cuenta tres cosas:

- **Arranca desde la carpeta del proyecto.** La aplicación busca `.env` en la carpeta desde la que se arranca. Si la ejecutas desde un IDE, configura esa carpeta como directorio de trabajo.
- **Cambiar `DB_PASSWORD` cuando la base ya existe no cambia la clave real.** PostgreSQL toma la clave solo al crear la base por primera vez. Para cambiarla, haz una de estas dos cosas:
  - entra a la base y ejecuta `ALTER USER inventario PASSWORD 'nueva';`, o
  - borra y recrea la base con `docker compose down -v` (pierdes los datos; los de demostración se vuelven a cargar solos).
- **`.env` también tiene variables de producción.** `DOMINIO` solo la usa la versión de producción.

### 1.3 Usuarios y datos de demostración

En local (perfil `dev`), al arrancar por primera vez, la aplicación crea la base sola y además carga datos de demostración:

- **Esquema:** Flyway ejecuta las migraciones de `src/main/resources/db/migration`: tablas, índices, funciones, disparadores y parámetros.
- **Datos de demostración:** después ejecuta `src/main/resources/db/demo/R__datos_de_demostracion.sql`. Son 7 categorías, 5 proveedores y 20 productos, con un mes de entradas, ventas, bajas y ajustes. Dejan alertas de cada tipo e historial para los indicadores PV y AG.

Los datos de demostración se cargan **una sola vez por base**. En producción y en las pruebas **nunca se cargan**.

| Usuario | Perfil | Contraseña |
|---|---|---|
| `lperez` (Luis Pérez) | Administrador | `Tienda2026` |
| `dmorales` (Diana Morales) | Operador | `Tienda2026` |
| `cruiz` (Carlos Ruiz) | Operador | `Tienda2026` |
| `mtorres` (Marta Torres) | Operador desactivado: no puede ingresar | `Tienda2026` |

Estas claves son solo para tu computador. El administrador de `ADMIN_USER_INICIAL` solo se crea si la base no tiene ningún administrador; con los datos de demostración ya existe `lperez`, así que en una base nueva entras con él.

Para **volver a empezar desde cero**, ejecuta lo siguiente y vuelve a arrancar la aplicación: se recrea la base y se vuelven a cargar los datos de demostración, con fechas al día.

```powershell
docker compose down -v
```

### 1.4 Ver la base en pgAdmin

La base del proyecto **vive dentro de Docker**, no en el PostgreSQL instalado en Windows. Para verla en pgAdmin, registra un servidor nuevo:

- **General → Nombre:** `Inventario (Docker)`
- **Conexión → Host:** `localhost` · **Puerto:** `5433` · **Base de mantenimiento:** el valor de `DB_NAME` · **Usuario** y **Contraseña:** los de `DB_USER` y `DB_PASSWORD` en `.env`

Docker Desktop debe estar abierto. El servidor que pgAdmin trae registrado (puerto 5432) es el PostgreSQL de Windows: es otro servidor distinto.

### 1.5 Usar el PostgreSQL instalado en Windows en lugar de Docker

Si prefieres no depender de Docker, la aplicación funciona igual con tu PostgreSQL de Windows (16 o superior):

1. En `.env`, pon `DB_PORT=5432`, y en `DB_USER` y `DB_PASSWORD` el usuario y la clave de esa instalación (por ejemplo, `postgres`).
2. Arranca con `scripts\iniciar-local.ps1`. Con `DB_PORT=5432` no usa Docker: crea la base `DB_NAME` si no existe y arranca la aplicación. Sin el script, crea primero la base vacía en pgAdmin y luego ejecuta `.\mvnw.cmd spring-boot:run`.

Las tablas y los datos de demostración los crea la aplicación, igual que con Docker.

### 1.6 El script completo de la base

`base-de-datos/inventario_completo.sql` es la base entera en un solo archivo:

- tablas, índices, funciones y disparadores;
- los datos de demostración;
- el historial de Flyway.

Sirve para revisarla o para cargarla a mano en una base **vacía**, con psql o con la herramienta de consultas de pgAdmin. La aplicación no lo necesita, porque crea la base sola.

Si cambian las migraciones o los datos de demostración, regéneralo con `scripts/exportar-base.sh`, que trae las instrucciones en su encabezado.

**Para revisar un cambio:** ejecuta `.\mvnw.cmd verify`. Corre todas las pruebas y la regla de cobertura, lo mismo que el CI en cada PR.

## 2. Ensayar la versión de producción en tu computador

Con Docker Desktop basta. Levanta la misma combinación del servidor (aplicación, PostgreSQL y Caddy con HTTPS), con un certificado de prueba:

1. En `.env`, pon `DOMINIO=localhost`.
2. Levanta la versión de producción:
   ```powershell
   docker compose -f compose.produccion.yaml up -d --build
   ```
3. Abre <https://localhost>. El navegador avisa que el certificado no es de confianza (es local); acepta para continuar.
4. Para terminar el ensayo, usa `docker compose -f compose.produccion.yaml down -v`. Esto borra los datos del ensayo, no los de desarrollo: usa otro nombre de proyecto y otros volúmenes.

## 3. Publicarlo para la tienda

El sistema funciona en dos tipos de alojamiento; la elección es del responsable de despliegue (`docs/ARQUITECTURA.md` §10). En los dos, el piloto exige HTTPS (RNF-04, RNF-05).

### Opción A: servidor propio (VPS) con Docker. Recomendada: es la que ya está probada de punta a punta.

**Qué se necesita:**
- **Servidor:** Linux (por ejemplo, Ubuntu 24.04) con 2 GB de RAM (1 GB como mínimo) y los puertos 22, 80 y 443 abiertos.
- **Dominio o subdominio** (puede ser gratuito) con un registro DNS tipo A que apunte a la IP del servidor. Caddy lo necesita para obtener el certificado HTTPS de Let's Encrypt.

**Pasos, en el servidor:**

1. Instala Docker y Git:
   ```bash
   curl -fsSL https://get.docker.com | sudo sh
   sudo apt-get install -y git
   sudo usermod -aG docker $USER    # luego cierra la sesión SSH y vuelve a entrar
   ```
2. Clona el repositorio. Como es privado, ingresa con una cuenta que tenga acceso o con un token de solo lectura.
   ```bash
   git clone https://github.com/owen854/control-inventario-abarrotes-pamplona.git ~/inventario
   cd ~/inventario
   ```
3. Configura el sistema:
   ```bash
   cp .env.example .env
   nano .env          # claves largas y distintas; DOMINIO=el dominio del paso anterior
   chmod 600 .env     # solo tu usuario puede leerlo
   ```
   `DB_PORT` no se usa en producción: la base no publica puertos.
4. Levanta todo:
   ```bash
   docker compose -f compose.produccion.yaml up -d --build
   docker compose -f compose.produccion.yaml logs -f app    # espera "Started InventarioApplication"; Ctrl+C para salir
   ```
5. Abre `https://<tu dominio>` desde un teléfono y entra con el administrador inicial.

**Después de cada integración en `main`**, actualiza el servidor:

```bash
cd ~/inventario && git pull && docker compose -f compose.produccion.yaml up -d --build
```

Las migraciones de Flyway se aplican solas al arrancar. Haz un respaldo antes de actualizar (sección 5).

### Opción B: plataforma con contenedores y PostgreSQL gestionado

Úsala si el proveedor elegido construye imágenes Docker y ofrece PostgreSQL 16 con HTTPS incluido.

1. Crea la base PostgreSQL en el panel del proveedor.
2. Crea el servicio desde este repositorio (rama `main`) usando el `Dockerfile`.
3. Define estas variables en el panel, nunca en archivos del repositorio:
   - `DB_URL`, con el formato `jdbc:postgresql://<host>:<puerto>/<base>?sslmode=require`;
   - `DB_USER` y `DB_PASSWORD`;
   - `ADMIN_USER_INICIAL` y `ADMIN_PASSWORD_INICIAL`.
4. Puerto del servicio: 8080. La imagen ya trae el perfil `prod`.

Los respaldos se hacen desde el computador del responsable, con `DB_URL` en su `.env` (sección 5), si el proveedor permite conexiones externas a la base.

## 4. Primeros pasos antes del piloto

En este orden, con el administrador:

1. Cambia la contraseña inicial.
2. **Configuración:** días de anticipación de las alertas de vencimiento (7 por defecto; lo confirma el propietario).
3. **Usuarios:** crea a los empleados con perfil Operador y entrégales su contraseña temporal.
4. **Categorías** y **Proveedores**.
5. **Productos:** marca bien **Perecedero** y **Alta rotación**. Alta rotación debe seguir la lista del paquete 2.1.2, porque de ella sale el indicador AG.
6. **Carga inicial:** haz el conteo físico de la tienda, llena la plantilla CSV (un lote por fila), revisa la vista previa y confirma. Se hace una sola vez.
7. Revisa **Existencias** y **Alertas** con el propietario.
8. Haz el primer respaldo y la prueba de restauración (sección 5) y anótalos en la bitácora.
9. Capacita a los usuarios con `docs/MANUAL_DE_USUARIO.md` y etiqueta la versión `v1.0.0` en GitHub (hito H4).

## 5. Operación durante el piloto

**Respaldo diario (RNF-10):**

- En la opción A se ejecuta en el servidor, dentro del contenedor de la base.
- En la opción B se ejecuta desde el computador del responsable, sin `PG_HERRAMIENTAS`.

```bash
mkdir -p ~/respaldos
PG_HERRAMIENTAS=compose scripts/respaldo.sh ~/respaldos               # probarlo a mano
crontab -e                                                            # y programarlo todos los días:
30 21 * * * cd ~/inventario && PG_HERRAMIENTAS=compose scripts/respaldo.sh ~/respaldos >> ~/respaldos/respaldo.log 2>&1
```

Además, copia los respaldos fuera del servidor al menos una vez por semana, por ejemplo con `scp` a tu computador.

**Prueba de restauración**, antes de empezar el piloto: restaura en una base aparte; la de trabajo no se toca.

```bash
PG_HERRAMIENTAS=compose scripts/restaurar.sh ~/respaldos/<archivo>.dump
```

**Si la base se daña:**

```bash
docker compose -f compose.produccion.yaml stop app
PG_HERRAMIENTAS=compose REEMPLAZAR=si scripts/restaurar.sh ~/respaldos/<último>.dump inventario
docker compose -f compose.produccion.yaml start app
```

El último argumento es el valor de `DB_NAME`. Registra la caída en la bitácora de disponibilidad (RNF-04).

**Comandos útiles:**

| Para… | Comando |
|---|---|
| Ver si todo está arriba | `docker compose -f compose.produccion.yaml ps` |
| Ver el registro de la aplicación | `docker compose -f compose.produccion.yaml logs --tail 200 app` |
| Reiniciar la aplicación | `docker compose -f compose.produccion.yaml restart app` |
| Ver el espacio en disco | `df -h` |

Los contenedores se reinician solos si el servidor se reinicia (`restart: unless-stopped`).

## 6. Problemas frecuentes

| Síntoma | Causa probable y solución |
|---|---|
| La aplicación no arranca: «No hay ningún administrador» | La base está vacía y faltan `ADMIN_USER_INICIAL` y `ADMIN_PASSWORD_INICIAL` en `.env`. |
| `Defina DB_PASSWORD` o `Defina DOMINIO` al levantar | Falta esa variable en `.env`. |
| El sitio no abre por HTTPS o Caddy reporta errores de certificado | El dominio todavía no apunta a la IP del servidor, o los puertos 80 y 443 están cerrados. Revisa con `docker compose -f compose.produccion.yaml logs caddy`. |
| Se puede ingresar, pero la sesión se pierde enseguida | Se está entrando por HTTP. En producción la cookie de sesión solo viaja por HTTPS; usa siempre `https://`. |
| `Connection to localhost:5433 refused` al arrancar en local | La base no está corriendo: Docker Desktop está cerrado o faltó `docker compose up -d`. Usa `scripts\iniciar-local.ps1`, que hace las dos cosas. Si usas el PostgreSQL de Windows, revisa que `DB_PORT` sea `5432`. |
| Docker Desktop está abierto pero el motor no arranca y su registro dice `initializing Secrets Engine … engine.sock` | Quedó dañado un archivo de una sesión anterior. Sigue estos pasos: (1) cierra Docker Desktop desde el ícono de la bandeja (*Quit*); (2) renombra la carpeta `%LOCALAPPDATA%\docker-secrets-engine`, por ejemplo a `docker-secrets-engine.viejo`; (3) vuelve a abrir Docker Desktop. **No uses *Reset to factory defaults*: borra la base de datos.** |
| `password authentication failed for user` | La clave de `.env` no es la de la base: se cambió `DB_PASSWORD` después de crearla (sección 1.2), o `DB_PORT` apunta a otro PostgreSQL. |
| La aplicación arranca pero no encuentra `.env` (usuario o clave vacíos) | Se arrancó desde otra carpeta. Arranca desde la raíz del proyecto, o configúrala como directorio de trabajo en el IDE. |
| En pgAdmin no aparece la base `inventario` | Estás mirando el PostgreSQL de Windows (puerto 5432). La base del proyecto está en Docker, en el puerto 5433 (sección 1.4). |
| El puerto 8080 está ocupado en desarrollo | Otra aplicación lo usa. Ciérrala o arranca con `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"`. |

## 7. Lo que falta y no depende del código

| Pendiente | Responsable |
|---|---|
| Elegir el alojamiento (opción A u opción B) y el dominio | Jeison (despliegue) |
| Validar la fórmula de PV con el instrumento 2.2.1: hoy suma unidades de productos con distinta unidad de medida | Cristian (Product Owner), antes del piloto (S13) |
| Puntos pendientes de `docs/REQUISITOS.md` §9: umbral, quién crea productos y lista de alta rotación | Cristian con el propietario |
| Marcar el chequeo de CI como obligatorio en la protección de `main` | Owen (Scrum Master) |
| Etiquetar `v1.0.0` cuando el sistema esté desplegado con la carga inicial | Owen |

# Guía de puesta en marcha

Cómo poner a correr el sistema, desde el computador de un integrante hasta el servidor del piloto. Detalle técnico de la imagen, los respaldos y la restauración en `docs/OPERACION.md`; uso de cada pantalla en `docs/MANUAL_DE_USUARIO.md`.

| Necesitas… | Sigue |
|---|---|
| Programar o mostrar el sistema en tu computador | Sección 1 |
| Ensayar la versión de producción en tu computador | Sección 2 |
| Publicarlo para la tienda (piloto) | Sección 3 y luego las secciones 4 y 5 |

---

## 1. En tu computador, para desarrollo o demostración

**Requisitos:** Git, JDK 17 o superior (por ejemplo, Eclipse Temurin) y Docker Desktop abierto.

1. Clona el repositorio y entra en la carpeta:
   ```powershell
   git clone https://github.com/owen854/control-inventario-abarrotes-pamplona.git
   cd control-inventario-abarrotes-pamplona
   ```
2. Crea tu archivo de configuración a partir de la plantilla. Luego ábrelo y cambia las claves: `ADMIN_PASSWORD_INICIAL` es la contraseña del primer administrador y `DB_PASSWORD` la de la base de datos.
   ```powershell
   Copy-Item .env.example .env
   ```
3. Levanta PostgreSQL. Queda en el puerto 5433 y conserva los datos entre reinicios.
   ```powershell
   docker compose up -d
   ```
4. Arranca la aplicación (perfil `dev`). La primera vez descarga Maven y las dependencias, así que tarda unos minutos.
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```
5. Abre <http://localhost:8080> y entra con `ADMIN_USER_INICIAL` y `ADMIN_PASSWORD_INICIAL`. El sistema pide cambiar esa contraseña en el primer ingreso.

Para detener la aplicación, presiona `Ctrl + C`. `docker compose down` detiene la base y conserva los datos; `docker compose down -v` **borra** todos los datos.

**Para revisar un cambio:** ejecuta `.\mvnw.cmd verify`. Corre las 203 pruebas y la regla de cobertura, lo mismo que el CI en cada PR.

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
| Error de conexión a la base en desarrollo | Docker Desktop no está abierto, o `DB_PORT` en `.env` no coincide con el puerto de la base. |
| El puerto 8080 está ocupado en desarrollo | Otra aplicación lo usa. Ciérrala o arranca con `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"`. |

## 7. Lo que falta y no depende del código

| Pendiente | Responsable |
|---|---|
| Elegir el alojamiento (opción A u opción B) y el dominio | Jeison (despliegue) |
| Validar la fórmula de PV con el instrumento 2.2.1: hoy suma unidades de productos con distinta unidad de medida | Cristian (Product Owner), antes del piloto (S13) |
| Puntos pendientes de `docs/REQUISITOS.md` §9: umbral, quién crea productos y lista de alta rotación | Cristian con el propietario |
| Marcar el chequeo de CI como obligatorio en la protección de `main` | Owen (Scrum Master) |
| Etiquetar `v1.0.0` cuando el sistema esté desplegado con la carga inicial | Owen |

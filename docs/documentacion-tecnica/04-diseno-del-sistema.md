# 4. Diseño del sistema

**Objetivo específico 2** · **EDT 3.2.1** Arquitectura y prueba de concepto · **EDT 3.2.3** Diseño de interfaz
**Criterio de aceptación (Tabla 5.2):** la arquitectura, el modelo de datos y las interfaces corresponden a los requisitos establecidos. El modelo de datos está en el [documento 5](05-modelo-de-datos.md). Las decisiones y su justificación están en [`docs/ARQUITECTURA.md`](../ARQUITECTURA.md).

---

## 4.1 Arquitectura tecnológica

![Figura 5. Arquitectura tecnológica del sistema](diagramas/png/05-arquitectura.png)

*Figura 5. Arquitectura tecnológica del sistema. Elaboración propia.*

Es una aplicación web **monolítica, modular y por capas**, con las páginas generadas en el servidor. Se eligió así porque la usan tres personas en una sola tienda, el equipo es de tres desarrolladores con 16 semanas, y la conexión móvil de la tienda pide páginas livianas (RNF-11).

| Nivel | Tecnología | Responsabilidad |
|---|---|---|
| Cliente | Navegador (Chrome o Edge) en computador o teléfono; HTML, Bootstrap 5.3, CSS y JavaScript locales | Mostrar las páginas; diseño adaptable desde 360 px (RNF-03) |
| Proxy inverso (producción) | Caddy 2 | HTTPS con certificado de Let's Encrypt (RNF-04, RNF-05) |
| Presentación | Thymeleaf | Plantillas y fragmentos; formato colombiano de fechas, cantidades y pesos (RNF-12) |
| Control | Spring MVC, Bean Validation | Recibir la petición, validar el formulario y elegir la vista; patrón POST-redirect-GET |
| Lógica de negocio | Servicios Spring con `@Transactional` | Casos de uso y reglas RN-01 a RN-09; tarea diaria de vencimientos |
| Persistencia | Spring Data JPA, Hibernate, Flyway | Repositorios, entidades y migraciones versionadas del esquema |
| Seguridad (transversal) | Spring Security | Inicio de sesión, perfiles `ADMIN` y `OPERADOR`, BCrypt, CSRF y sesión de 30 minutos |
| Datos | PostgreSQL 16 | Tablas, restricciones, disparadores de inventario y función de lotes vencidos |

Versiones: Java 17, Spring Boot 4.1, PostgreSQL 16, Bootstrap 5.3. Todo es software libre (RNF-13).

## 4.2 Paquetes

![Figura 6. Diagrama de paquetes](diagramas/png/06-paquetes.png)

*Figura 6. Diagrama de paquetes de `com.tienda.inventario`. Elaboración propia.*

| Paquete | Contenido | Regla de diseño |
|---|---|---|
| `controller` | Un controlador por módulo y `UsuarioActualAdvice` | Sin lógica de negocio ni acceso a repositorios; llama un servicio |
| `service` | Casos de uso y reglas de negocio | Único lugar con `@Transactional` |
| `repository` | Interfaces Spring Data JPA | Consultas por nombre de método o JPQL; SQL nativo solo en reportes |
| `model` | Entidades JPA y enumeraciones | Relaciones de carga diferida; `@Version` en `Lote` |
| `dto.form` / `dto.vista` | Formularios con validación / datos de solo lectura | Las vistas no editan entidades directamente |
| `exception` | Excepciones de negocio y `GlobalExceptionHandler` | Nunca muestra trazas al usuario |
| `security` | Autenticación, usuario en sesión, primer administrador y cambio obligatorio de clave | Autorización en el servidor, no solo ocultando botones |
| `config` | Seguridad, formato de vistas y reloj (`Clock`) de America/Bogota | — |
| `scheduler` | `LoteVencimientoJob` | Delega en `LoteService` |
| `resources/db` | Migraciones Flyway V1 a V3 y datos de demostración (solo perfil `dev`) | Una migración aplicada no se edita |

## 4.3 Despliegue

![Figura 7. Diagrama de despliegue](diagramas/png/07-despliegue.png)

*Figura 7. Diagrama de despliegue en producción. Elaboración propia.*

- **Producción:** un servidor Linux con Docker Compose (`compose.produccion.yaml`) y tres contenedores: `caddy` (único con puertos publicados, 80 y 443), `app` (la imagen del proyecto con JRE 17 y perfil `prod`) y `db` (PostgreSQL 16, solo en la red interna). Los datos y los certificados quedan en volúmenes. Un `cron` hace el respaldo diario con `pg_dump` y guarda 30 días (RNF-10).
- **Desarrollo:** cada integrante ejecuta la aplicación con el perfil `dev` y PostgreSQL en Docker (puerto 5433) o el PostgreSQL de Windows (`docs/PUESTA_EN_MARCHA.md` §1).
- **Integración:** GitHub guarda el código y GitHub Actions compila y prueba cada pull request ([documento 6](06-construccion-e-integracion.md)).
- **Pendiente:** el proveedor de alojamiento todavía no se ha elegido (`docs/ARQUITECTURA.md` §10). El diagrama muestra la opción de servidor propio, que es la que ya se probó de punta a punta.

## 4.4 Navegación e interfaces

![Figura 13. Mapa de navegación](diagramas/png/13-mapa-de-navegacion.png)

*Figura 13. Mapa de navegación del sistema. Las opciones marcadas con ★ son solo para el administrador. Elaboración propia.*

Decisiones de interfaz:

- **Una pantalla por operación** (RNF-01): entrada, venta y baja se registran cada una en un solo formulario, con búsqueda del producto por nombre o código.
- **Menú por secciones:** Operación, Consultas, Reportes, Administración y Cuenta. El operador no ve la sección Administración ni los reportes de bajas e indicadores, y si escribe la dirección a mano el servidor le niega el acceso.
- **Teléfono:** la interfaz se adapta desde 360 px y aparece una barra inferior con Inicio, Venta, Entrada y Alertas, las cuatro acciones más frecuentes.
- **Contador de alertas** en el menú y resumen en el panel de inicio (RF-23, RF-30).
- **Atajos entre pantallas:** desde una alerta de lote vencido se abre la baja ya diligenciada; desde el historial, *Corregir* abre el ajuste con el lote del movimiento.
- **Mensajes:** los errores aparecen junto al campo que los causa; las confirmaciones, en la parte superior después de guardar.
- **Formato colombiano:** fechas `dd/mm/aaaa`, pesos sin decimales y punto como separador de miles (RNF-12).

Las pantallas siguen el prototipo de interfaz del equipo. Su revisión con el propietario es el criterio de aceptación del paquete 3.2.3 y está pendiente.

## 4.5 Interacción entre componentes

Los dos flujos con más reglas son la venta (FEFO, bloqueo de lotes y agotamiento) y la entrada (validación y creación del lote).

![Figura 11. Secuencia de registrar venta](diagramas/png/11-secuencia-registrar-venta.png)

*Figura 11. Diagrama de secuencia de registrar venta con asignación FEFO. Elaboración propia.*

1. **Vista previa (GET):** `InventarioService.planificarSalidaFefo` recorre los lotes vendibles en orden FEFO (fecha de vencimiento ascendente, los lotes sin fecha al final y, a igual fecha, por fecha de ingreso) y arma el plan. No modifica nada.
2. **Confirmación (POST con token CSRF):** `MovimientoService.registrarVenta` abre una transacción, bloquea los mismos lotes con `SELECT … FOR UPDATE` y vuelve a planificar. Así, dos ventas simultáneas del mismo producto no pueden vender la misma unidad.
3. Si la existencia no alcanza, no se registra nada. Si alcanza, se inserta un movimiento `SALIDA_VENTA` por lote con una referencia común; el disparador `tg_movimiento_aplicar` descuenta cada lote y `tg_lote_evento_agotamiento` abre el evento si el producto queda en 0.

![Figura 12. Secuencia de registrar entrada](diagramas/png/12-secuencia-registrar-entrada.png)

*Figura 12. Diagrama de secuencia de registrar entrada. Elaboración propia.*

La entrada valida primero el formulario completo y devuelve todos los errores a la vez. Si los datos son válidos, crea el lote con existencia 0 y su movimiento `ENTRADA`; la cantidad la suma el disparador. Así, la existencia de un lote siempre es igual a la suma de sus movimientos (RNF-07).

## 4.6 Seguridad

| Aspecto | Diseño | Requisito |
|---|---|---|
| Autenticación | Formulario propio; contraseñas con BCrypt; el primer administrador se crea al arrancar con variables de entorno y debe cambiar su clave | RF-01, RNF-05 |
| Autorización | Rutas por perfil en `SecurityConfig` y `@PreAuthorize` en las acciones del catálogo; los ajustes además se validan en la base de datos | RF-02 |
| Sesión | Expira a los 30 minutos sin uso; en producción la cookie es `Secure` | RNF-05 |
| Formularios | Token CSRF en todos los POST | RNF-05 |
| Usuario desactivado | Se informa solo si la contraseña es correcta, para no revelar qué usuarios existen | RF-03 |
| Credenciales | Solo en variables de entorno (`.env` fuera del repositorio) | RNF-05 |
| Datos personales | Solo de usuarios y contacto de proveedores; aviso de privacidad (Ley 1581 de 2012) | RF-05, RNF-06 |

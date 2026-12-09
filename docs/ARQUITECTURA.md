# Arquitectura del sistema

**Estado:** propuesta inicial del equipo **aprobada con ajustes** (revisión del 8 de noviembre de 2026).
**Relación con la EDT:** paquetes 3.2.1 (arquitectura y prueba de concepto), 3.2.2 (modelo de datos) y 4.1.1 (repositorio y entorno).

---

## 1. Resultado de la revisión

La propuesta es adecuada para Spring Boot y para el alcance del proyecto: arquitectura por capas, un solo desplegable, vistas generadas en el servidor y módulos que corresponden a la EDT. Se aprueba con los ajustes de esta tabla.

| # | Hallazgo en la propuesta | Tipo | Decisión |
|---|---|---|---|
| 1 | La propuesta dice que Thymeleaf, Bootstrap, JPA/Hibernate y Spring Security se definieron en el anteproyecto, pero la v0.7 (6.1.1) describía un *backend* que "expone servicios REST" y un *frontend* "HTML5, CSS y JavaScript". | Contradicción | Se adopta Thymeleaf + Bootstrap (renderizado en servidor). Es más simple para 3 personas y 4 sprints, liviano para datos móviles y no hay clientes externos que necesiten una API. **Se corrigió el 6.1.1 en la v0.8** del anteproyecto (con control de cambios). |
| 2 | El criterio FEFO no aparecía en el anteproyecto. | Contradicción | Se adopta: es el mecanismo directo para reducir PV. Queda como regla RN-01, dentro del paquete 4.2.3. **Se añadió en 5.4.1 y en la Tabla 5.1 de la v0.8.** |
| 3 | Faltan `Categoria` y `Proveedor`, que están en el alcance (Tabla 5.1, paquete 4.2.2). | Faltante | Se agregan entidad, repositorio, servicio, controlador y vistas. |
| 4 | Hay `Usuario`, pero no gestión de usuarios ni perfiles. | Faltante | Se agregan `Rol` (enum), `UsuarioService`, `UsuarioController` y `UsuarioDetailsService` (paquete `security`). |
| 5 | El umbral de alertas es "configurable" según el anteproyecto, pero no hay dónde guardarlo. | Faltante | Entidad `ParametroSistema` + `ConfiguracionService`/`ConfiguracionController`. |
| 6 | El anteproyecto (6.1.1) dice que las alertas se apoyan en tareas programadas; la propuesta no las contempla. | Faltante | `LoteVencimientoJob` (`@Scheduled`, diario) marca lotes vencidos. Las alertas se calculan por consulta, siempre actualizadas, sin tabla de alertas. |
| 7 | No hay cómo obtener del sistema los datos del piloto (PV, AG), que son el objetivo específico 5. | Faltante | `Movimiento` tipificado (RN-08), marca `altaRotacion` en `Producto`, entidad `EventoAgotamiento` y reporte de indicadores. |
| 8 | Sin gestión del esquema de base de datos. | Faltante | Flyway (`db/migration`), `ddl-auto=validate`. Las migraciones son además el entregable "script SQL" del paquete 3.2.2. |
| 9 | Solo `application.properties`; sin Docker, CI ni despliegue, que el paquete 4.1.1 exige ("primer despliegue automático"). | Faltante | Perfiles `dev`/`prod`, `compose.yaml`, `Dockerfile`, GitHub Actions y `.env.example`. |
| 10 | `InventarioService` y `MovimientoService` se solapan. | Ambigüedad | `MovimientoService` = casos de uso transaccionales; `InventarioService` = cálculo de existencias, asignación FEFO y estados de lote (ver 4). |
| 11 | No se prevé la carga inicial del inventario (paquete 5.2.1). | Faltante | `CargaInicialService` con importación CSV (RF-31). |
| 12 | El texto habla de "módulos separados según funcionalidades", pero el árbol está organizado por capas. | Inconsistencia menor | Se mantiene la organización **por capas** (la propuesta); los módulos se reconocen por el prefijo de las clases (`Producto*`, `Lote*`…). |
| 13 | `dto`, `exception` y `test` vacíos, sin convención. | Precisión | Se definen en las secciones 4, 7 y en `README.md`. |

---

## 2. Stack tecnológico

| Capa | Tecnología | Nota |
|---|---|---|
| Lenguaje | Java 17 (LTS); tambien funciona con 21 | — |
| Framework | Spring Boot, última versión GA estable en start.spring.io (línea 4.x a noviembre de 2026) | No fijar la versión de memoria: generar el proyecto con Initializr. |
| Web / vistas | Spring MVC + Thymeleaf + Bootstrap 5.3 | Bootstrap servido localmente en `static/vendor` (RNF-11). |
| Seguridad | Spring Security (formulario de login, BCrypt, perfiles) + extras de Thymeleaf para Spring Security | — |
| Persistencia | Spring Data JPA / Hibernate | `ddl-auto=validate`. |
| Base de datos | PostgreSQL (16 o superior) | Docker en desarrollo. |
| Migraciones | Flyway | — |
| Validación | Bean Validation (`spring-boot-starter-validation`) | Mensajes en español. |
| Utilidades | Lombok (solo `@Getter`, `@Setter`, `@NoArgsConstructor`, `@RequiredArgsConstructor`) | Prohibido `@Data` en entidades. |
| Pruebas | JUnit 5, Mockito, pruebas de capa web de Spring, Testcontainers (PostgreSQL), JaCoCo | — |
| Construcción | Maven Wrapper (`./mvnw`) | — |
| Entrega | Docker + GitHub Actions + alojamiento con HTTPS | Proveedor pendiente (sección 9). |

---

## 3. Estructura del proyecto (aprobada)

Marcado con `(+)` lo que se agrega a la propuesta.

```text
control-inventario-abarrotes-pamplona/
├── .github/
│   ├── workflows/ci.yml                      (+) build + pruebas en cada PR
│   ├── pull_request_template.md              (+)
│   └── ISSUE_TEMPLATE/historia_usuario.md    (+)
├── docs/                                     (+) REQUISITOS.md, ARQUITECTURA.md, PLAN_DE_FASES.md
├── src/
│   ├── main/
│   │   ├── java/com/tienda/inventario/
│   │   │   ├── InventarioApplication.java
│   │   │   ├── config/
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   ├── WebConfig.java
│   │   │   │   ├── TiempoConfig.java          (+) bean Clock en America/Bogota, @EnableScheduling
│   │   │   │   └── FormatoVista.java          (+) bean «fmt»: fechas, cantidades y pesos (RNF-12)
│   │   │   ├── security/                      (+)
│   │   │   │   ├── UsuarioDetailsService.java, UsuarioAutenticado.java
│   │   │   │   ├── AdministradorInicial.java   primer ADMIN desde variables de entorno
│   │   │   │   ├── CambioClaveObligatorioInterceptor.java
│   │   │   │   └── IngresoExitosoHandler.java
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java
│   │   │   │   ├── DashboardController.java
│   │   │   │   ├── UsuarioController.java      (+)
│   │   │   │   ├── CategoriaController.java    (+)
│   │   │   │   ├── ProveedorController.java    (+)
│   │   │   │   ├── ProductoController.java
│   │   │   │   ├── LoteController.java
│   │   │   │   ├── MovimientoController.java
│   │   │   │   ├── ExistenciaController.java   (+) consulta de existencias
│   │   │   │   ├── AlertaController.java
│   │   │   │   ├── ReporteController.java
│   │   │   │   ├── ConfiguracionController.java (+)
│   │   │   │   └── CargaInicialController.java (+)
│   │   │   ├── model/
│   │   │   │   ├── Usuario.java, Rol.java (+)
│   │   │   │   ├── Categoria.java (+), Proveedor.java (+)
│   │   │   │   ├── Producto.java, UnidadMedida.java (+)
│   │   │   │   ├── Lote.java, EstadoLote.java (+)
│   │   │   │   ├── Movimiento.java, TipoMovimiento.java (+)
│   │   │   │   ├── EventoAgotamiento.java (+)
│   │   │   │   └── ParametroSistema.java (+)
│   │   │   ├── repository/                    un repositorio por entidad
│   │   │   ├── service/
│   │   │   │   ├── UsuarioService.java (+), CategoriaService.java (+), ProveedorService.java (+)
│   │   │   │   ├── ProductoService.java, LoteService.java
│   │   │   │   ├── MovimientoService.java, InventarioService.java
│   │   │   │   ├── AlertaService.java, ReporteService.java
│   │   │   │   ├── ConfiguracionService.java (+), CargaInicialService.java (+)
│   │   │   ├── scheduler/                     (+)
│   │   │   │   └── LoteVencimientoJob.java
│   │   │   ├── dto/
│   │   │   │   ├── form/   ProductoForm, EntradaForm, VentaForm, BajaForm, UsuarioForm, …
│   │   │   │   └── vista/  ExistenciaProductoDto, AlertaStockDto, AlertaVencimientoDto, AsignacionFefoDto, …
│   │   │   └── exception/
│   │   │       ├── GlobalExceptionHandler.java
│   │   │       ├── NegocioException.java, CampoInvalidoException.java (error de un campo del formulario)
│   │   │       ├── ValidacionException.java    (varios campos con error a la vez)
│   │   │       ├── RecursoNoEncontradoException.java
│   │   │       └── ExistenciaInsuficienteException.java
│   │   └── resources/
│   │       ├── db/migration/                  (+) V1__esquema_inicial.sql, V2__disparadores.sql, V3__datos_iniciales.sql, …
│   │       ├── db/demo/                       (+) R__datos_de_demostracion.sql (solo perfil dev)
│   │       ├── templates/
│   │       │   ├── fragments/  (layout, menú, alertas flash, paginación)
│   │       │   ├── auth/  dashboard/  usuarios/(+)  categorias/(+)  proveedores/(+)
│   │       │   ├── productos/  lotes/  movimientos/  existencias/(+)  alertas/  reportes/
│   │       │   ├── configuracion/(+)  carga/(+)  error/(+)
│   │       │   └── privacidad.html (+)
│   │       ├── static/  css/  js/  img/  vendor/bootstrap/ (+)
│   │       ├── application.properties
│   │       ├── application-dev.properties     (+)
│   │       ├── application-prod.properties    (+)
│   │       └── ValidationMessages.properties  (+)
│   └── test/java/com/tienda/inventario/
│       ├── service/  controller/  repository/  (+)
├── compose.yaml        (+) PostgreSQL para desarrollo
├── compose.produccion.yaml (+) aplicación + PostgreSQL + Caddy (HTTPS) en un servidor propio
├── Dockerfile          (+) imagen de producción en dos etapas (docs/OPERACION.md)
├── scripts/            (+) iniciar-local.ps1, respaldo.sh y restaurar.sh (RNF-10), exportar-base.sh
├── base-de-datos/      (+) inventario_completo.sql: la base completa en un script (esquema + datos de demostración)
├── .env.example        (+)
├── .gitignore
├── pom.xml, mvnw, mvnw.cmd
└── README.md
```

---

## 4. Responsabilidades por capa

| Capa | Responsabilidad | Reglas |
|---|---|---|
| `controller` | Recibe la petición, valida el formulario (`@Valid`), llama **un** servicio y elige la vista. | Sin lógica de negocio ni acceso a repositorios. Patrón POST-redirect-GET con mensajes flash. |
| `service` | Casos de uso y reglas de negocio (RN-01 a RN-09). | `@Transactional` aquí y solo aquí. Lanza excepciones de `exception`. |
| `repository` | Acceso a datos con Spring Data JPA. | Consultas con nombre de método o `@Query` JPQL; SQL nativo solo para reportes. |
| `model` | Entidades JPA y enums. | Relaciones `LAZY`; `@Version` en `Lote`; sin lógica de presentación. |
| `dto.form` / `dto.vista` | Formularios con Bean Validation / datos de solo lectura para vistas y reportes. | Las vistas nunca reciben entidades en formularios de edición. |
| `exception` | Excepciones de negocio y `@ControllerAdvice` que las traduce a mensajes y páginas de error. | Nunca mostrar trazas al usuario. |
| `scheduler` | Tareas programadas. | Delegan en servicios; usan el `Clock` inyectado. |

**Servicios del núcleo de inventario**

- `MovimientoService`: `registrarEntrada`, `prepararVenta` (vista previa), `registrarVenta`, `prepararBaja`, `registrarBaja`, `prepararAjuste`, `registrarAjuste` (RF-18) e `historial`. Cada registro es una transacción. La venta vuelve a planificar con los lotes bloqueados (`PESSIMISTIC_WRITE`) y crea un movimiento por lote con una `referencia` común; el ajuste también bloquea su lote. Los rechazos de los disparadores (`IN001`, `IN002`, `IN006`) se traducen a mensajes claros.
- `InventarioService`: `existenciaProducto`, `existencias` (paginadas de 20 en 20), `buscarParaVenta`, `planificarSalidaFefo(productoId, cantidad) → PlanSalidaDto` (lotes afectados y faltante). La existencia vendible suma los lotes `VIGENTE` cuya fecha de vencimiento no ha pasado según el `Clock`, así un lote vencido no cuenta aunque la tarea diaria aún no lo haya marcado.
- `LoteService`: consultas de lotes en orden FEFO, `lotesParaAjuste` (los que tienen existencia y los 10 más recientes ya en cero) y `marcarVencidos(hoy)` (usado por el job; llama la función `marcar_lotes_vencidos`).
- Aplicar cada movimiento a su lote (cantidad y estado) y abrir o cerrar los `EventoAgotamiento` lo hacen los disparadores de la base de datos (§5.1), no los servicios.
- `AlertaService`: `alertasStock()`, `alertasVencimiento()`, `lotesQueVencenEn(dias)`, `contarAlertas()` (contador del menú, RF-23), `vistaAlertas(pestaña, filtro)` y `panelInicio()` (RF-30), todas por consulta. El umbral lo da `ConfiguracionService` (`parametro_sistema`).
- `ReporteService`: `existencias(categoría)` con valor estimado (RF-24), `proximosAVencer(días)` (RF-25), `bajas(desde, hasta, motivo)` con resumen por motivo (RF-26), `indicadores(desde, hasta, líneaBasePv, líneaBaseAg)` (RF-29) y un `csv…` por cada reporte (RF-27). Los CSV llevan BOM UTF-8, punto y coma y decimales con coma para que Excel en español los abra bien (`Csv`).
- `CargaInicialService`: `leer(archivo)` valida fila por fila y devuelve la vista previa; `confirmar(vistaPrevia, usuario)` registra cada fila válida con `MovimientoService.registrarEntrada`, todo en una transacción (RF-31).

---

## 5. Modelo de datos

```mermaid
erDiagram
    USUARIO ||--o{ MOVIMIENTO : registra
    CATEGORIA ||--o{ PRODUCTO : agrupa
    PROVEEDOR |o--o{ PRODUCTO : "proveedor habitual"
    PROVEEDOR |o--o{ LOTE : suministra
    PRODUCTO ||--o{ LOTE : tiene
    LOTE ||--o{ MOVIMIENTO : afecta
    PRODUCTO ||--o{ EVENTO_AGOTAMIENTO : registra
```

| Entidad | Campos principales |
|---|---|
| `usuario` | id, nombre_completo, username (único), password_hash, rol (`ADMIN`/`OPERADOR`), activo, debe_cambiar_clave (contraseña temporal, según el prototipo), creado_en |
| `categoria` | id, nombre (único), activa |
| `proveedor` | id, nombre, documento, telefono, contacto, activo |
| `producto` | id, codigo (único), nombre, categoria_id, proveedor_id, unidad_medida (`UND`,`KG`,`LB`,`L`), stock_minimo NUMERIC(12,2), perecedero, alta_rotacion, precio_venta NUMERIC(12,0) null, activo |
| `lote` | id, producto_id, proveedor_id null, codigo_lote null, fecha_vencimiento DATE null, fecha_ingreso TIMESTAMPTZ, cantidad_inicial NUMERIC(12,2), cantidad_actual NUMERIC(12,2) ≥ 0, costo_unitario NUMERIC(12,0) null, estado, version |
| `movimiento` | id, lote_id, tipo, cantidad NUMERIC(12,2) > 0, referencia UUID, movimiento_origen_id null, observacion, usuario_id, fecha_hora TIMESTAMPTZ |
| `evento_agotamiento` | id, producto_id, inicio TIMESTAMPTZ, fin TIMESTAMPTZ null |
| `parametro_sistema` | clave (PK), valor, descripcion — p. ej. `dias_alerta_vencimiento = 7` |

Índices mínimos: `lote(producto_id, estado, fecha_vencimiento)`, `movimiento(fecha_hora)`, `movimiento(lote_id)`, `producto(nombre)`. Restricciones `CHECK` para cantidades no negativas.

**Decisión de existencias:** la existencia se guarda en `lote.cantidad_actual` y se actualiza en la misma transacción que crea el movimiento; `movimiento` es el libro mayor. Una prueba automatizada verifica que `cantidad_actual = Σ movimientos del lote` (RNF-07).

### 5.1 Disparadores (`V2__disparadores.sql`)

Los eventos del inventario se resuelven en PostgreSQL, dentro de la transacción del movimiento (decisión del equipo, 29/11/2026):

| Disparador / función | Qué hace | Regla |
|---|---|---|
| `tg_movimiento_aplicar` (antes de insertar un movimiento) | Bloquea el lote, valida y suma o resta la cantidad; cambia el estado a `AGOTADO` o `DADO_DE_BAJA` al llegar a 0. Rechaza ventas de lotes no vigentes, bajas distintas a vencimiento en lotes vencidos, ajustes de no administradores y existencias negativas. | RN-02, RN-03, RN-09, RF-18 |
| `tg_lote_proteger_existencia` | Un lote nace con existencia 0 y su `cantidad_actual` solo cambia con un movimiento. | RNF-07 |
| `tg_movimiento_inmutable` / `tg_movimiento_sin_truncate` | Impiden `UPDATE`, `DELETE` y `TRUNCATE` de movimientos. | RN-06 |
| `tg_lote_evento_agotamiento` (después de cambiar un lote) | Si la suma de lotes `VIGENTE` del producto llega a 0, abre un evento; si vuelve a haber existencia, lo cierra. | RF-28 |
| `marcar_lotes_vencidos(hoy)` | Pasa a `VENCIDO` los lotes vigentes con fecha anterior a hoy; devuelve cuántos marcó. | RF-22 |

Los errores usan SQLSTATE propios (`IN001` existencia insuficiente … `IN006` ajuste sin permiso) para que `GlobalExceptionHandler` muestre un mensaje claro. En `Lote`, `cantidad_actual` es de solo lectura para JPA y los disparadores incrementan `version`.

---

## 6. Flujos clave

**Registrar venta (RF-13, RN-01, RN-02)**
1. El operador elige producto y cantidad → `MovimientoController` llama `previsualizarVenta`.
2. `InventarioService.planificarSalidaFefo` recorre los lotes `VIGENTE` ordenados por `fecha_vencimiento ASC NULLS LAST, fecha_ingreso ASC` y arma la asignación. Si la suma no alcanza → `ExistenciaInsuficienteException`.
3. La vista muestra los lotes que se afectarán; el operador confirma.
4. `registrarVenta` (transacción) vuelve a planificar y crea un `Movimiento` `SALIDA_VENTA` por lote con la misma `referencia`. Los disparadores descuentan cada lote, actualizan su estado (RN-09) y, si la existencia del producto llega a 0, abren un `EventoAgotamiento`.

**Registrar entrada (RF-12):** crea el `Lote` (con existencia 0) y su `Movimiento` `ENTRADA` por la cantidad inicial. El disparador suma la cantidad y, si había un `EventoAgotamiento` abierto del producto, lo cierra.

**Tarea diaria (RF-22):** a las 00:05 (America/Bogota), `LoteVencimientoJob` llama `LoteService.marcarVencidos(LocalDate.now(clock))`, que ejecuta `marcar_lotes_vencidos`. También corre al arrancar la aplicación, por si estaba apagada a esa hora.

**Registrar baja (RF-14):** el operador elige producto, lote, motivo y cantidad. Un lote vencido (por estado o por fecha) solo admite `BAJA_VENCIMIENTO`; el motivo "Otro" exige observación. Desde una alerta de lote vencido el formulario llega prellenado.

**Ajuste de inventario (RF-18, solo administrador):** el administrador elige producto y lote (los que tienen existencia y los más recientes en cero), escribe la cantidad contada y el motivo. El formulario envía también la existencia que mostraba el lote; si cambió antes de guardar (por ejemplo, una venta), se pide revisar el conteo. `registrarAjuste` bloquea el lote y crea un `AJUSTE_POSITIVO` o `AJUSTE_NEGATIVO` por la diferencia, con el motivo en la observación. En un lote vencido las unidades faltantes no se ajustan: salen por baja por vencimiento (RN-03), para no restarle datos a PV. Desde el historial, **Corregir** abre el ajuste con el lote del movimiento y lo guarda en `movimiento_origen_id` (RN-06). El disparador rechaza ajustes de usuarios que no son administradores (`IN006`).

**Alertas (RF-19, RF-20):** consultas sobre productos activos y lotes con existencia; el umbral se lee de `parametro_sistema`.

**Reportes (RF-24 a RF-27):** `/reportes` muestra tarjetas para elegir el reporte. Existencias y próximos a vencer (7, 15, 30 o 60 días, incluye vencidos) son para todos; bajas e indicadores, solo para el administrador. Cada reporte calcula la lista completa (para el total y el CSV) y la pantalla la muestra de 20 en 20.

**Indicadores del piloto (RF-29, RF-32):** semanas de lunes a domingo en hora de Colombia (por defecto las últimas 4, máximo 26) y el periodo completo; la última semana llega hasta hoy. Las fórmulas son las del instrumento 2.2.1 (`REQUISITOS.md` §7):

- **PV** = unidades de productos perecederos dadas de baja por vencimiento ÷ (existencia vendible al iniciar + entradas) × 100. La existencia vendible suma los movimientos anteriores al inicio, solo de lotes que no habían vencido ese día (`MovimientoRepository.existenciaVendiblePerecederosAl`). El PV del periodo se consolida con los totales.
- **AG** = agotamientos (`evento_agotamiento`) de productos de alta rotación con al menos una solicitud no atendida que empezaron en el periodo ÷ semanas observadas. El operador registra cada solicitud en *Alertas → Un cliente lo pidió* (`AgotamientoService`), que suma 1 a `solicitudes_no_atendidas` del evento abierto (V4). Si el producto no tiene existencia vendible ni un evento abierto (producto que nunca tuvo lotes, o lotes vencidos que la tarea diaria aún no marca), la primera solicitud abre el evento. La entidad sigue siendo de solo lectura para Hibernate: el contador se actualiza con SQL nativo.
- Si el administrador escribe la línea base, el reporte muestra Δ % = (base − piloto) ÷ base × 100 frente a las metas (−30 % PV, −40 % AG).

**Carga inicial (RF-31):** el administrador descarga la plantilla (`codigo;cantidad;fecha_vencimiento;lote;costo`), sube el CSV y ve la vista previa con el resultado de cada fila; la vista previa queda en la sesión. Se aceptan punto y coma o coma, UTF-8 o Windows-1252, y fechas `aaaa-mm-dd` o `dd/mm/aaaa`. Al confirmar se vuelven a validar las filas y cada fila válida crea su lote con una entrada (observación «Carga inicial: fila N de archivo»). Si alguna entrada falla, no se carga ninguna.

---

## 7. Seguridad

| Ruta | Acceso |
|---|---|
| `/login`, `/privacidad`, `/css/**`, `/js/**`, `/img/**`, `/vendor/**` | Público |
| `/usuarios/**`, `/categorias/**`, `/proveedores/**`, `/configuracion/**`, `/carga-inicial/**`, `/movimientos/ajustes/**`, `/reportes/indicadores/**`, `/reportes/bajas/**` | `ADMIN` |
| Crear/editar/desactivar en `/productos/**` | `ADMIN` (con `@PreAuthorize` en el método del controlador) |
| `/cuenta/clave` y todo lo demás | Autenticado (`ADMIN` u `OPERADOR`) |

Las pantallas de categorías y proveedores van en la sección «Administración» del prototipo, solo para `ADMIN`. El operador consulta categorías y proveedores dentro de las pantallas de productos (Sprint 2).

**Inicio de sesión (Sprint 1):** los usuarios salen de la tabla `usuario`. Si un usuario tiene `debe_cambiar_clave`, solo puede ir a `/cuenta/clave` hasta cambiarla (`CambioClaveObligatorioInterceptor`). Un usuario desactivado ve «Tu usuario está desactivado» únicamente si su contraseña es correcta, para no revelar qué usuarios existen. «Restablecer contraseña» genera una temporal que se muestra una sola vez al administrador.

Además: CSRF activo (Thymeleaf lo incluye en `th:action`), sesión de 30 min, BCrypt, cabeceras de seguridad por defecto de Spring Security. El primer administrador lo crea la aplicación en el arranque con las variables de entorno `ADMIN_USER_INICIAL` y `ADMIN_PASSWORD_INICIAL`, y su contraseña se cambia en el primer ingreso (`debe_cambiar_clave`). Nunca se guarda una contraseña en claro en el repositorio.

---

## 8. Configuración, entornos y despliegue

- **Perfiles:** `dev` (PostgreSQL de `compose.yaml`, logs SQL) y `prod` (HTTPS detrás del proxy del proveedor, sin logs SQL).
- **Variables de entorno:** `DB_NAME`, `DB_PORT`, `DB_USER`, `DB_PASSWORD` (o `DB_URL` completa en producción), `ADMIN_USER_INICIAL`, `ADMIN_PASSWORD_INICIAL`, `SPRING_PROFILES_ACTIVE` (por defecto `dev`). Plantilla en `.env.example`; `.env` en `.gitignore`. Docker Compose lee el mismo `.env`.
- **Base de datos local:** con Docker (`docker compose up -d`, estándar del proyecto, puerto 5433) o con un PostgreSQL instalado en el equipo (puerto 5432). Nunca comparten puerto; `DB_PORT` en `.env` elige a cuál se conecta la aplicación. En los dos casos las tablas las crea Flyway al arrancar.
- **Datos de demostración (solo `dev`):** `application-dev.properties` agrega `classpath:db/demo` a Flyway. `R__datos_de_demostracion.sql` crea usuarios, catálogo y un mes de movimientos con los mismos disparadores de V2. Se carga una sola vez por base: lo marca el parámetro `datos_demostracion`. Producción no lo carga, y las pruebas tampoco: `PostgresDePruebaConfig` deja solo `db/migration`. `DatosDemostracionTest` verifica que carga completo y que cuadra. `base-de-datos/inventario_completo.sql` es la exportación de una base recién creada con el perfil `dev` (`scripts/exportar-base.sh`).
- **Arranque local:** `scripts/iniciar-local.ps1` crea `.env` si falta, abre Docker Desktop y levanta `compose.yaml` (o, con `DB_PORT=5432`, crea la base en el PostgreSQL de Windows), y arranca la aplicación.
- **Zona horaria:** `spring.jpa.properties.hibernate.jdbc.time_zone=UTC` en base de datos y presentación en `America/Bogota` mediante el `Clock` y formateadores.
- **CI (GitHub Actions):** `.github/workflows/ci.yml` ejecuta `./mvnw -B verify` con Java 17 en cada pull request hacia `main` y en cada push a `main`; las pruebas de integración usan Testcontainers con el Docker del ejecutor. Si fallan, guarda los reportes de `target/surefire-reports`. JaCoCo deja el reporte de cobertura en `target/site/jacoco` y `verify` falla si el paquete `service` baja del 70 % de líneas (RNF-08). Para que la integración se bloquee, hay que marcar el chequeo como obligatorio en la protección de `main`.
- **Imagen Docker (RNF-09):** el `Dockerfile` compila con el Maven Wrapper y deja una imagen con el JRE 17, la aplicación en capas, un usuario sin privilegios y el perfil `prod`. Uso y variables en `docs/OPERACION.md`.
- **Producción en servidor propio:** `compose.produccion.yaml` reúne la aplicación, PostgreSQL 16 sin puertos publicados y Caddy, que da HTTPS automático con Let's Encrypt para `DOMINIO`. El perfil `prod` marca la cookie de sesión como `Secure` (RNF-05). Pasos en `docs/PUESTA_EN_MARCHA.md`.
- **CD:** al integrar en `main`, el proveedor construye la imagen Docker y despliega (cumple "primer despliegue automático" del paquete 4.1.1). En un servidor propio, el despliegue es `git pull` más `docker compose -f compose.produccion.yaml up -d --build`. Pendiente de elegir el alojamiento (§10).
- **Respaldo (RNF-10):** `scripts/respaldo.sh` (diario, `pg_dump`, 30 días de retención) y `scripts/restaurar.sh` (restaura en una base aparte y verifica que cada lote cuadre con sus movimientos). Procedimiento en `docs/OPERACION.md`.

---

## 9. Correspondencia módulos ↔ EDT ↔ requisitos ↔ sprint

| Módulo funcional (propuesta) | EDT | Requisitos | Sprint |
|---|---|---|---|
| 1. Autenticación y usuarios | 4.2.1 | RF-01 a RF-05, RF-30 (mínimo) | S1 |
| 2. Gestión de productos (+ categorías y proveedores) | 4.2.2 | RF-06 a RF-09 | S1–S2 |
| 3. Lotes y fechas de vencimiento | 4.2.2 | RF-10, RF-11 | S2 |
| 4. Entradas y salidas | 4.2.3 | RF-12 a RF-14, RF-18 | S2–S4 |
| 5. Existencias y FEFO | 4.2.3 | RF-15, RF-16, RF-17, RF-28 | S2–S3 |
| 6. Alertas | 4.2.4 | RF-19 a RF-23, RF-32 | S3–S4 |
| 7. Reportes y consultas | 4.2.5 | RF-24 a RF-27, RF-29, RF-30 | S4 |
| Carga inicial | 5.2.1 | RF-31 | S4 |

---

## 10. Decisiones pendientes

| Decisión | Responsable | Fecha límite |
|---|---|---|
| Proveedor de alojamiento con HTTPS, Docker y PostgreSQL gestionado, dentro del presupuesto de $300.000/año | Jeison (calidad y despliegue) | Antes de la prueba de concepto (paquete 3.2.1) |
| Puntos pendientes de `REQUISITOS.md` §9 | Cristian (Product Owner) | Hito H3 |
| ~~Denominador de PV en el reporte de indicadores~~ **Resuelto el 04/12/2026:** se usa la fórmula del instrumento 2.2.1 (solo perecederos, existencia vendible al iniciar + entradas) en unidades de venta, igual que los formatos manuales. Sumar und, kg y L en una cifra es una limitación conocida del instrumento; se declara en el análisis comparativo | Cristian (Product Owner) | — |

# 7. Plan, casos e informe de pruebas

**Objetivo específico 4** (parte técnica: pruebas funcionales, de integración y de aceptación) · **Responsable:** Jeison Clavijo
**EDT 5.1.1** Plan y casos de prueba · **EDT 5.1.2** Informe de pruebas de sistema
**Criterios de aceptación (EDT):** casos de prueba relacionados con los requisitos y con resultados esperados verificables (5.1.1); pruebas de sistema ejecutadas y sin errores críticos abiertos (5.1.2).

El análisis estadístico de PV, AG y TC (segunda parte del objetivo 4) es de la parte investigativa y no está en este documento.

---

## 7.1 Plan de pruebas

### Alcance

Se prueban los 31 requisitos funcionales, las reglas de negocio RN-01 a RN-09 y los requisitos no funcionales que se pueden verificar con el sistema (RNF-01 a RNF-05, RNF-07, RNF-08). Quedan fuera los indicadores del piloto.

### Niveles

| Nivel | Tipo de prueba (anteproyecto) | Herramientas | Qué verifica | Pruebas |
|---|---|---|---|---|
| Unitario | Funcional | JUnit 5, Mockito, AssertJ, `Clock` fijo | Reglas de los servicios: FEFO, validaciones, alertas, reportes, carga inicial | 85 |
| Web | Funcional (seguridad e interfaz) | MockMvc, Spring Security Test (`@WithMockUser`) | Permisos por perfil en cada ruta, errores de los formularios, vistas y CSV | 80 |
| Integración | Integración | Spring Boot Test, Testcontainers con PostgreSQL 16 | Flujos completos contra una base real: disparadores, FEFO con bloqueo, tarea diaria, reportes, migraciones | 51 |
| Aceptación | Aceptación | Lista de chequeo y cronómetro, con los tres usuarios | Criterios de la Tabla 5.2 y RNF-01 a RNF-03 en el sistema desplegado | 12 casos (§7.3) |

### Entorno

- **Automatizadas:** se ejecutan con `./mvnw clean verify` en el equipo de cada desarrollador y en GitHub Actions en cada pull request. Cada ejecución usa una base PostgreSQL 16 nueva, con solo el esquema de Flyway; cada prueba crea sus propios datos.
- **Aceptación:** en el sistema desplegado con HTTPS, desde el computador y el teléfono de la tienda, con un juego de datos controlado (§7.3, CPA-07).

### Criterios de salida

1. El 100 % de las pruebas automatizadas pasa.
2. La cobertura de líneas del paquete `service` es de 70 % o más (RNF-08).
3. Los 12 casos de aceptación tienen resultado *Aprobado*, o sus defectos están corregidos y verificados.
4. No hay defectos críticos abiertos (§7.5).

## 7.2 Casos de prueba automatizados

Cada método de prueba es un caso de prueba con nombre descriptivo en español, del tipo `venta_descuentaPorFefoEntreVariosLotesHastaAgotarElProducto`. El nombre describe la situación y el resultado esperado.

| Clase de prueba | Nivel | Pruebas | Qué verifica | Requisitos |
|---|---|---|---|---|
| `UsuarioServiceTest` | Unitario | 13 | Crear, editar, desactivar usuarios, restablecer y cambiar contraseñas | RF-03, RF-04 |
| `CategoriaServiceTest` | Unitario | 5 | Nombre único sin distinguir mayúsculas, activar y desactivar | RF-06 |
| `ProveedorServiceTest` | Unitario | 2 | Registro y desactivación de proveedores | RF-07 |
| `ProductoServiceTest` | Unitario | 5 | Código único, búsqueda, desactivación en lugar de borrado | RF-08, RF-09, RN-07 |
| `LoteServiceTest` | Unitario | 5 | Orden FEFO, clasificación por umbral, lotes vencidos por fecha, llamada a la marca de vencidos | RF-11, RF-20, RF-22 |
| `InventarioServiceTest` | Unitario | 6 | Plan FEFO con varios lotes, lotes sin fecha al final, existencia insuficiente, búsqueda segura | RF-13, RF-15, RN-01 |
| `MovimientoServiceTest` | Unitario | 17 | Entradas, ventas, bajas y ajustes; validaciones; traducción de los errores de la base | RF-10, RF-12 a RF-14, RF-18 |
| `AlertaServiceTest` | Unitario | 3 | Borde del stock mínimo, alta rotación primero, umbral de vencimiento, panel de inicio | RF-19, RF-20, RF-30 |
| `ConfiguracionServiceTest` | Unitario | 8 | Umbral de días y sus límites | RF-21 |
| `ReporteServiceTest` | Unitario | 10 | Existencias valorizadas, próximos a vencer, bajas, PV y AG con las fórmulas del instrumento (periodo consolidado, semanas observadas, Δ %, línea base 0) y CSV | RF-24 a RF-27, RF-29 |
| `AgotamientoServiceTest` | Unitario | 5 | Solicitudes no atendidas: se suman al agotamiento abierto o lo abren, solo en productos agotados, producto inexistente, conteo por producto | RF-28, RF-32 |
| `CargaInicialServiceTest` | Unitario | 6 | Lectura del CSV, validación fila por fila, formatos de fecha y separador | RF-31 |
| `AuthControllerTest` | Web | 5 | Inicio de sesión, aviso de privacidad público, cambio de clave | RF-01, RF-04, RF-05 |
| `AutorizacionAdministracionTest` | Web | 22 | El operador no entra ni envía formularios a usuarios, categorías y proveedores; el administrador sí | RF-02 |
| `AutorizacionInventarioTest` | Web | 14 | El operador consulta y registra entradas pero no modifica el catálogo | RF-02, RF-08, RF-12 |
| `AutorizacionOperacionTest` | Web | 19 | Pantallas de operación, vista previa FEFO, contador de alertas, solicitudes no atendidas, ajustes y configuración por perfil | RF-02, RF-13, RF-14, RF-18, RF-21, RF-23, RF-32 |
| `DashboardControllerTest` | Web | 3 | Panel de inicio por perfil y redirección sin sesión | RF-30 |
| `ReportesYCargaWebTest` | Web | 17 | Reportes por perfil, CSV, carga inicial con vista previa y confirmación | RF-24 a RF-27, RF-29, RF-31 |
| `AccesoIntegracionTest` | Integración | 5 | Primer administrador, clave temporal obligatoria, usuario desactivado | RF-01, RF-03 |
| `ProductosYEntradasIntegracionTest` | Integración | 5 | Entradas que crean lotes FEFO, perecedero sin fecha, lotes vencidos fuera de la existencia | RF-08 a RF-12, RF-15 |
| `VentasBajasAlertasIntegracionTest` | Integración | 7 | Venta FEFO hasta agotar, lotes vencidos no vendibles, baja de vencidos, alertas, tarea diaria, historial | RF-13, RF-14, RF-17, RF-19, RF-20, RF-22 |
| `AjustesIntegracionTest` | Integración | 4 | Ajuste negativo y positivo, conteo desactualizado, solo el administrador | RF-18, RN-06 |
| `ReportesYCargaIntegracionTest` | Integración | 6 | Reportes con datos reales, AG solo con solicitudes no atendidas, existencia vendible sin lotes ya vencidos y carga inicial completa | RF-24 a RF-26, RF-29, RF-31, RF-32 |
| `DisparadoresInventarioTest` | Integración | 19 | Cada regla de los disparadores y la invariante existencia = suma de movimientos | RN-02, RN-03, RN-06, RN-09, RF-28, RNF-07 |
| `DatosDemostracionTest` | Integración | 4 | Los datos de demostración cargan completos, cuadran y no se duplican | Entorno local |
| `InventarioApplicationTests` | Integración | 1 | La aplicación arranca y Flyway valida el esquema | RNF-08 |

## 7.3 Casos de prueba de aceptación

Se ejecutan con el propietario y los dos empleados en el sistema desplegado. Los tiempos se toman con cronómetro desde que el usuario abre la pantalla hasta que ve la confirmación.

| ID | Caso | Pasos | Resultado esperado | Criterio |
|---|---|---|---|---|
| CPA-01 | Acceso por perfil | Ingresar como operador y como administrador; el operador escribe a mano `/usuarios` | Cada perfil ve solo su menú; el servidor le niega el acceso al operador (error 403) | Tabla 5.2 Autenticación; RF-01 a RF-04 |
| CPA-02 | Productos y lotes | Crear categoría, proveedor y producto perecedero; registrar dos lotes con fechas distintas; abrir el detalle | El detalle muestra los lotes en orden FEFO con días restantes | Tabla 5.2 Productos y lotes; RF-06 a RF-11 |
| CPA-03 | Entrada en menos de 1 minuto | Cada empleado registra una entrada completa sin ayuda | La existencia aumenta en la cantidad registrada; tiempo < 60 s | Tabla 5.2 Movimientos; RNF-01 |
| CPA-04 | Venta en menos de 1 minuto | Vender una cantidad que abarque dos lotes | La vista previa muestra los dos lotes; se descuenta primero el que vence antes; tiempo < 60 s | Tabla 5.2 Movimientos; RF-13; RNF-01 |
| CPA-05 | Baja de un lote vencido | Desde la alerta de vencidos, abrir la baja y guardarla | El formulario llega diligenciado con motivo vencimiento; el lote queda dado de baja | RF-14, RF-22 |
| CPA-06 | Consulta de existencia en menos de 30 s | El propietario busca un producto elegido al azar y dice su existencia | La existencia coincide con la del sistema; tiempo < 30 s | Tabla 5.2 Consulta; RNF-02 |
| CPA-07 | Alertas con datos controlados | Cargar los datos de la tabla siguiente y abrir *Alertas* | Aparece el 100 % de las alertas esperadas y ninguna de más | Tabla 5.2 Alertas; RF-19 a RF-23 |
| CPA-08 | Reportes y CSV | Abrir los cuatro reportes y exportar cada uno | Los totales coinciden con los datos; el CSV abre en Excel con tildes y decimales correctos | RF-24 a RF-27, RF-29 |
| CPA-09 | Carga inicial | Subir un CSV con tres filas válidas y una con fecha inválida | La vista previa marca la fila con error; al confirmar se cargan solo las válidas | RF-31 |
| CPA-10 | Ajuste de inventario | El administrador corrige desde el historial una venta registrada de más | Se crea un ajuste positivo que referencia la venta; la venta original no cambia | RF-18, RN-06 |
| CPA-11 | Uso en el teléfono | Registrar una venta y consultar alertas desde el teléfono de la tienda | Las pantallas se leen sin desplazamiento horizontal; la barra inferior funciona | RNF-03 |
| CPA-12 | HTTPS y sesión | Abrir el sistema por `http://`; dejar la sesión inactiva 30 minutos | Redirige a `https://` con certificado válido; tras 30 minutos pide ingresar de nuevo | Tabla 5.2 Integración y despliegue; RNF-04, RNF-05 |

**Datos controlados para CPA-07** (umbral de vencimiento = 7 días, «hoy» = día de la prueba):

| Dato | Configuración | ¿Genera alerta? |
|---|---|---|
| Lote A | Vence en 3 días, con existencia | Sí, por vencer |
| Lote B | Vence en 7 días, con existencia | Sí, por vencer (borde del umbral) |
| Lote C | Vence en 8 días, con existencia | No |
| Lote D | Venció ayer, con existencia | Sí, vencido pendiente de baja |
| Lote E | Venció ayer, sin existencia | No |
| Producto P1 | Stock mínimo 10, existencia 10 | Sí, bajo mínimo (borde) |
| Producto P2 | Stock mínimo 10, existencia 11 | No |
| Producto P3 | Existencia 0, alta rotación | Sí, agotado, en primer lugar |
| Producto P4 | Inactivo, existencia 0 | No |

**Registro de ejecución de aceptación**

| ID | Fecha | Usuario | Tiempo medido | Resultado obtenido | Estado |
|---|---|---|---|---|---|
| CPA-01 | | | — | | Pendiente |
| CPA-02 | | | — | | Pendiente |
| CPA-03 | | | | | Pendiente |
| CPA-04 | | | | | Pendiente |
| CPA-05 | | | — | | Pendiente |
| CPA-06 | | | | | Pendiente |
| CPA-07 | | | — | | Pendiente |
| CPA-08 | | | — | | Pendiente |
| CPA-09 | | | — | | Pendiente |
| CPA-10 | | | — | | Pendiente |
| CPA-11 | | | — | | Pendiente |
| CPA-12 | | | — | | Pendiente |

## 7.4 Informe de pruebas del sistema

**Ejecución:** `./mvnw verify` del 05/12/2026 con las fórmulas de PV y AG alineadas al instrumento (RF-32). La integración continua ejecuta las mismas pruebas en cada pull request.

| Nivel | Ejecutadas | Pasan | Fallan | Con error | Omitidas |
|---|---|---|---|---|---|
| Unitario | 85 | 85 | 0 | 0 | 0 |
| Web | 80 | 80 | 0 | 0 | 0 |
| Integración | 51 | 51 | 0 | 0 | 0 |
| **Total** | **216** | **216** | **0** | **0** | **0** |

**Cobertura (JaCoCo)**

| Paquete | Líneas cubiertas | Ramas cubiertas |
|---|---|---|
| `service` | 785 de 857 (91,6 %) | 407 de 523 (77,8 %) |
| `security` | 52 de 53 (98,1 %) | 11 de 16 (68,8 %) |
| `config` | 73 de 76 (96,1 %) | 31 de 41 (75,6 %) |
| `dto.vista` | 63 de 64 (98,4 %) | 38 de 40 (95,0 %) |
| `model` | 21 de 21 (100 %) | — |
| `exception` | 14 de 15 (93,3 %) | — |
| `scheduler` | 6 de 7 (85,7 %) | 1 de 2 (50,0 %) |
| `controller` | 245 de 378 (64,8 %) | 50 de 86 (58,1 %) |
| `dto.form` | 34 de 54 (63,0 %) | 19 de 32 (59,4 %) |
| **Total** | **1.294 de 1.528 (84,7 %)** | **557 de 740 (75,3 %)** |

La regla de RNF-08 (70 % de líneas en `service`) se cumple con 91,6 %. Los controladores tienen menos cobertura porque varias ramas solo muestran mensajes de error que ya se prueban en los servicios; no es un requisito, pero es el primer lugar donde agregar pruebas si se encuentra un defecto en las pantallas.

**Verificación manual:** cada pull request describe la verificación manual hecha en el navegador (por ejemplo, el PR #9 registra el arranque local, el ingreso con el usuario administrador de demostración y las alertas e indicadores del panel).

**Resultado:** las pruebas de sistema automatizadas se ejecutaron completas y sin fallas. No hay defectos abiertos registrados a la fecha de corte. Falta la ejecución de las pruebas de aceptación (§7.3), que depende del despliegue y de los usuarios de la tienda.

## 7.5 Registro de defectos

Durante la construcción, los defectos que encontraron las pruebas se corrigieron en la misma rama antes de integrar, así que no llegaron a `main`. Desde las pruebas de aceptación, cada defecto se registra aquí y como issue en GitHub.

Severidad: **crítica** (impide registrar movimientos o deja existencias incorrectas), **mayor** (una función no se puede usar, pero hay otra forma de hacerlo), **menor** (presentación o texto).

| ID | Fecha | Caso | Descripción | Severidad | Estado | Corrección (PR) |
|---|---|---|---|---|---|---|
| | | | | | | |

## 7.6 Trazabilidad requisito → prueba

| Requisito | Pruebas automatizadas principales | Aceptación |
|---|---|---|
| RF-01 Iniciar y cerrar sesión | `AuthControllerTest`, `AccesoIntegracionTest` | CPA-01 |
| RF-02 Permisos por perfil | `AutorizacionAdministracionTest`, `AutorizacionInventarioTest`, `AutorizacionOperacionTest` | CPA-01 |
| RF-03 Gestionar usuarios | `UsuarioServiceTest`, `AccesoIntegracionTest` | CPA-01 |
| RF-04 Cambiar contraseña | `UsuarioServiceTest`, `AuthControllerTest` | CPA-01 |
| RF-05 Aviso de privacidad | `AuthControllerTest` | — |
| RF-06, RF-07 Categorías y proveedores | `CategoriaServiceTest`, `ProveedorServiceTest`, `AccesoIntegracionTest` | CPA-02 |
| RF-08, RF-09 Productos y búsqueda | `ProductoServiceTest`, `ProductosYEntradasIntegracionTest`, `AutorizacionInventarioTest` | CPA-02, CPA-06 |
| RF-10, RF-11 Lotes y orden FEFO | `LoteServiceTest`, `ProductosYEntradasIntegracionTest` | CPA-02 |
| RF-12 Entrada | `MovimientoServiceTest`, `ProductosYEntradasIntegracionTest`, `DisparadoresInventarioTest` | CPA-03 |
| RF-13 Venta FEFO | `InventarioServiceTest`, `MovimientoServiceTest`, `VentasBajasAlertasIntegracionTest` | CPA-04 |
| RF-14 Baja | `MovimientoServiceTest`, `DisparadoresInventarioTest`, `VentasBajasAlertasIntegracionTest` | CPA-05 |
| RF-15, RF-16 Existencias | `InventarioServiceTest`, `ProductosYEntradasIntegracionTest` | CPA-06 |
| RF-17 Historial | `VentasBajasAlertasIntegracionTest` | CPA-10 |
| RF-18 Ajustes | `AjustesIntegracionTest`, `DisparadoresInventarioTest`, `AutorizacionOperacionTest` | CPA-10 |
| RF-19 a RF-21, RF-23 Alertas y umbral | `AlertaServiceTest`, `ConfiguracionServiceTest`, `VentasBajasAlertasIntegracionTest`, `AutorizacionOperacionTest` | CPA-07 |
| RF-22 Tarea diaria de vencidos | `LoteServiceTest`, `DisparadoresInventarioTest`, `VentasBajasAlertasIntegracionTest` | CPA-05 |
| RF-24 a RF-27 Reportes y CSV | `ReporteServiceTest`, `ReportesYCargaWebTest`, `ReportesYCargaIntegracionTest` | CPA-08 |
| RF-28 Eventos de agotamiento | `DisparadoresInventarioTest` | CPA-04 |
| RF-29 Indicadores PV y AG | `ReporteServiceTest`, `ReportesYCargaWebTest`, `ReportesYCargaIntegracionTest` | CPA-08 |
| RF-32 Solicitudes no atendidas | `AgotamientoServiceTest`, `AutorizacionOperacionTest`, `ReportesYCargaIntegracionTest`, `DatosDemostracionTest` | CPA-08 |
| RF-30 Panel de inicio | `DashboardControllerTest`, `AlertaServiceTest` | CPA-07 |
| RF-31 Carga inicial | `CargaInicialServiceTest`, `ReportesYCargaWebTest`, `ReportesYCargaIntegracionTest` | CPA-09 |
| RNF-01 Registro en < 1 min | — | CPA-03, CPA-04 |
| RNF-02 Consulta en < 30 s | — | CPA-06 |
| RNF-03 Teléfono desde 360 px | — | CPA-11 |
| RNF-04, RNF-05 HTTPS y seguridad | Pruebas de autorización por perfil | CPA-12 |
| RNF-07 Integridad | `DisparadoresInventarioTest` (`cantidadDelLote_esIgualALaSumaDeSusMovimientos`), `DatosDemostracionTest` | — |
| RNF-08 Cobertura ≥ 70 % en `service` | Regla de JaCoCo en `./mvnw verify` | — |
| RNF-10 Respaldo | Pendiente: la prueba de restauración en una base aparte, obligatoria antes del piloto (`docs/OPERACION.md` §4) | — |

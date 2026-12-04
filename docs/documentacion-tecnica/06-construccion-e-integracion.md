# 6. Construcción e integración del sistema

**Objetivo específico 3** · **EDT 4.1.1** Repositorio y entorno · **EDT 4.2.1 a 4.2.5** Módulos
**Criterio de aceptación (Tabla 5.2, integración):** los componentes integrados funcionan sin defectos críticos abiertos. La disponibilidad por HTTPS durante el piloto se verifica en la implantación (5.2.1).

---

## 6.1 Forma de trabajo

La construcción fue **iterativa e incremental**, con Scrum adaptado a un equipo de tres personas: cuatro sprints de construcción (S1 a S4) y tres incrementos de cierre. Cada incremento se integró en `main` solo cuando compilaba, pasaba todas las pruebas y tenía revisión.

![Figura 14. Flujo de construcción e integración continua](diagramas/png/14-integracion-continua.png)

*Figura 14. Flujo de construcción e integración continua e incrementos integrados en `main`. Elaboración propia.*

| Paso | Práctica | Detalle |
|---|---|---|
| 1 | Historia de usuario | Issue en GitHub Projects con los RF que cubre y sus criterios de aceptación |
| 2 | Rama de trabajo | `feature/N-descripcion` creada desde `main`; nunca se trabaja directamente sobre `main` |
| 3 | Commits | Conventional Commits en español (`feat`, `fix`, `docs`, `test`…) con los RF en el mensaje |
| 4 | Pull request | Plantilla con los RF que cierra, las pruebas ejecutadas y la verificación manual |
| 5 | Integración continua | GitHub Actions compila y ejecuta todas las pruebas (§6.4) |
| 6 | Revisión e integración | Otro integrante revisa el código; el responsable de calidad aprueba la integración |
| 7 | Despliegue | `git pull` y `docker compose -f compose.produccion.yaml up -d --build` en el servidor |

## 6.2 Incrementos integrados

| PR | Fecha | Incremento | Requisitos |
|---|---|---|---|
| #1 | 23/11 | Esqueleto, inicio de sesión provisional y panel de inicio | RF-01, RF-05, RF-30 |
| #2 | 29/11 | Esquema V1, disparadores de inventario y PostgreSQL con Docker | RN-02, RN-03, RN-06, RN-09, RF-28 |
| #3 | 29/11 | **Sprint 1:** acceso con usuarios de la base, usuarios, categorías y proveedores | RF-01 a RF-07, RF-30 |
| #4 | 29/11 | **Sprint 2:** productos, lotes FEFO, entradas y existencias | RF-08 a RF-12, RF-15, RF-16 |
| #5 | 30/11 | **Sprint 3:** ventas FEFO, bajas, alertas, tarea diaria, configuración e historial | RF-13, RF-14, RF-17, RF-19 a RF-23 |
| #6 | 30/11 | **Sprint 4:** reportes, indicadores PV y AG, CSV, carga inicial e integración continua | RF-24 a RF-27, RF-29, RF-31 |
| #7 | 30/11 | Cierre: ajustes de inventario, cobertura, imagen Docker, respaldo y restauración, manual de usuario | RF-18, RNF-08 a RNF-10 |
| #8 | 30/11 | Producción con HTTPS en un servidor con Docker y cookie de sesión segura | RNF-04, RNF-05, RNF-10 |
| #9 | 04/12 | Entorno local: datos de demostración, arranque en un paso y script SQL completo | EDT 3.2.2, 4.1.1 |

Los 31 requisitos funcionales de `docs/REQUISITOS.md` quedaron implementados, incluido RF-18, que era opcional (*Could*).

## 6.3 Integración de los módulos

Los módulos del objetivo 3 se integran en una sola aplicación que comparte la base de datos, la seguridad y el diseño de las pantallas.

| Módulo (objetivo 3) | EDT | Controladores | Servicios | Requisitos |
|---|---|---|---|---|
| Autenticación y control de acceso | 4.2.1 | `AuthController`, `UsuarioController`, `DashboardController` | `UsuarioService`, paquete `security` | RF-01 a RF-05, RF-30 |
| Administración de productos y lotes | 4.2.2 | `CategoriaController`, `ProveedorController`, `ProductoController` | `CategoriaService`, `ProveedorService`, `ProductoService`, `LoteService` | RF-06 a RF-11 |
| Registro de entradas y salidas | 4.2.3 | `MovimientoController` | `MovimientoService`, `InventarioService` | RF-12 a RF-14, RF-17, RF-18 |
| Consulta de existencias | 4.2.3 | `ExistenciaController` | `InventarioService` | RF-15, RF-16 |
| Gestión de vencimientos y alertas | 4.2.4 | `AlertaController`, `ConfiguracionController` | `AlertaService`, `ConfiguracionService`, `LoteVencimientoJob` | RF-19 a RF-23 |
| Reportes e indicadores | 4.2.5 | `ReporteController` | `ReporteService` | RF-24 a RF-27, RF-29 |
| Carga inicial | 5.2.1 | `CargaInicialController` | `CargaInicialService` | RF-31 |

Puntos de integración que comparten todos los módulos:

- **Base de datos única** con los disparadores de inventario: entradas, ventas, bajas, ajustes y carga inicial pasan por el mismo `tg_movimiento_aplicar`, así todas las existencias se calculan igual.
- **`MovimientoService` es la única puerta de escritura del inventario.** La carga inicial, por ejemplo, registra cada fila con `registrarEntrada`, y no inserta lotes por su cuenta.
- **Seguridad común:** `SecurityConfig` protege todas las rutas y `UsuarioActualAdvice` deja el usuario y el contador de alertas disponibles en todas las vistas.
- **Plantilla común:** menú, barra inferior del teléfono, mensajes y formatos están en `templates/fragments`.
- **Manejo de errores común:** `GlobalExceptionHandler` traduce las excepciones de negocio y los códigos `IN001` a `IN006` de la base a mensajes para el usuario.

Tamaño del sistema al corte: 90 clases Java (5.212 líneas), 37 plantillas Thymeleaf, 3 migraciones SQL (371 líneas) y 26 archivos de pruebas (4.066 líneas).

## 6.4 Integración continua

Archivo: [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml). Se ejecuta en cada pull request hacia `main` y en cada push a `main`.

| Paso | Qué hace |
|---|---|
| `actions/checkout@v4` | Descarga el código |
| `actions/setup-java@v4` | Instala JDK 17 (Temurin) con caché de Maven |
| `./mvnw -B -ntp verify` | Compila, ejecuta las 207 pruebas (Testcontainers levanta PostgreSQL 16 en el Docker del ejecutor) y aplica la regla de JaCoCo: falla si el paquete `service` baja del 70 % de líneas cubiertas (RNF-08) |
| `actions/upload-artifact@v4` | Si algo falla, guarda los reportes de pruebas por 7 días |

Para que una integración con pruebas fallidas quede bloqueada, el chequeo *Compilar y probar* debe marcarse como obligatorio en la protección de la rama `main` (configuración de GitHub, no del código).

## 6.5 Entornos

| Entorno | Cómo se levanta | Base de datos | Datos |
|---|---|---|---|
| Local (`dev`) | `scripts/iniciar-local.ps1` | PostgreSQL 16 en Docker (puerto 5433) o el de Windows (5432) | Datos de demostración: 4 usuarios, 20 productos y un mes de movimientos |
| Pruebas | `./mvnw verify` | PostgreSQL 16 en Testcontainers, una base nueva por ejecución | Solo el esquema; cada prueba crea sus datos |
| Producción (`prod`) | `docker compose -f compose.produccion.yaml up -d --build` | PostgreSQL 16 en un contenedor sin puertos publicados | Carga inicial del inventario real (RF-31) |

Los pasos detallados están en [`docs/PUESTA_EN_MARCHA.md`](../PUESTA_EN_MARCHA.md) y [`docs/OPERACION.md`](../OPERACION.md).

## 6.6 Definición de terminado

Un elemento pasa a *Hecho* cuando (anteproyecto 7.3.3 y `README.md` §13):

- Cumple sus criterios de aceptación.
- Sus pruebas pasan (y, por la regla de la integración continua, la cobertura de `service` sigue en 70 % o más).
- Otro integrante revisó el pull request.
- Está integrado en `main` sin conflictos.
- No tiene defectos críticos conocidos.
- La documentación afectada (`REQUISITOS.md`, `ARQUITECTURA.md`, manual) está actualizada.

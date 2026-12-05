# control-inventario-abarrotes-pamplona

Guía para el equipo de trabajo en este repositorio. Léela completa al iniciar cada sesión. Si algo de este archivo contradice una instrucción del desarrollador en la sesión, pregunta antes de actuar.

---

## 1. Qué estamos construyendo

Sistema web para el **control de existencias y vencimientos** de una tienda de abarrotes en Pamplona (Colombia). Proyecto académico del Proyecto Integrador AR, Ingeniería de Sistemas, Universidad de Pamplona. Equipo: Cristian Camargo (Product Owner), Owen Fuentes (Scrum Master), Jeison Clavijo (responsable de calidad); los tres desarrollan.

- **Problema:** inventario en cuadernos y hoja de cálculo → mercancía vencida sin gestión, agotamientos de productos de alta rotación, compras sin información confiable.
- **Usuarios:** el propietario (`ADMIN`) y dos empleados (`OPERADOR`). Una sola tienda.
- **Núcleo:** productos con lotes y fecha de vencimiento; entradas, ventas y bajas; existencias en tiempo real; ventas descontadas por **FEFO**; alertas de stock mínimo y de vencimiento; reportes.
- **Por qué importa medir:** el proyecto evalúa con una prueba piloto de 2 semanas si el sistema reduce ≥ 30 % las pérdidas por vencimiento (PV) y ≥ 40 % los agotamientos (AG). Los datos que el sistema guarda (bajas por motivo, eventos de agotamiento) alimentan esa evaluación: no los simplifiques ni los elimines.

## 2. Fuentes de verdad

| Archivo | Cuándo leerlo |
|---|---|
| `docs/REQUISITOS.md` | Siempre que implementes una funcionalidad: RF, RNF, reglas de negocio (RN) y permisos. |
| `docs/ARQUITECTURA.md` | Al crear clases, tablas, rutas o configuración: estructura, modelo de datos, flujos y seguridad. |
| `docs/PLAN_DE_FASES.md` | Para saber qué sprint está en curso y qué entra en él. |
| `docs/PUESTA_EN_MARCHA.md` | Para poner a correr el sistema: en tu computador, en un ensayo de producción o en el servidor del piloto. |
| `docs/OPERACION.md` | Al construir la imagen Docker, desplegar, respaldar o restaurar la base de datos. |
| `docs/MANUAL_DE_USUARIO.md` | Al cambiar una pantalla: el manual de la tienda debe seguir coincidiendo con ella. |
| `docs/documentacion-tecnica/` | Para el documento del trabajo de grado: caracterización y BPMN, casos de uso, flujo de datos, diseño, modelo de datos, construcción y pruebas, con sus figuras. Si cambias el modelo, una ruta o un flujo, actualiza la figura en `diagramas/generar_diagramas.py`. |
| `docs/documentacion-investigativa/` | Instrumentos de medición, línea base, registros del piloto y análisis comparativo (PV, AG, TC y productos de alta rotación). El proyecto es hipotético: los datos son **sintéticos**, los generan `linea-base/generar_linea_base.py` y `piloto/simular_piloto.py` con semilla fija y siempre se declaran como tales. Las fórmulas del reporte de indicadores deben coincidir con las del instrumento. |
| `docs/pendon/` | Pendón A2 del proyecto en PowerPoint editable y en PDF, sobre el diseño base de los pendones del programa, y el guion para sustentarlo en la feria. Si cambia una cifra (pruebas, cobertura, indicadores), actualízala también en los dos. |

El anteproyecto en Word no está en el repositorio y no lo necesitas. Si un requisito no está en `docs/`, no lo inventes: pregunta.

## 3. Estado actual

> Actualiza esta sección al inicio de cada sprint (responsable: Scrum Master).

- **Fase:** F4 — Construcción · **Sprint:** S4 (cierre) · **Semana del cronograma:** 12
- **Objetivo del sprint:** sistema completo y probado: ajustes de inventario (RF-18), pruebas de sistema, imagen Docker, respaldo y restauración, y manual de usuario.
- **Siguiente hito:** H4 — sistema integrado, probado y desplegado con el inventario inicial (falta elegir el proveedor de alojamiento).

## 4. Stack

Java 21 · Spring Boot (última GA estable de start.spring.io; no fijes la versión de memoria) · Spring MVC + Thymeleaf · Bootstrap 5.3 local en `static/vendor` · Spring Security · Spring Data JPA/Hibernate · PostgreSQL · Flyway · Bean Validation · Lombok (limitado) · JUnit 5, Mockito, Testcontainers, JaCoCo · Maven Wrapper · Docker · GitHub Actions.

Si una dependencia (por ejemplo, los extras de Thymeleaf para Spring Security) no es compatible con la versión de Spring Boot del proyecto, detente y propón la alternativa; no bajes la versión de Spring Boot por tu cuenta.

## 5. Arquitectura en breve

Monolito por capas, paquete raíz `com.tienda.inventario`. Estructura completa en `docs/ARQUITECTURA.md` §3.

```
controller → service → repository → PostgreSQL
     ↓           ↓
 templates   model / dto / exception
```

- **Controladores delgados:** validan el formulario, llaman un servicio, devuelven vista o redirect. Nunca usan repositorios.
- **`@Transactional` solo en servicios.** `MovimientoService` orquesta los casos de uso; `InventarioService` calcula existencias y asigna FEFO. La cantidad y el estado de cada lote y los eventos de agotamiento los actualizan los disparadores de `V2__disparadores.sql` al insertar el movimiento: Java nunca escribe `lote.cantidad_actual`.
- **Formularios con DTO** (`dto/form`) y Bean Validation; nunca enlaces una entidad a un formulario de edición.
- **Esquema solo con Flyway** (`src/main/resources/db/migration/V{n}__descripcion.sql`). `spring.jpa.hibernate.ddl-auto=validate`.
- **Fechas:** inyecta `java.time.Clock` (zona `America/Bogota`) y úsalo para "hoy". Nunca `LocalDate.now()` sin reloj: las pruebas de vencimiento lo necesitan.
- **Cantidades y dinero:** `BigDecimal` (cantidades con 2 decimales, pesos sin decimales). Nunca `double`.

## 6. Reglas de negocio que no se negocian

Resumen; detalle en `docs/REQUISITOS.md` §5.

1. **FEFO (RN-01):** una venta descuenta primero del lote `VIGENTE` con vencimiento más próximo; sin fecha, por fecha de ingreso. Una venta que abarca varios lotes crea un movimiento por lote con la misma `referencia`.
2. **Sin existencias negativas (RN-02)** en lote ni en producto.
3. **Lotes vencidos (RN-03)** no se venden; solo salen por baja `BAJA_VENCIMIENTO`.
4. **Movimientos inmutables (RN-06):** no hay `UPDATE` ni `DELETE` de movimientos; se corrige con ajustes.
5. **Borrado lógico (RN-07)** para productos, categorías, proveedores y usuarios.
6. **Trazabilidad (RN-08):** todo movimiento guarda usuario, fecha-hora y tipo.
7. **Agotamientos (RF-28):** se abre un `EventoAgotamiento` cuando la existencia del producto llega a 0 y se cierra con la siguiente entrada. Lo hace un disparador; no lo dupliques en Java.

## 7. Fuera de alcance — no lo implementes aunque parezca útil

API REST pública o SPA (React, Angular, Vue); app móvil nativa; facturación electrónica, DIAN o POS; pagos, ventas en línea, domicilios; notificaciones por SMS, WhatsApp o correo; pedidos automáticos; contabilidad o nómina; datos de clientes; integración con lectores de código de barras o impresoras. Si una tarea parece requerir algo de esta lista, detente y avisa.

## 8. Cómo trabajas en cada tarea

Cada tarea corresponde a un issue de GitHub que cita sus RF.

1. **Entender.** Lee el issue, los RF/RN citados y las secciones pertinentes de `docs/`. Si falta un criterio de aceptación o hay ambigüedad, pregunta antes de escribir código.
2. **Planear.** Propón un plan corto: archivos a crear o modificar, migración (si aplica) y pruebas. **Espera aprobación** si el cambio toca el esquema de la base de datos, la seguridad, más de ~8 archivos o el módulo de otro integrante.
3. **Rama.** Trabaja en `feature/<n°issue>-<descripcion-corta>` creada desde `main` actualizado. Nunca hagas commit directo en `main`.
4. **Implementar en este orden:** migración → entidad/enum → repositorio → servicio + pruebas unitarias → DTO → controlador → vista → prueba de capa web.
5. **Verificar:** `./mvnw verify` debe pasar. Arranca la aplicación con el perfil `dev` y revisa la pantalla tocada en ancho de escritorio y de teléfono (360 px).
6. **Commits pequeños** con Conventional Commits en español: `feat(movimientos): registrar venta con asignación FEFO (RF-13) refs #14`. Tipos: `feat`, `fix`, `test`, `refactor`, `docs`, `chore`, `build`, `ci`.
7. **Pull request** hacia `main` con la plantilla de `.github/pull_request_template.md`: RF que cierra, qué cambió, cómo probarlo y capturas si hay vistas. **No hagas merge**: otro integrante revisa y aprueba (definición de terminado).
8. **Documentación:** si cambias rutas, entidades, variables de entorno o comandos, actualiza `README.md` y el documento de `docs/` que corresponda en el mismo PR.

## 9. Convenciones de código

- **Nombres:** dominio en español y sufijos técnicos en inglés (`ProductoService`, `LoteRepository`, `registrarVenta`). Tablas y columnas en `snake_case` singular (`movimiento`, `fecha_vencimiento`).
- **Inyección por constructor** (`private final` + `@RequiredArgsConstructor`); nada de `@Autowired` en campos.
- **Entidades:** `@Getter`/`@Setter`/`@NoArgsConstructor`; sin `@Data`; relaciones `LAZY`; `@Version` en `Lote`; `equals`/`hashCode` por id solo si hace falta.
- **Vistas Thymeleaf:** layout común en `templates/fragments`; formularios con `th:object` y `th:errors`; acciones `POST` con `th:action` (CSRF automático); patrón POST-redirect-GET con mensajes flash; listas largas paginadas (`Pageable`, 20 por página); componentes de Bootstrap sin CSS personalizado salvo en `static/css/app.css`.
- **Textos de interfaz** en español de Colombia; fechas `dd/MM/yyyy`; pesos con separador de miles y sin decimales.
- **Errores:** excepciones de negocio en `exception/` traducidas por `GlobalExceptionHandler` a un mensaje claro; el usuario nunca ve trazas.
- **Logs:** SLF4J; sin contraseñas ni datos personales (Ley 1581).

## 10. Pruebas

- **Obligatorias:** pruebas unitarias de `MovimientoService`, `InventarioService` (FEFO con varios lotes, lotes sin fecha, existencia insuficiente, cierre de agotamiento), `AlertaService` (bordes del umbral) y `LoteService.marcarVencidos`.
- **Repositorios** con Testcontainers PostgreSQL cuando haya consultas propias (orden FEFO, alertas, reportes).
- **Controladores:** al menos una prueba de autorización por ruta protegida (`ADMIN` sí, `OPERADOR` no).
- **Invariante (RNF-07):** prueba que verifica `lote.cantidad_actual = Σ movimientos del lote`.
- Fija la fecha con un `Clock` fijo en las pruebas. Cobertura objetivo ≥ 70 % en `service` (reporte JaCoCo en `target/site/jacoco`).
- Nombres de prueba descriptivos en español: `registrarVenta_consumePrimeroElLoteQueVenceAntes()`.

## 11. Comandos

```bash
powershell -ExecutionPolicy Bypass -File scripts\iniciar-local.ps1   # todo el entorno local en un paso (Windows)
docker compose up -d                                   # PostgreSQL de desarrollo
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev  # arrancar en http://localhost:8080 (con datos de demostración)
./mvnw test                                            # pruebas unitarias
./mvnw verify                                          # pruebas + integración + cobertura (lo que corre CI)
docker build -t inventario .                           # imagen de producción (docs/OPERACION.md)
docker compose -f compose.produccion.yaml up -d --build # producción: app + PostgreSQL + HTTPS (docs/PUESTA_EN_MARCHA.md)
scripts/respaldo.sh                                    # respaldo de la base en ./respaldos (Git Bash en Windows)
scripts/restaurar.sh respaldos/<archivo>.dump          # restaura en una base aparte y verifica
```

En Windows usa `mvnw.cmd`. Las credenciales salen de `.env` (copia de `.env.example`); nunca las escribas en archivos versionados. Con el perfil `dev` la base se carga además con los datos de demostración de `src/main/resources/db/demo` (usuarios `lperez`, `dmorales` y `cruiz`; detalle en `docs/PUESTA_EN_MARCHA.md` §1.3). El script SQL completo de la base está en `base-de-datos/inventario_completo.sql`.

## 12. Nunca

- Hacer commit en `main`, hacer merge de PRs o forzar *push*.
- Editar una migración que ya está en `main`: crea una nueva `V{n+1}__...`.
- Usar `ddl-auto=update` o `create`, ni desactivar CSRF o la seguridad para "probar".
- Escribir credenciales, tokens o contraseñas en el código, en `application*.properties` o en los commits.
- Agregar dependencias, cambiar la versión de Java/Spring Boot o la estructura de paquetes sin aprobación.
- Borrar o reescribir pruebas que fallan para que el build pase.
- Implementar funcionalidades fuera de alcance (§7) o fuera del issue en curso.

## 13. Definición de terminado (anteproyecto 7.3.3)

Un elemento pasa a **Hecho** cuando: cumple sus criterios de aceptación; sus pruebas pasan; otro integrante revisó el PR; está integrado en `main` sin conflictos; no tiene defectos críticos conocidos; y la documentación afectada está actualizada.

## 14. Glosario

**FEFO:** *First Expired, First Out*, primero en vencer, primero en salir. **Lote:** unidades de un producto que ingresaron juntas con la misma fecha de vencimiento. **Baja:** salida no vendida (vencimiento, daño, otro). **Alta rotación:** producto marcado por el propietario como de venta frecuente (base del indicador AG). **PV / AG:** indicadores del estudio (`docs/REQUISITOS.md` §7). **Hito H1–H6:** puntos de control del cronograma (`docs/PLAN_DE_FASES.md`).

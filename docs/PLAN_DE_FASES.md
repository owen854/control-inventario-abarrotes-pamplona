# Plan de ejecución por fases

**Base:** anteproyecto_PI_v0.8 — metodología híbrida (7.1), EDT y diccionario (8.1–8.2), hitos (8.3) y cronograma de 16 semanas (8.4).
**Uso:** guía operativa del equipo de trabajo. El Scrum Master mantiene al día la sección "Estado actual" de `README.md` con este plan.

---

## 1. Enfoque

El anteproyecto define un **ciclo de vida híbrido**:

- **Predictivo** para lo que no puede moverse: diagnóstico y línea base, requisitos y diseño, piloto y evaluación. Cada fase cierra con un hito de fecha fija (H1–H6).
- **Adaptativo** para construir el software: sprints de una semana con Scrum, tablero Kanban en GitHub Projects (WIP: 3 en progreso, 2 en revisión) e historias de usuario con criterios de aceptación.
- **Cadencia semanal en las 16 semanas:** planificación al inicio, 3 seguimientos asíncronos por chat, refinamiento de 20 min, revisión en la clase (con el propietario cada dos semanas) y retrospectiva de 10 min.

Las herramientas de apoyo del equipo de trabajo aceleran la implementación y las pruebas, pero no reemplazan la revisión humana de cada PR ni las decisiones del Product Owner.

---

## 2. Mapa de fases

| Fase | Semanas | Componente | Paquetes EDT | Hito de salida |
|---|---|---|---|---|
| **F1** Planificación | S1–S2 | Predictivo | 1.1.1, 1.1.2 | **H1** Anteproyecto y plan de trabajo aprobados |
| **F2** Diagnóstico y línea base | S3–S4 | Predictivo | 2.1.1, 2.1.2, 2.2.1, 2.2.2 | **H2** Línea base de PV, AG y tiempo de consulta (14 días) |
| **F3** Requisitos y diseño (+ Sprint 0) | S5–S8 | Predictivo + preparación técnica | 3.1.1, 3.1.2, 3.2.1, 3.2.2, 3.2.3, 5.1.1, 4.1.1* | **H3** Requisitos y diseño validados; prueba de concepto desplegada |
| **F4** Construcción (Sprints 1–4) | S9–S12 | Adaptativo | 4.2.1–4.2.5, 5.1.2, 5.2.1, 1.2.2 | **H4** Sistema integrado, probado y desplegado |
| **F5** Implantación y piloto | S13–S14 | Predictivo | 5.2.2, 5.3.1 | **H5** Piloto concluido con registros completos |
| **F6** Evaluación y cierre | S15–S16 | Predictivo | 5.3.2, 1.3.1, 1.3.2 | **H6** Evaluación concluida y resultados socializados |
| Transversal | S1–S16 | — | 1.2.1 | Bitácora semanal (16 registros) |

\* **Ajuste recomendado (no cambia el documento):** adelantar 4.1.1 (repositorio y CI) a la semana 8 como "Sprint 0", junto con su predecesor 3.2.1. Así se reduce la carga de las semanas 9 a 12, que es el pico del proyecto (sección 6).

**Calendario real** — completar con las fechas del semestre:

| S1 | S2 | S3 | S4 | S5 | S6 | S7 | S8 | S9 | S10 | S11 | S12 | S13 | S14 | S15 | S16 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| | | | | | | | | | | | | | | | |

---

## 3. Detalle de cada fase

Formato de responsables: **O** = Owen Fuentes, **C** = Cristian Camargo, **J** = Jeison Clavijo. Entre paréntesis, horas de cada integrante en el paquete. El **responsable** del diccionario de la EDT figura en negrilla.

### F1 · Planificación (S1–S2) → H1

| Paquete | Entregable | Horas |
|---|---|---|
| 1.1.1 Anteproyecto ajustado | Documento en plantilla institucional (v0.8) | **O**9 · C2 · J3 |
| 1.1.2 Plan de trabajo | EDT, hitos, cronograma, tablero GitHub Projects con backlog inicial | **O**6 · C1 · J1 |

**Salida:** documento aprobado por el director y enlace del tablero compartido con el docente.

### F2 · Diagnóstico y línea base (S3–S4) → H2

| Paquete | Entregable | Horas |
|---|---|---|
| 2.1.1 Caracterización del proceso | Diagrama del proceso actual y dificultades | **C**6 · O2 |
| 2.1.2 Productos de alta rotación | Listado clasificado por volumen de salidas | **C**6 · J2 |
| 2.2.1 Instrumentos de medición | Formatos de PV, AG y tiempo de consulta; formato de autorización de datos | **J**6 |
| 2.2.2 Informe de línea base | Indicadores de 14 días | **C**6 · O2 · J2 |

**Conexión con el código:** la **fórmula de PV** y la **lista de alta rotación** que salgan de aquí se copian en `docs/REQUISITOS.md` §7 y §9. El sistema debe calcular PV y AG exactamente igual que los formatos manuales, o la comparación del estudio no es válida.

### F3 · Requisitos y diseño + Sprint 0 (S5–S8) → H3

| Paquete | Entregable | Horas | Semana |
|---|---|---|---|
| 3.1.1 Documento de requisitos | `docs/REQUISITOS.md` validado y firmado por el propietario (resolver §9) | **C**10 · O2 · J2 | S5–S6 |
| 3.1.2 Product Backlog | Un issue por RF en GitHub Projects, con prioridad, estimación y sprint | **C**6 | S6 |
| 3.2.3 Diseño de interfaz | Prototipo en Figma (`PROMPT_FIGMA.md`) validado por el propietario | **O**8 | S6–S7 |
| 3.2.2 Modelo de datos | Modelo E-R + `V1__esquema_inicial.sql` | **J**6 · C2 · O2 | S7 |
| 5.1.1 Casos de prueba | Casos de prueba por historia priorizada | **J**8 | S7–S8 |
| 3.2.1 Arquitectura y prueba de concepto | `docs/ARQUITECTURA.md` + esqueleto desplegado con HTTPS | **J**6 · C2 | S8 |
| 4.1.1 Repositorio y entorno (Sprint 0) | Repositorio con ramas protegidas, CI y despliegue automático | **J**6 | S8 |

**Sprint 0 (S8) — objetivo:** *"El repositorio compila, ejecuta pruebas y despliega automáticamente un esqueleto con inicio de sesión provisional por HTTPS."*

**Salida (H3):** requisitos firmados, modelo de datos revisado por el asesor, prototipo validado, URL de la prueba de concepto funcionando desde un teléfono.

### F4 · Construcción (S9–S12) → H4

Detalle por sprint en la sección 4.

| Paquete | Horas |
|---|---|
| 4.2.1 Usuarios y autenticación | **J**6 · O4 |
| 4.2.2 Productos, categorías, proveedores y lotes | **C**14 · O6 |
| 4.2.3 Movimientos y existencias (FEFO) | **E**: C10 · J10 · O4 |
| 4.2.4 Alertas | **J**10 · O6 · C4 |
| 4.2.5 Reportes | **O**6 · C2 |
| 5.1.2 Pruebas de sistema | **J**6 · C2 |
| 5.2.1 Despliegue con inventario inicial | **J**3 · C3 |
| 1.2.2 Informe de seguimiento y control | **O**6 |

**Salida (H4):** pruebas de sistema sin errores críticos abiertos, *release* etiquetado en GitHub (`v1.0.0`), sistema desplegado con el inventario inicial.

### F5 · Implantación y piloto (S13–S14) → H5

| Paquete | Entregable | Horas |
|---|---|---|
| 5.2.2 Manual y capacitación | Manual de usuario; sesión de 2 h; lista de chequeo firmada | **O**6 · C2 |
| 5.3.1 Registros del piloto | 14 días de datos de PV, AG y tiempo de consulta; respaldos diarios | **C**6 · O2 · J2 |

**Reglas durante el piloto:** congelar funcionalidades (*feature freeze*); solo se integran correcciones de defectos críticos, con PR revisado y registro en la bitácora de incidencias. Respaldo diario de la base de datos (RNF-10), a cargo de J.

### F6 · Evaluación y cierre (S15–S16) → H6

| Paquete | Entregable | Horas |
|---|---|---|
| 5.3.2 Análisis comparativo | Informe de PV y AG: línea base vs. piloto frente a las metas (30 % / 40 %) | **E**: C4 · O4 · J4 |
| 1.3.1 Informe final y acta de cierre | Informe aprobado; acta con el propietario (incluye acuerdo de alojamiento) | **O**6 · C4 · J4 |
| 1.3.2 Socialización | Presentación y póster | **E**: O2 · C3 · J3 |

### Transversal · Seguimiento (S1–S16)

| Paquete | Entregable | Horas |
|---|---|---|
| 1.2.1 Bitácora y actas | Un registro semanal (avances, impedimentos, retrospectiva) | **O**12 |

---

## 4. Sprints de construcción

Cada sprint dura una semana. Los RF están en `docs/REQUISITOS.md`. La columna "Quién" indica quién lidera cada historia; las revisiones de PR siempre las hace otra persona.

### Sprint 1 · S9
**Objetivo:** *"Los usuarios ingresan según su perfil y el administrador gestiona usuarios, categorías y proveedores."*

| RF | Historia | Quién |
|---|---|---|
| RF-01, RF-02 | Inicio de sesión y autorización por perfil (Spring Security) | J |
| RF-03 | Gestión de usuarios | J |
| RF-04, RF-05 | Cambio de contraseña; aviso de privacidad | O |
| RF-30 (mínimo) | Layout, menú y panel de inicio básico | O |
| RF-06, RF-07 | Categorías y proveedores | C |

### Sprint 2 · S10 — punto de control intermedio (50–60 %)
**Objetivo:** *"El catálogo de productos está completo y las entradas crean lotes con su fecha de vencimiento."*

| RF | Historia | Quién |
|---|---|---|
| RF-08, RF-09 | Productos y búsqueda | C |
| RF-10, RF-12 | Registrar entrada que crea lote | C + J |
| RF-15 | Cálculo de existencias (`InventarioService`) | J |
| RF-11 | Lotes de un producto en orden FEFO | O |

**Revisión con el propietario:** validar las pantallas de productos y entradas con datos reales de la tienda.

### Sprint 3 · S11
**Objetivo:** *"Se venden productos por FEFO, se registran bajas y el panel muestra alertas de stock y vencimiento."*

| RF | Historia | Quién |
|---|---|---|
| RF-13 | Venta con asignación FEFO y previsualización | C + J |
| RF-14 | Bajas por vencimiento, daño u otro | C |
| RF-28 | Eventos de agotamiento | J |
| RF-19, RF-20, RF-22 | Alertas de stock y vencimiento; tarea diaria | J |
| RF-21 | Configuración del umbral | C |
| RF-16, RF-17, RF-23 | Consulta de existencias, historial, contador de alertas | O |

### Sprint 4 · S12 → H4
**Objetivo:** *"El sistema está completo, probado sin errores críticos y desplegado con el inventario inicial."*

| RF / tarea | Historia | Quién |
|---|---|---|
| RF-24, RF-25, RF-26 | Reportes de existencias, próximos a vencer y bajas | O |
| RF-30 (completo) | Panel de inicio con indicadores | O |
| RF-27, RF-29 | Exportación CSV e indicadores PV/AG | C |
| RF-31 | Carga inicial desde CSV | C |
| 5.1.2 | Ejecución de pruebas de sistema y corrección de defectos | J (+ todos) |
| 5.2.1 | Despliegue de producción, respaldo y restauración probados | J |
| RF-18 (Could) | Ajustes de inventario — solo si sobra capacidad | — |

**Orden de recorte si el sprint se atrasa:** primero RF-18, luego RF-27, RF-23 y RF-17. Nunca se recortan los RF de prioridad **M** ni RF-28/RF-29, porque alimentan la evaluación del piloto (si no se alcanzan, el piloto usa los formatos manuales).

---

## 5. Cómo trabaja el equipo de trabajo en cada fase

| Fase | Qué hace | Qué no hace |
|---|---|---|
| F2 | Plantillas de los formatos de medición (hoja de cálculo o CSV). | Inventar datos o resultados de la línea base. |
| F3 | Generar el proyecto base, `V1__esquema_inicial.sql` a partir del modelo aprobado, CI, `Dockerfile`, `compose.yaml`; borradores de casos de prueba a partir de los RF. | Decidir requisitos o validar el prototipo (eso lo hace el propietario). |
| F4 | Implementar issue por issue siguiendo `README.md` §8; escribir pruebas; revisar el propio diff antes del PR. | Hacer merge, cambiar el alcance, saltarse la revisión de otro integrante. |
| F5 | Diagnosticar y corregir defectos críticos; scripts de respaldo y restauración; consultas de verificación de datos del piloto. | Agregar funcionalidades durante el piloto. |
| F6 | Consultas SQL y exportaciones para calcular PV y AG. | Redactar conclusiones sin revisar los datos. |

### Primeros pasos (Sprint 0)

1. Crear el repositorio `control-inventario-abarrotes-pamplona` en GitHub (privado), con acceso para los tres integrantes y el docente.
2. Copiar a la raíz `README.md` y la carpeta `docs/`. Hacer el primer commit en `main` y luego proteger `main` (PR obligatorio, 1 aprobación, CI en verde).
3. El equipo de trabajo abre la carpeta del repositorio y usa, en sesiones separadas, estos prompts:

```text
Lee README.md y docs/ARQUITECTURA.md. Genera el proyecto base con Spring Initializr
(última versión GA de Spring Boot, Java 21, Maven, paquete com.tienda.inventario) con
Web, Thymeleaf, Security, Data JPA, PostgreSQL, Flyway, Validation, Lombok, DevTools y
Testcontainers. Crea la estructura de paquetes de ARQUITECTURA.md §3 sin lógica todavía,
compose.yaml con PostgreSQL, .env.example, .gitignore y perfiles dev/prod.
Muéstrame el plan antes de crear archivos. Rama: feature/1-esqueleto.
```

```text
Con el modelo de datos de docs/ARQUITECTURA.md §5 escribe V1__esquema_inicial.sql
(tablas, claves, CHECK de cantidades e índices) y las entidades JPA con sus enums.
ddl-auto=validate debe pasar al arrancar con el perfil dev. Agrega una prueba con
Testcontainers que arranque el contexto. Rama: feature/2-esquema-v1.
```

```text
Configura GitHub Actions (.github/workflows/ci.yml) para ejecutar ./mvnw -B verify en
cada pull request a main, un Dockerfile multi-etapa para producción, la plantilla de
pull request y la plantilla de issue de historia de usuario.
Rama: feature/3-ci-docker.
```

### Plantilla de prompt para cada historia (F4)

```text
Implementa el issue #<n>: <título>. Requisitos: RF-xx (y RN-yy si aplica) de
docs/REQUISITOS.md. Sigue README.md §8: primero muéstrame el plan (archivos, migración
si aplica, pruebas); después de mi aprobación implementa en la rama
feature/<n>-<slug>, ejecuta ./mvnw verify y prepara la descripción del PR.
```

---

## 6. Carga de trabajo por integrante

Horas estimadas del diccionario de la EDT (280 h), repartidas entre responsable y apoyo. Techo: 96 h por integrante.

| Fase | Owen (SM, documentación) | Cristian (PO) | Jeison (calidad, despliegue) | Total |
|---|:-:|:-:|:-:|:-:|
| F1 Planificación (S1–S2) | 15 | 3 | 4 | 22 |
| F2 Diagnóstico (S3–S4) | 4 | 18 | 10 | 32 |
| F3 Requisitos, diseño y Sprint 0 (S5–S8) | 12 | 20 | 28 | 60 |
| F4 Construcción (S9–S12) | 32 | 35 | 35 | 102 |
| F5 Implantación y piloto (S13–S14) | 8 | 8 | 2 | 18 |
| F6 Evaluación y cierre (S15–S16) | 12 | 11 | 11 | 34 |
| Transversal: bitácora (S1–S16) | 12 | — | — | 12 |
| **Total** | **95** | **95** | **90** | **280** |

**Lectura de la tabla**

- Cada integrante queda por debajo de 96 h y los tres programan en F4 (Owen ≈ 26 h de código, Cristian ≈ 30 h, Jeison ≈ 26 h, más pruebas y despliegue).
- **Pico de carga:** en F4 cada integrante trabaja **≈ 8 a 9 h por semana**, por encima de las 6 h nominales; se compensa con las semanas más livianas de F1, F2 y F5. Medidas: adelantar 4.1.1 a S8 (ya incluido), apoyarse en el equipo de trabajo para la implementación y las pruebas, y aplicar el orden de recorte de la sección 4.
- Owen concentra la gestión (bitácora, informes, manual, prototipo) y en código lidera vistas, existencias y reportes. Cristian lidera catálogo, movimientos e indicadores, coherente con su rol de Product Owner. Jeison lidera seguridad, inventario/FEFO, alertas, pruebas y despliegue, coherente con su rol de calidad.
- Esta distribución cambia las horas de apoyo, no los responsables del diccionario de la EDT (Tabla 8.1 del anteproyecto).

---

## 7. Configuración del tablero (GitHub Projects)

- **Columnas:** Backlog · Por hacer · En progreso (WIP 3) · En revisión (WIP 2) · Hecho.
- **Campos:** Iteración (S0–S4, semanal), Prioridad (M/S/C), Estimación (horas), Responsable, RF.
- **Etiquetas:** `historia`, `tarea-tecnica`, `defecto`, `documentacion`; por módulo: `usuarios`, `catalogo`, `lotes`, `movimientos`, `alertas`, `reportes`, `infra`.
- **Milestones:** H1 a H6, con la fecha del calendario de la sección 2.
- **Regla de flujo:** una historia pasa a "En revisión" solo con PR abierto y CI en verde; pasa a "Hecho" solo con la definición de terminado completa.

---

## 8. Riesgos de ejecución

| Riesgo | Señal | Respuesta |
|---|---|---|
| Atraso en la construcción | Al cierre de S10 el avance es < 50 % | Aplicar el orden de recorte; reasignar apoyo entre integrantes; informar en la revisión. |
| Despliegue o HTTPS no funciona | La prueba de concepto falla en S8 | Cambiar de proveedor antes de S9; no iniciar Sprint 1 sin despliegue funcionando. |
| Datos del piloto no comparables | La fórmula de PV del sistema difiere de la línea base | Prevalece el instrumento 2.2.1; corregir el reporte antes de S13. |
| Propietario no disponible para validar | Se pospone la revisión quincenal | Validar con capturas o video y dejar constancia en la bitácora. |
| Dependencia incompatible con la versión de Spring Boot | Falla el arranque o la compilación en Sprint 0 | Resolver en Sprint 0; no avanzar con un esqueleto inestable. |

# Requisitos del sistema — Control de existencias y vencimientos

**Proyecto:** control-inventario-abarrotes-pamplona · Proyecto Integrador AR (167410), Universidad de Pamplona
**Fuente:** anteproyecto_PI_v0.8 (secciones 5.2, 5.4, 6.1, 7.3 y 8) y arquitectura aprobada (`docs/ARQUITECTURA.md`)
**Estado:** borrador para validar con el propietario (paquete EDT 3.1.1, hito H3). Los puntos marcados **[VALIDAR]** se confirman en esa reunión.

---

## 1. Contexto en una página

Una tienda de abarrotes de Pamplona controla su inventario con cuadernos y una hoja de cálculo desactualizada. Consecuencias: mercancía que se vence sin gestión, agotamientos frecuentes de productos de alta rotación, decisiones de compra sin información confiable y tiempo perdido revisando existencias físicamente.

El sistema web centraliza productos, lotes con fecha de vencimiento y movimientos (entradas, ventas, bajas), calcula existencias en tiempo real, descuenta las ventas por **FEFO** (primero en vencer, primero en salir) y genera alertas de stock mínimo y de vencimiento próximo.

**Metas que el sistema debe hacer medibles** (diseño preexperimental: 2 semanas de línea base vs. 2 semanas de piloto):

| Indicador | Meta | Cómo lo apoya el sistema |
|---|---|---|
| PV — % de unidades perdidas por vencimiento | Reducir ≥ 30 % | Bajas tipificadas por motivo (RF-14), reporte de bajas (RF-26), reporte de indicadores (RF-29) |
| AG — agotamientos semanales de productos de alta rotación | Reducir ≥ 40 % | Marca de alta rotación (RF-08), registro de eventos de agotamiento (RF-28), alertas de stock mínimo (RF-19) |
| Tiempo de consulta de existencias | < 30 s | Búsqueda rápida (RF-09) y consulta de existencias (RF-16) |

---

## 2. Actores y permisos

| Actor | Perfil en el sistema | Descripción |
|---|---|---|
| Propietario | `ADMIN` | Administra usuarios, catálogo, configuración y reportes. Usuario clave del proyecto. |
| Empleados (2) | `OPERADOR` | Registran entradas, ventas y bajas; consultan existencias, lotes y alertas. |

**Matriz de permisos** (A = administrador, O = operador) **[VALIDAR con el propietario]**

| Función | A | O |
|---|:-:|:-:|
| Iniciar/cerrar sesión, cambiar su contraseña | ✔ | ✔ |
| Gestionar usuarios | ✔ | — |
| Consultar categorías, proveedores y productos | ✔ | ✔ |
| Crear/editar/desactivar categorías, proveedores y productos | ✔ | — |
| Registrar entradas, ventas y bajas | ✔ | ✔ |
| Registrar ajustes de inventario | ✔ | — |
| Consultar existencias, lotes y alertas | ✔ | ✔ |
| Configurar umbral de alertas | ✔ | — |
| Reportes de existencias y próximos a vencer | ✔ | ✔ |
| Reportes de bajas, indicadores y exportación CSV | ✔ | — |
| Carga inicial de inventario | ✔ | — |

---

## 3. Convenciones

- **ID:** `RF-nn` (funcional), `RNF-nn` (no funcional), `RN-nn` (regla de negocio). Los IDs no se reutilizan ni se renumeran.
- **Prioridad (MoSCoW):** **M** = Must (sin esto no hay piloto), **S** = Should (importante; se recorta solo si el sprint se atrasa), **C** = Could (si sobra tiempo).
- **EDT:** paquete de trabajo del anteproyecto que lo contiene. **Sprint:** S0 (semana 8) a S4 (semana 12).
- Cada issue de GitHub referencia al menos un RF y cada pull request cita los RF que cierra.

---

## 4. Requisitos funcionales

### 4.1 Usuarios y autenticación — EDT 4.2.1

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-01 | Iniciar sesión con usuario y contraseña, y cerrar sesión. | M | S1 |
| RF-02 | Restringir pantallas y acciones según el perfil (`ADMIN` / `OPERADOR`) definido en la matriz de permisos. | M | S1 |
| RF-03 | El administrador crea, edita, activa/desactiva usuarios y restablece contraseñas. Un usuario desactivado no puede iniciar sesión. | M | S1 |
| RF-04 | Cada usuario cambia su propia contraseña, confirmando la actual. | S | S1 |
| RF-05 | Mostrar el aviso de privacidad y tratamiento de datos (Ley 1581 de 2012) desde la pantalla de inicio de sesión y el pie de página. | M | S1 |

### 4.2 Catálogo: categorías, proveedores y productos — EDT 4.2.2

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-06 | Gestionar categorías (nombre único, activa/inactiva). | M | S1 |
| RF-07 | Gestionar proveedores (nombre, NIT o documento opcional, teléfono, contacto, activo). | M | S1 |
| RF-08 | Gestionar productos: código interno o de barras (texto, único), nombre, categoría, proveedor habitual, unidad de medida, stock mínimo, indicador **perecedero**, indicador **alta rotación**, precio de venta opcional, activo. Un producto con movimientos no se elimina: se desactiva (RN-07). | M | S2 |
| RF-09 | Buscar y filtrar productos por nombre, código y categoría, con resultados mientras se escribe o en una sola acción de búsqueda. | M | S2 |

### 4.3 Lotes — EDT 4.2.2

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-10 | Cada entrada crea un lote con: producto, código de lote opcional, fecha de vencimiento (obligatoria si el producto es perecedero), fecha de ingreso, cantidad inicial, cantidad actual y estado (`VIGENTE`, `AGOTADO`, `VENCIDO`, `DADO_DE_BAJA`). | M | S2 |
| RF-11 | Consultar los lotes de un producto en orden FEFO, mostrando fecha de vencimiento, días restantes, cantidad actual y estado, con señal visual para próximos a vencer y vencidos. | M | S2 |

### 4.4 Movimientos y existencias — EDT 4.2.3

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-12 | Registrar **entrada** (compra): producto, cantidad, fecha de vencimiento, código de lote opcional, proveedor, costo unitario opcional y observación. Crea el lote (RF-10) y actualiza existencias. | M | S2 |
| RF-13 | Registrar **salida por venta** indicando solo producto y cantidad: el sistema asigna la cantidad a los lotes vigentes según FEFO (RN-01), muestra qué lotes se afectarán antes de confirmar y rechaza la operación si no hay existencia suficiente (RN-02). | M | S3 |
| RF-14 | Registrar **baja** sobre un lote específico con motivo (`VENCIMIENTO`, `DAÑO`, `OTRO`), cantidad y observación obligatoria cuando el motivo es `OTRO`. | M | S3 |
| RF-15 | Calcular la existencia en tiempo real por lote y por producto (suma de lotes vigentes). | M | S2 |
| RF-16 | Consultar existencias: listado con buscador, existencia actual, stock mínimo y estado (normal, bajo mínimo, agotado), con acceso a los lotes del producto. | M | S3 |
| RF-17 | Consultar el historial de movimientos filtrando por rango de fechas, producto, tipo y usuario, con paginación. | S | S3 |
| RF-18 | El administrador registra ajustes de inventario (positivos o negativos) por conteo físico, con motivo obligatorio. Los movimientos no se editan ni se eliminan (RN-06). | C | S4 |

### 4.5 Alertas — EDT 4.2.4

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-19 | Panel de alertas de **stock**: productos activos con existencia ≤ stock mínimo, distinguiendo los agotados (existencia = 0). Los de alta rotación se muestran primero. | M | S3 |
| RF-20 | Panel de alertas de **vencimiento**: lotes con cantidad > 0 que vencen dentro del umbral configurado, y lotes vencidos que aún tienen existencia (pendientes de baja), ordenados por fecha de vencimiento. | M | S3 |
| RF-21 | El administrador configura el umbral de días de alerta de vencimiento (valor por defecto: 7 días) **[VALIDAR]**. | M | S3 |
| RF-22 | Una tarea programada diaria (00:05, hora de Colombia) cambia a `VENCIDO` los lotes vigentes cuya fecha de vencimiento ya pasó; esos lotes dejan de usarse para ventas (RN-03). | M | S3 |
| RF-23 | Mostrar el número de alertas activas en el menú de navegación y en el panel de inicio. | S | S3 |

### 4.6 Reportes e indicadores — EDT 4.2.5

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-24 | Reporte de existencias por producto y categoría; valorizado cuando existe costo unitario. | M | S4 |
| RF-25 | Reporte de lotes próximos a vencer en un rango de días elegido por el usuario. | M | S4 |
| RF-26 | Reporte de bajas por periodo y motivo (unidades y, si hay costo, valor). | M | S4 |
| RF-27 | Exportar a CSV los reportes RF-24, RF-25, RF-26 y RF-29. | S | S4 |
| RF-28 | Registrar automáticamente un **evento de agotamiento** cuando la existencia de un producto llega a 0 (fecha-hora de inicio) y cerrarlo cuando una entrada lo repone (fecha-hora de fin). | S | S3 |
| RF-29 | Reporte semanal de indicadores del piloto: PV (a partir de bajas por vencimiento) y AG (eventos de agotamiento de productos de alta rotación), con las fórmulas de la sección 7. | S | S4 |
| RF-32 | Registrar, desde la alerta de un producto agotado, cada solicitud de un cliente que no se pudo atender; se suma al evento de agotamiento abierto (RF-28), o lo abre si el producto no tenía uno, y es la condición para que el episodio cuente en AG. | S | S4 |

### 4.7 Inicio y carga inicial — EDT 4.2.1 / 5.2.1

| ID | Requisito | Prior. | Sprint |
|---|---|:-:|:-:|
| RF-30 | Panel de inicio con: número de alertas por tipo, productos bajo mínimo, lotes que vencen esta semana y últimos movimientos. En S1 se entrega una versión mínima (bienvenida y menú). | S | S1 / S4 |
| RF-31 | El administrador importa el inventario inicial desde una plantilla CSV (producto, cantidad, fecha de vencimiento, lote, costo), con validación fila por fila y reporte de errores antes de confirmar. Alternativa si no se alcanza: script SQL preparado por el equipo. | S | S4 |

---

## 5. Reglas de negocio

| ID | Regla |
|---|---|
| RN-01 | **FEFO.** Una venta descuenta primero del lote `VIGENTE` con fecha de vencimiento más próxima; los lotes sin fecha de vencimiento (no perecederos) se consumen después, por fecha de ingreso (FIFO). Si una venta abarca varios lotes, se crea un movimiento por cada lote afectado, con una referencia común. |
| RN-02 | Ninguna operación puede dejar existencia negativa en un lote ni en un producto. |
| RN-03 | Un lote `VENCIDO` no participa en ventas. Su existencia solo puede salir mediante baja con motivo `VENCIMIENTO`. |
| RN-04 | Alerta de stock: existencia del producto ≤ stock mínimo. Agotado: existencia = 0. Productos inactivos no generan alertas. |
| RN-05 | Alerta de vencimiento: lote con cantidad > 0 y `fecha_vencimiento − hoy ≤ umbral`. "Hoy" se calcula en zona `America/Bogota`. |
| RN-06 | Los movimientos son inmutables: no se editan ni se borran. Los errores se corrigen con un ajuste (RF-18) que referencia el movimiento original. |
| RN-07 | No se eliminan físicamente productos, categorías, proveedores ni usuarios con historial: se desactivan. |
| RN-08 | Todo movimiento registra usuario, fecha-hora y tipo: `ENTRADA`, `SALIDA_VENTA`, `BAJA_VENCIMIENTO`, `BAJA_DANO`, `BAJA_OTRO`, `AJUSTE_POSITIVO`, `AJUSTE_NEGATIVO`. |
| RN-09 | Un lote pasa a `AGOTADO` cuando su cantidad llega a 0 por ventas, y a `DADO_DE_BAJA` cuando llega a 0 por bajas. |

---

## 6. Requisitos no funcionales

| ID | Categoría | Requisito verificable | Origen |
|---|---|---|---|
| RNF-01 | Usabilidad | Un empleado registra una entrada o una venta completa en **menos de 1 minuto** sin ayuda. Interfaz en español, máximo una pantalla por operación. | Tabla 5.2 |
| RNF-02 | Rendimiento | El propietario obtiene la existencia de cualquier producto en **menos de 30 s** (tarea completa). El servidor responde las páginas habituales en < 2 s con 1.000 productos y 20.000 movimientos. | Tabla 5.2 |
| RNF-03 | Compatibilidad | Funciona en Chrome y Edge actuales en computador y en Android, desde 360 px de ancho (diseño adaptable con Bootstrap). | 5.4.1 |
| RNF-04 | Disponibilidad | Disponible por HTTPS durante las dos semanas del piloto, en el horario de la tienda; cada caída se registra en la bitácora de disponibilidad. | Tabla 5.2 |
| RNF-05 | Seguridad | Contraseñas con BCrypt; sesión que expira tras 30 min de inactividad; protección CSRF activa; autorización por perfil en servidor (no solo ocultando botones); HTTPS en producción; credenciales solo en variables de entorno. | 5.4, 6.1.4 |
| RNF-06 | Privacidad | Solo se almacenan datos personales de usuarios (nombre, usuario) y de contacto de proveedores; **no** datos de clientes. Los registros de log no contienen contraseñas ni datos personales. | 6.1.4, Ley 1581 |
| RNF-07 | Integridad | Cada caso de uso de movimiento es una transacción; control de concurrencia optimista en lotes; la cantidad actual de cada lote coincide con la suma de sus movimientos (verificado por prueba automatizada). | RN-02, RN-06 |
| RNF-08 | Mantenibilidad | Arquitectura por capas de `docs/ARQUITECTURA.md`; cobertura de pruebas ≥ 70 % en el paquete `service`; esquema versionado con Flyway. | 7.3.3 |
| RNF-09 | Portabilidad | La aplicación se empaqueta como imagen Docker y se configura con variables de entorno y perfiles `dev`/`prod`. | 6.1.1 |
| RNF-10 | Respaldo | Durante el piloto, copia diaria de la base de datos (`pg_dump`) conservada al menos 30 días; procedimiento de restauración probado una vez antes del piloto. | 5.3.1 |
| RNF-11 | Conectividad | Páginas livianas para datos móviles: sin frameworks SPA, recursos estáticos locales y minificados, peso inicial de página < 1 MB. | 6.1.1 (riesgo 3) |
| RNF-12 | Localización | Zona horaria `America/Bogota`; fechas `dd/mm/aaaa`; moneda COP sin decimales; separador de miles con punto. | — |
| RNF-13 | Restricción | Solo software libre o planes gratuitos, salvo el alojamiento con HTTPS presupuestado. | 5.4.4 |

---

## 7. Datos para la evaluación (piloto)

> **Importante para la validez del estudio:** el informe compara la línea base (medida con los formatos manuales del paquete 2.2.1) con el piloto. Las fórmulas del sistema deben ser **las mismas** que se usaron en esos formatos. Si difieren, se corrige el sistema, no el instrumento.

- **PV (%)** = unidades dadas de baja por vencimiento en el periodo ÷ (inventario inicial vendible + entradas del periodo) × 100, **solo para productos perecederos**, con un decimal. Es la fórmula del instrumento 2.2.1 (Tabla 7.1 del anteproyecto). El inventario vendible no incluye lotes ya vencidos el día en que empieza el periodo. El PV del periodo se calcula con los totales, no promediando semanas. Implementado en `ReporteService` desde el 04/12/2026.
- **AG** = episodios de agotamiento (RF-28) de productos de alta rotación que inician en el periodo **y tienen al menos una solicitud no atendida** (RF-32), ÷ semanas observadas (días ÷ 7). Implementado en `ReporteService` desde el 04/12/2026.
- **Cambio frente a la línea base:** Δ % = (línea base − piloto) ÷ línea base × 100, con un decimal; si la línea base es 0, se informa la diferencia absoluta.
- **Tiempo de consulta:** mediana de 15 mediciones con cronómetro (3 usuarios × 5 tareas estandarizadas). No lo calcula el sistema.
- Instrumento, línea base y efecto de las diferencias: [`documentacion-investigativa/`](documentacion-investigativa/README.md).

---

## 8. Fuera de alcance (no se implementa)

Facturación electrónica o integración con la DIAN o con un POS; aplicación móvil nativa; pasarelas de pago, ventas en línea o domicilios; notificaciones por SMS, WhatsApp o correo; pedidos automáticos a proveedores; módulo contable, financiero o de nómina; registro de clientes o fidelización; integración con hardware (lectores de código de barras, impresoras); uso en otros establecimientos; soporte posterior al semestre; API REST pública.

---

## 9. Pendientes por validar con el propietario (reunión del hito H3)

1. Umbral por defecto de alerta de vencimiento (propuesto: 7 días).
2. ¿El operador puede crear productos nuevos al recibir mercancía, o solo el administrador?
3. Unidades de medida que se venden a granel (kg, libra) → se admiten cantidades con 2 decimales.
4. Productos sin fecha de vencimiento (aseo, desechables): se tratan como no perecederos.
5. ~~Fórmula exacta de PV usada en la línea base.~~ Definida en el instrumento 2.2.1 (ver §7).
6. ~~Lista de productos de alta rotación (resultado del paquete 2.1.2).~~ 9 productos de clase A por volumen de salidas ([informe de línea base, §2.3](documentacion-investigativa/02-informe-de-linea-base.md#23-productos-de-alta-rotación-edt-212)).

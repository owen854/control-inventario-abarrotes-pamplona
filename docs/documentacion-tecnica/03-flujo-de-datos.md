# 3. Diagramas de flujo de datos

**Objetivo específico 1** (requisitos) y **2** (diseño) · **EDT 3.1.1, 3.2.1**
**Notación:** Gane y Sarson. Rectángulo con sombra = entidad externa; rectángulo redondeado con número = proceso; rectángulo abierto con código D = almacén de datos; flecha = flujo de datos.

---

## 3.1 Diagrama de contexto (nivel 0)

![Figura 3. Diagrama de contexto](diagramas/png/03-dfd-nivel-0.png)

*Figura 3. Diagrama de flujo de datos de nivel 0 (contexto). Elaboración propia.*

El sistema es un solo proceso (0) que intercambia datos con tres entidades externas:

| Entidad externa | Entrega al sistema | Recibe del sistema |
|---|---|---|
| Operador (empleado) | Credenciales; entradas, ventas y bajas; criterios de búsqueda y consulta | Existencias, lotes, alertas y reportes |
| Administrador (propietario) | Datos de usuarios y del catálogo; ajustes, umbral y carga inicial (CSV) | Reportes de bajas e indicadores PV/AG; archivos CSV y contraseñas temporales |
| Reloj del sistema | Fecha del día (tarea de las 00:05) | — |

El administrador también hace todo lo del operador; en el diagrama solo aparecen sus flujos propios.

## 3.2 Nivel 1

![Figura 4. DFD de nivel 1](diagramas/png/04-dfd-nivel-1.png)

*Figura 4. Diagrama de flujo de datos de nivel 1. Elaboración propia.*

### Procesos

| N.º | Proceso | Entradas | Salidas | Almacenes | Requisitos |
|---|---|---|---|---|---|
| 1.0 | Autenticar y gestionar usuarios | Credenciales; datos de usuarios | Acceso según el perfil; contraseña temporal | D1 | RF-01 a RF-04 |
| 2.0 | Gestionar el catálogo | Datos de categorías, proveedores y productos | Listado del catálogo | D2 | RF-06 a RF-09 |
| 3.0 | Registrar movimientos | Entradas, ventas, bajas, ajustes y filas de la carga inicial | Lotes afectados (plan FEFO); vista previa de la carga | D2, D3, D4, D5 | RF-10, RF-12 a RF-14, RF-18, RF-28, RF-31 |
| 4.0 | Consultar existencias, productos, lotes e historial | Búsqueda y filtros | Existencias, lotes e historial | D2, D3, D4 | RF-09, RF-11, RF-15 a RF-17 |
| 5.0 | Generar alertas de stock y de vencimiento | Consulta de alertas; umbral de días | Alertas y contador del menú | D2, D3, D6 | RF-19 a RF-21, RF-23, RF-30 |
| 6.0 | Generar reportes e indicadores PV y AG | Tipo de reporte, rango, periodo y línea base | Reportes en pantalla y CSV | D2, D3, D4, D5 | RF-24 a RF-27, RF-29 |
| 7.0 | Marcar lotes vencidos | Fecha del día | Estado `VENCIDO` en los lotes | D3 | RF-22 |

### Almacenes de datos

| Código | Almacén | Tablas | Quién escribe |
|---|---|---|---|
| D1 | Usuarios | `usuario` | 1.0 |
| D2 | Catálogo | `categoria`, `proveedor`, `producto` | 2.0 |
| D3 | Lotes | `lote` | 3.0 (por los disparadores) y 7.0 |
| D4 | Movimientos | `movimiento` (solo inserción) | 3.0 |
| D5 | Eventos de agotamiento | `evento_agotamiento` | 3.0 (por el disparador `tg_lote_evento_agotamiento`) |
| D6 | Parámetros del sistema | `parametro_sistema` | 5.0 (el administrador cambia el umbral) |

Reglas que se ven en el diagrama:

- Ningún proceso de consulta (4.0, 5.0, 6.0) escribe en los almacenes.
- La existencia de un lote (D3) solo cambia cuando 3.0 registra un movimiento (D4) o cuando 7.0 lo marca vencido. Los movimientos no se modifican ni se borran (RN-06).
- Las entidades y los almacenes que aparecen más de una vez llevan una raya en la esquina o junto al código, como indica la notación de Gane y Sarson.

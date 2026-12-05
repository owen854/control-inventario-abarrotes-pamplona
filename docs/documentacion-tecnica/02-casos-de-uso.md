# 2. Casos de uso

**Objetivo específico 1** (segunda parte: requisitos) · **EDT 3.1.1** · Complementa `docs/REQUISITOS.md`, que es la fuente de verdad de los RF, RNF y RN.

---

## 2.1 Actores del sistema

| Actor | Perfil | Descripción |
|---|---|---|
| Operador (empleado) | `OPERADOR` | Registra entradas, ventas y bajas; consulta productos, existencias, lotes, historial, alertas y los reportes de existencias y próximos a vencer. |
| Administrador (propietario) | `ADMIN` | Hereda todo lo del operador. Además administra usuarios, catálogo, configuración, ajustes, carga inicial y los reportes de bajas e indicadores. |
| Reloj del sistema | — | Dispara la tarea diaria de las 00:05 (hora de Colombia) que marca los lotes vencidos. |

## 2.2 Diagrama

![Figura 2. Diagrama de casos de uso](diagramas/png/02-casos-de-uso.png)

*Figura 2. Diagrama de casos de uso del sistema web. Elaboración propia.*

Relaciones:

- **Generalización:** el administrador hereda todos los casos de uso del operador.
- **«include»:** *Registrar venta* siempre incluye *Asignar lotes por FEFO* (RN-01).
- **«extend»:** *Exportar a CSV* extiende los reportes; *Registrar ajuste* extiende *Consultar historial* en el punto «corregir un movimiento» (botón *Corregir*, RN-06); *Registrar solicitud no atendida* extiende *Consultar alertas* cuando un producto está agotado (botón *Un cliente lo pidió*, RF-32).
- La restricción por perfil (RF-02) y el registro automático de agotamientos (RF-28) no son casos de uso propios: aplican a todos los casos de uso y a cada movimiento.

## 2.3 Lista de casos de uso

| ID | Caso de uso | Actor | Requisitos | Sprint |
|---|---|---|---|---|
| CU-01 | Iniciar y cerrar sesión | Operador | RF-01, RF-05 | S1 |
| CU-02 | Cambiar su contraseña | Operador | RF-04 | S1 |
| CU-03 | Registrar entrada de mercancía | Operador | RF-10, RF-12 | S2 |
| CU-04 | Registrar venta | Operador | RF-13 | S3 |
| CU-05 | Registrar baja | Operador | RF-14 | S3 |
| CU-06 | Consultar existencias y lotes | Operador | RF-11, RF-15, RF-16 | S2–S3 |
| CU-07 | Consultar productos | Operador | RF-09 | S2 |
| CU-08 | Consultar historial de movimientos | Operador | RF-17 | S3 |
| CU-09 | Consultar alertas | Operador | RF-19, RF-20, RF-23, RF-30 | S3–S4 |
| CU-10 | Ver reportes de existencias y próximos a vencer | Operador | RF-24, RF-25 | S4 |
| CU-11 | Gestionar usuarios | Administrador | RF-03 | S1 |
| CU-12 | Gestionar categorías y proveedores | Administrador | RF-06, RF-07 | S1 |
| CU-13 | Crear y editar productos | Administrador | RF-08 | S2 |
| CU-14 | Configurar el umbral de alertas | Administrador | RF-21 | S3 |
| CU-15 | Realizar la carga inicial | Administrador | RF-31 | S4 |
| CU-16 | Registrar ajuste de inventario | Administrador | RF-18 | S4 |
| CU-17 | Ver reportes de bajas e indicadores | Administrador | RF-26, RF-29 | S4 |
| CU-18 | Marcar lotes vencidos | Reloj del sistema | RF-22 | S3 |
| CU-19 | Asignar lotes por FEFO | (incluido) | RN-01 | S3 |
| CU-20 | Exportar a CSV | (extensión) | RF-27 | S4 |
| CU-21 | Registrar solicitud no atendida | Operador (extensión de CU-09) | RF-32 | S4 |

## 2.4 Especificación de los casos de uso principales

### CU-03 Registrar entrada de mercancía

| Campo | Contenido |
|---|---|
| Actor | Operador (o administrador) |
| Precondiciones | Sesión iniciada. El producto existe y está activo. |
| Flujo básico | 1. Abre *Registrar entrada*. 2. Busca el producto. 3. Escribe cantidad, fecha de vencimiento, código de lote (opcional), proveedor y costo unitario (opcional). 4. Guarda. 5. El sistema crea el lote en estado `VIGENTE`, registra el movimiento `ENTRADA` y muestra la confirmación con el lote creado. |
| Flujos alternos | 3a. Producto perecedero sin fecha de vencimiento, fecha anterior a hoy, cantidad no positiva o proveedor inactivo: el sistema muestra el error junto a cada campo y no guarda nada. |
| Postcondiciones | La existencia del producto aumenta. Si el producto estaba agotado, se cierra su evento de agotamiento (RF-28). |

### CU-04 Registrar venta

| Campo | Contenido |
|---|---|
| Actor | Operador (o administrador) |
| Precondiciones | Sesión iniciada. |
| Flujo básico | 1. Abre *Registrar venta*. 2. Busca el producto y escribe la cantidad. 3. El sistema arma el plan FEFO (CU-19) y muestra qué lotes se descuentan. 4. El operador confirma. 5. El sistema vuelve a planificar con los lotes bloqueados, registra un `SALIDA_VENTA` por lote con una referencia común y muestra la venta registrada. |
| Flujos alternos | 3a. La existencia vendible no alcanza: muestra cuánto falta y no permite confirmar. 5a. Otra venta se llevó la existencia entre la vista previa y la confirmación: rechaza la venta con un mensaje y no descuenta nada. |
| Postcondiciones | Los lotes que llegan a 0 pasan a `AGOTADO`. Si el producto queda sin existencia vigente, se abre un evento de agotamiento (RF-28). |
| Reglas | RN-01 (FEFO; los lotes sin fecha salen al final), RN-02 (nunca existencia negativa), RN-03 (los lotes vencidos no se venden aunque la tarea diaria no haya corrido). |

### CU-05 Registrar baja

| Campo | Contenido |
|---|---|
| Actor | Operador (o administrador) |
| Precondiciones | Sesión iniciada. El lote tiene existencia. |
| Flujo básico | 1. Abre *Registrar baja* (o llega desde una alerta de lote vencido, con el formulario diligenciado). 2. Elige producto y lote. 3. Elige el motivo (`VENCIMIENTO`, `DAÑO`, `OTRO`), la cantidad y la observación. 4. Guarda. 5. El sistema registra el movimiento de baja. |
| Flujos alternos | 3a. Lote vencido con un motivo distinto a vencimiento: se rechaza (RN-03). 3b. Motivo `OTRO` sin observación: se pide la observación. 3c. Cantidad mayor que la existencia del lote: se rechaza. |
| Postcondiciones | Si el lote llega a 0 queda `DADO_DE_BAJA` (RN-09). La baja alimenta el reporte de bajas y el indicador PV. |

### CU-16 Registrar ajuste de inventario

| Campo | Contenido |
|---|---|
| Actor | Administrador |
| Precondiciones | Sesión de administrador. |
| Flujo básico | 1. Abre *Ajustes de inventario* (o *Corregir* desde el historial). 2. Elige producto y lote. 3. Escribe la cantidad contada y el motivo. 4. Guarda. 5. El sistema registra un `AJUSTE_POSITIVO` o `AJUSTE_NEGATIVO` por la diferencia; si viene de *Corregir*, guarda el movimiento de origen. |
| Flujos alternos | 4a. La existencia del lote cambió desde que se abrió el formulario: no registra nada y pide revisar el conteo. 4b. Lote vencido con faltante: se indica que debe salir por baja por vencimiento. 4c. Un operador intenta registrar un ajuste: la base de datos lo rechaza aunque se salte la pantalla. |
| Postcondiciones | Los movimientos originales no se modifican (RN-06). |

### CU-18 Marcar lotes vencidos

| Campo | Contenido |
|---|---|
| Actor | Reloj del sistema |
| Disparo | Todos los días a las 00:05 (America/Bogota) y al arrancar la aplicación. |
| Flujo básico | 1. La tarea programada llama a la función `marcar_lotes_vencidos(hoy)`. 2. Los lotes `VIGENTE` con fecha de vencimiento anterior a hoy pasan a `VENCIDO`. |
| Postcondiciones | Los lotes vencidos aparecen como pendientes de baja en las alertas y solo pueden salir por baja por vencimiento. |

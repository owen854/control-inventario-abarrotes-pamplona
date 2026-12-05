# 1. Caracterización del proceso actual y diagrama BPMN

**Objetivo específico 1** (primera parte) · **EDT 2.1.1** Caracterización y modelado BPMN del proceso de inventario · **Responsable:** Cristian Camargo
**Criterio de aceptación (Tabla 5.2):** el diagrama representa las actividades y actores identificados en el proceso y lo revisa el usuario clave. **Evidencia:** diagrama BPMN y registro de revisión (§1.9).

> **Estado: versión preliminar para revisar con el propietario.** Se construyó con la descripción del problema del anteproyecto y con lo que el equipo conoce de la tienda. Los puntos que no se han confirmado están en §1.8. Este documento describe *cómo se trabaja hoy*; no contiene datos de la línea base (PV, AG, TC), que pertenecen a la parte investigativa.

---

## 1.1 Proceso caracterizado

| Aspecto | Descripción |
|---|---|
| Proceso | Control de existencias y vencimientos de la tienda |
| Inicio | El propietario decide qué pedir, o un cliente pide un producto, o llega el día de revisar vencimientos |
| Fin | La mercancía queda registrada, la venta se realiza o se pierde, o los vencidos se retiran |
| Registros que se usan hoy | Cuaderno de entradas y bajas; hoja de cálculo que se actualiza a mano y suele estar desactualizada |
| Lugares | Estantes (zona de venta) y bodega |

El proceso tiene tres subprocesos que el diagrama muestra en el mismo modelo:

- **A. Abastecimiento:** revisar qué falta, pedir al proveedor, recibir, ubicar y anotar la mercancía.
- **B. Venta:** atender al cliente con lo que hay en los estantes.
- **C. Control de vencimientos:** revisar fechas, retirar lo vencido y poner adelante lo que vence pronto.

## 1.2 Actores

| Actor | Tipo | Qué hace en el proceso |
|---|---|---|
| Propietario | Interno (carril *Propietario*) | Decide los pedidos, consulta el cuaderno y la hoja de cálculo, revisa vencimientos, anota bajas y pasa las entradas a la hoja de cálculo. Es el usuario clave del proyecto. |
| Empleados (2) | Interno (carril *Empleado*) | Reciben y ubican la mercancía, anotan las entradas en el cuaderno y atienden a los clientes. |
| Proveedor | Externo (pool de caja negra) | Recibe el pedido y entrega la mercancía con su factura. |
| Cliente | Externo (pool de caja negra) | Pide un producto y recibe la respuesta. |

## 1.3 Actividades

**A. Abastecimiento**

| N.º | Actividad | Responsable | Registro que usa o produce |
|---|---|---|---|
| A1 | Revisar estantes y bodega | Propietario | Ninguno: se mira físicamente |
| A2 | Consultar cuaderno y hoja de cálculo | Propietario | Cuaderno y hoja de cálculo |
| A3 | Decidir si hay productos por reponer | Propietario | — |
| A4 | Hacer el pedido al proveedor | Propietario | Pedido (verbal o por teléfono) |
| A5 | Recibir y verificar la mercancía | Empleado | Factura del proveedor |
| A6 | Ubicar la mercancía en estantes y bodega | Empleado | — |
| A7 | Anotar la entrada en el cuaderno | Empleado | Cuaderno (sin lote ni fecha de vencimiento) |
| A8 | Pasar las entradas a la hoja de cálculo | Propietario | Hoja de cálculo |

**B. Venta**

| N.º | Actividad | Responsable | Registro que usa o produce |
|---|---|---|---|
| B1 | Buscar el producto en los estantes | Empleado | Ninguno |
| B2 | Entregar el producto y cobrar | Empleado | Ninguno de inventario |
| B3 | Informar que no hay el producto | Empleado | Ninguno: la venta perdida no queda registrada |

**C. Control de vencimientos**

| N.º | Actividad | Responsable | Registro que usa o produce |
|---|---|---|---|
| C1 | Revisar fechas de vencimiento producto por producto | Propietario | Ninguno: revisión visual |
| C2 | Retirar y desechar los vencidos | Propietario | — |
| C3 | Anotar la baja en el cuaderno | Propietario | Cuaderno |
| C4 | Ubicar al frente los próximos a vencer | Propietario | — |

## 1.4 Dificultades identificadas

| ID | Dificultad | Dónde aparece en el BPMN | Consecuencia |
|---|---|---|---|
| D-01 | Consultar una existencia obliga a ir al estante o a la bodega | A1, B1 | Tiempo perdido y respuestas tardías a clientes y proveedores |
| D-02 | Los registros manuales no coinciden con lo que hay en estantes y bodega | A2, A8 | Decisiones de compra sin información confiable |
| D-03 | Las entradas no registran el lote ni la fecha de vencimiento | A7 | No se sabe qué unidades vencen primero |
| D-04 | La revisión de vencimientos es manual y algunos vencidos pasan desapercibidos | C1 | Mercancía que se vence sin gestión y pérdidas por baja |
| D-05 | El agotamiento no se registra | B3 | No queda evidencia de la demanda no atendida de productos de alta rotación |

En el diagrama, cada dificultad es una anotación de texto unida con una asociación a la actividad donde ocurre.

## 1.5 Necesidades operativas y de información

Estas necesidades son el puente entre la caracterización y los requisitos (segunda parte del objetivo 1, `docs/REQUISITOS.md`).

| ID | Necesidad | Dificultad | Requisitos que la atienden |
|---|---|---|---|
| N-01 | Saber la existencia de un producto sin ir al estante, en pocos segundos | D-01 | RF-09, RF-15, RF-16, RNF-02 |
| N-02 | Que la existencia se actualice en el momento de cada entrada, venta o baja | D-02 | RF-12 a RF-15, RNF-07 |
| N-03 | Registrar el lote y la fecha de vencimiento al recibir la mercancía | D-03 | RF-10, RF-12 |
| N-04 | Vender primero lo que vence antes | D-03, D-04 | RF-11, RF-13 (FEFO, RN-01) |
| N-05 | Saber con anticipación qué vence pronto y qué ya venció | D-04 | RF-20, RF-21, RF-22, RF-25 |
| N-06 | Saber qué productos están bajo el mínimo o agotados | D-02, D-05 | RF-19, RF-23, RF-30 |
| N-07 | Dejar evidencia de las bajas y de los agotamientos | D-04, D-05 | RF-14, RF-26, RF-28, RF-29 |
| N-08 | Que cada persona entre con su usuario y solo haga lo que le corresponde | — | RF-01 a RF-04, RNF-05 |

## 1.6 Diagrama BPMN del proceso actual

![Figura 1. Proceso actual de control de inventarios y vencimientos (BPMN 2.0)](diagramas/png/01-bpmn-proceso-actual.png)

*Figura 1. Proceso actual de control de inventarios y vencimientos de la tienda (AS-IS). Elaboración propia.*

Elementos BPMN 2.0 usados:

| Elemento | Uso en el diagrama |
|---|---|
| Pool y carriles | Pool *Tienda de abarrotes* con los carriles *Propietario* y *Empleado*; pools de caja negra *Proveedor* y *Cliente* |
| Evento de inicio de temporizador | *Día de pedido* (subproceso A) y *Revisión semanal* (subproceso C) |
| Evento de inicio de mensaje | *El cliente pide un producto* (subproceso B) |
| Evento intermedio de mensaje | *Llega la mercancía*: el flujo espera la entrega del proveedor |
| Compuerta exclusiva (XOR) | *¿Hay productos por reponer?*, *¿Hay existencia?*, *¿Qué se encontró?* y su compuerta de unión |
| Flujo de mensajes | *Pedido*, *Mercancía y factura*, *Solicitud* y *No hay el producto* |
| Eventos de fin | *Sin pedido*, *Mercancía registrada*, *Venta realizada*, *Venta perdida*, *Revisión terminada* |
| Anotaciones de texto | Las dificultades D-01 a D-05 |

Archivos:

| Archivo | Para qué sirve |
|---|---|
| [`diagramas/proceso-actual.bpmn`](diagramas/proceso-actual.bpmn) | BPMN 2.0 (XML con información gráfica) para abrir y editar en Bizagi Modeler |
| [`diagramas/png/01-bpmn-proceso-actual.png`](diagramas/png/01-bpmn-proceso-actual.png) | Imagen para el documento del trabajo de grado |
| [`diagramas/svg/01-bpmn-proceso-actual.svg`](diagramas/svg/01-bpmn-proceso-actual.svg) | Imagen vectorial |

## 1.7 Abrir el diagrama en Bizagi Modeler

El paquete 2.1.1 pide el diagrama «elaborado en Bizagi». Bizagi Modeler es gratuito e importa archivos BPMN 2.0 con su información gráfica.

1. Instalar Bizagi Modeler desde la página oficial de Bizagi.
2. En Bizagi Modeler, usar la opción de importación de BPMN (en las versiones recientes está en el menú de archivo, en *Importar* / *Exportar*) y elegir `docs/documentacion-tecnica/diagramas/proceso-actual.bpmn`. Ayuda oficial: [Importar un diagrama desde BPMN](https://help.bizagi.com/platform/en/import_diagram_from_bpmn.htm).
3. Revisar que aparezcan los tres pools, los dos carriles, las cinco anotaciones y los cuatro flujos de mensajes. Si algún texto queda montado, moverlo con el mouse; la lógica del proceso no cambia.
4. Guardar el modelo como `docs/documentacion-tecnica/diagramas/proceso-actual.bpm`.
5. Exportar la imagen desde Bizagi (*Exportar* → imagen) si el documento del trabajo de grado debe mostrar el diagrama con el aspecto de Bizagi.
6. Después de la revisión con el propietario (§1.9), hacer los cambios en Bizagi y volver a exportar.

Si se prefiere mantener el diagrama desde el script, se corrigen las listas `NODOS`, `FLUJOS`, `MENSAJES` y `ANOTACIONES` de `generar_diagramas.py` y se vuelve a ejecutar: el script regenera la imagen y el `.bpmn` con las mismas posiciones.

## 1.8 Supuestos por confirmar con el propietario

- [ ] Los pedidos se hacen en un día fijo (se modeló con un evento de temporizador *Día de pedido*). ¿Cada cuánto?
- [ ] La revisión de vencimientos es semanal y la hace el propietario.
- [ ] Las ventas no se anotan una por una; solo se anotan entradas y bajas.
- [ ] Quien pasa las entradas del cuaderno a la hoja de cálculo es el propietario.
- [ ] Los vencidos se desechan. ¿Algún proveedor los recibe en devolución o cambio?
- [ ] Lo que se pone al frente son los productos próximos a vencer. ¿Se hace algo más (descuento, aviso al proveedor)?
- [ ] ¿El propietario también atiende ventas? Si es así, el carril *Empleado* se llama *Atención en mostrador*.
- [ ] ¿Falta alguna actividad o algún registro (por ejemplo, un cuaderno de fiados que afecte el inventario)?

## 1.9 Registro de revisión

| Fecha | Revisó | Observaciones | Cambios hechos | Aprobación |
|---|---|---|---|---|
| | Propietario | | | ☐ Aprobado ☐ Con cambios |
| | | | | |

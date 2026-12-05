# 2. Informe de línea base

**EDT:** 2.1.2 Productos de alta rotación y 2.2.2 Informe de línea base
**Objetivo específico 1:** caracterizar el proceso actual y establecer la línea base de los indicadores definidos.
**Periodo de medición:** del lunes 21/09/2026 al domingo 04/10/2026 (semanas 3 y 4 del cronograma, hito H2), 14 días consecutivos.
**Instrumento:** formatos F-01 a F-04 del [documento 1](01-instrumentos-de-medicion.md).

---

## 2.1 Declaración de datos sintéticos

**Todos los datos de este informe son sintéticos.** El proyecto es un caso hipotético: no se midió en una tienda real. Los registros los produce un programa que simula el proceso actual de la tienda, el que describe la [caracterización y el diagrama BPMN](../documentacion-tecnica/01-caracterizacion-del-proceso.md). Por eso:

- Los valores sirven para mostrar el método de medición y dejar listo el análisis comparativo del objetivo 4. No describen ninguna tienda real.
- Cualquier persona puede reproducirlos: el programa usa una semilla fija y produce siempre los mismos datos.
- En el documento del trabajo de grado, cada tabla y figura que use estos datos debe llevar la fuente «Datos sintéticos generados para el estudio (elaboración propia)».

## 2.2 Cómo se generaron los datos

El programa [`linea-base/generar_linea_base.py`](linea-base/generar_linea_base.py) usa solo la biblioteca estándar de Python. Simula la tienda hora por hora y diligencia los formatos F-01 a F-04 como lo haría el equipo en la tienda. Después calcula los indicadores con las fórmulas de la Tabla 7.1 del anteproyecto.

```powershell
python docs/documentacion-investigativa/linea-base/generar_linea_base.py
```

**Modelo del proceso actual.** Cada parámetro representa una dificultad de la caracterización (D-01 a D-05):

| Parámetro | Valor | Qué representa |
|---|---|---|
| Semilla | 20260921 | Fecha de inicio de la medición; fija los números aleatorios |
| Calentamiento | 14 días simulados antes del 21/09 | Que las existencias del primer día sean realistas |
| Catálogo | Los 19 productos activos de los datos de demostración del sistema, 12 de ellos perecederos | Mismo catálogo en la línea base y en el piloto |
| Demanda | Llegadas de Poisson por hora, de 7:00 a 21:00. Factor por día, de 0,90 el lunes a 1,30 el sábado. Variación de un día a otro (lognormal, σ = 0,3) | Ventas de mostrador |
| Entregas | Lácteos: lunes, miércoles y viernes. Huevos: martes y sábado. Pan: lunes a sábado. Abarrotes: sábado. Bebidas: martes y viernes. Plaza de mercado: miércoles y sábado | Calendario de proveedores |
| Frescura al llegar | Del 50 % al 90 % de la vida útil | Lotes que llegan con distinta fecha |
| Pedido | Lo que se cree que se vende hasta la próxima entrega × 1,6, menos la existencia percibida. La existencia percibida es la real × un factor entre 0,5 y 1,5. El 15 % de las veces un producto no se revisa | D-02: registros que no coinciden y sin alerta de mínimos |
| Venta sin FEFO | El 80 % de las veces sale el lote que llegó de último | D-03: sin lote ni fecha de vencimiento registrados |
| Revisión de vencidos | Cada noche para los productos con vida útil de 8 días o menos (encuentra el 60 % de lo vencido). Los sábados para todos (encuentra el 85 %) | D-04: revisión manual en la que algunos vencidos pasan desapercibidos |
| Agotamiento | Un producto queda sin unidades vendibles. Cada cliente que lo pide en ese lapso es una solicitud no atendida | D-05 |
| Cronometraje | Mediana por tarea de 35 a 115 s. Factor por usuario de 0,85 a 1,15. Dispersión lognormal de 0,3. El 70 % acierta a la primera | D-01: hay que ir al estante, a la bodega o al cuaderno |

Los parámetros se calibraron para que los resultados queden en rangos plausibles para una tienda de barrio: pérdidas de perecederos de un dígito, algunos agotamientos de productos básicos por semana y consultas de uno a dos minutos. No vienen de una medición.

**Salidas del programa:**

| Archivo | Contenido |
|---|---|
| [`datos/F01_registro_de_inventario.csv`](linea-base/datos/F01_registro_de_inventario.csv) | 266 filas (19 productos × 14 días) |
| [`datos/F02_bajas_por_vencimiento.csv`](linea-base/datos/F02_bajas_por_vencimiento.csv) | 13 retiros de mercancía vencida |
| [`datos/F03_bitacora_de_agotamientos.csv`](linea-base/datos/F03_bitacora_de_agotamientos.csv) | 13 episodios de existencia en cero, de todos los productos |
| [`datos/F04_cronometraje_de_consultas.csv`](linea-base/datos/F04_cronometraje_de_consultas.csv) | 15 mediciones (3 usuarios × 5 tareas) |
| [`datos/clasificacion_alta_rotacion.csv`](linea-base/datos/clasificacion_alta_rotacion.csv) | Clasificación por volumen de salidas |
| [`datos/indicadores_linea_base.csv`](linea-base/datos/indicadores_linea_base.csv) | PV y AG por semana y de los 14 días |
| [`datos/tiempo_de_consulta_resumen.csv`](linea-base/datos/tiempo_de_consulta_resumen.csv) | Estadísticos de TC |
| [`datos/indicadores_con_la_formula_anterior_del_sistema.csv`](linea-base/datos/indicadores_con_la_formula_anterior_del_sistema.csv) | PV y AG como los calculaba el sistema antes de alinearlo con el instrumento (sección 2.9) |
| [`figuras/png`](linea-base/figuras/png) y [`figuras/svg`](linea-base/figuras/svg) | Figuras LB-01 a LB-04 |

Los CSV usan punto y coma y coma decimal, como los que exporta el sistema, y se abren directamente en Excel.

---

## 2.3 Productos de alta rotación (EDT 2.1.2)

**Criterio.** Como pide el anteproyecto (numeral 7.1.3), los productos se ordenan de mayor a menor volumen de salidas de los 14 días, medido en unidad de venta. Son de alta rotación los de la clase A: los que juntos suman hasta el 80 % del volumen (criterio de Pareto). Si dos productos tienen el mismo volumen, quedan en la misma clase. La clase B llega hasta el 95 % y la C es el resto.

![Figura LB-01. Clasificación de productos por volumen de salidas](linea-base/figuras/png/LB-01-clasificacion-alta-rotacion.png)

*Figura LB-01. Clasificación de los 19 productos por volumen de salidas en la línea base. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

| Pos. | Producto | Salidas (14 días) | Participación | Acumulado | Clase |
|---|---|---|---|---|---|
| 1 | Leche entera 1 L | 388 und | 25,6 % | 25,6 % | A |
| 2 | Arroz blanco | 203 kg | 13,4 % | 39,0 % | A |
| 3 | Pan tajado 500 g | 162 und | 10,7 % | 49,7 % | A |
| 4 | Gaseosa cola 1,5 L | 127 und | 8,4 % | 58,0 % | A |
| 5 | Huevos AA x 30 | 80 und | 5,3 % | 63,3 % | A |
| 6 | Tomate chonto | 74 lb | 4,9 % | 68,2 % | A |
| 7 | Agua sin gas 600 ml | 62 und | 4,1 % | 72,3 % | A |
| 8 | Arepas de maíz x 10 | 60 und | 4,0 % | 76,3 % | A |
| 9 | Azúcar | 60 kg | 4,0 % | 80,2 % | A (empate con el 8) |
| 10–13 | Panela, cebolla cabezona, fríjol bola roja, queso campesino | 196 | 12,9 % | 93,1 % | B |
| 14–19 | Yogur, aceite, jabón, papel higiénico, café, salchichón | 104 | 6,9 % | 100,0 % | C |

**Resultado:** 9 productos de alta rotación, que concentran el 80,2 % de las salidas (1.216 de 1.516 unidades de venta). El listado y el criterio se mantienen iguales en el piloto, como exige el anteproyecto.

**En el sistema:** antes del piloto, el administrador marca «Alta rotación» en estos 9 productos (Productos → Editar) y la desmarca en los demás. Los datos de demostración del entorno local marcan solo 5 productos, porque se hicieron antes de esta clasificación. Sirven para probar la aplicación, no para el estudio.

---

## 2.4 PV: porcentaje de unidades perdidas por vencimiento

**Fórmula (Tabla 7.1):** PV = unidades dadas de baja por vencimiento ÷ (inventario inicial vendible + entradas del periodo) × 100. Solo cuentan los 12 productos perecederos. Se redondea a un decimal.

| Periodo | Vendible al iniciar | Entradas | Disponibles | Dadas de baja | PV |
|---|---|---|---|---|---|
| Semana 1 (21/09 a 27/09) | 130 | 622 | 752 | 47 | 6,3 % |
| Semana 2 (28/09 a 04/10) | 165 | 576 | 741 | 17 | 2,3 % |
| **Línea base (14 días)** | **130** | **1.198** | **1.328** | **64** | **4,8 %** |

El valor de los 14 días no es el promedio de las dos semanas. Toma el inventario vendible del primer día y todas las entradas del periodo, como define la Tabla 7.1.

![Figura LB-02. Unidades dadas de baja por vencimiento por producto y semana](linea-base/figuras/png/LB-02-bajas-por-vencimiento.png)

*Figura LB-02. Unidades dadas de baja por vencimiento, por producto y semana. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

| Producto | Semana 1 | Semana 2 | Total | Valor a precio de venta |
|---|---|---|---|---|
| Leche entera 1 L | 24 | 0 | 24 | $100.800 |
| Salchichón 450 g | 14 | 0 | 14 | $124.600 |
| Arepas de maíz x 10 | 1 | 5 | 6 | $27.000 |
| Pan tajado 500 g | 0 | 6 | 6 | $31.200 |
| Tomate chonto (lb) | 5 | 0 | 5 | $12.500 |
| Cebolla cabezona (lb) | 0 | 4 | 4 | $8.000 |
| Huevos AA x 30 | 3 | 0 | 3 | $49.500 |
| Yogur de fresa 1 L | 0 | 2 | 2 | $15.000 |
| **Total** | **47** | **17** | **64** | **$368.600** |

El valor usa el precio de venta de los datos de demostración, no el costo de compra. Es una referencia y no una pérdida económica demostrada (anteproyecto, numeral de viabilidad económica).

**Lo que muestran los registros:**

- La semana 1 concentra las pérdidas por dos lotes grandes. Uno es de 20 litros de leche que venció el 20/09 y se retiró el 23/09. El otro es de 14 salchichones, un pedido grande para un producto que se vende poco.
- La mitad de las unidades (32 de 64) se encontró en la revisión diaria y la otra mitad en la del sábado. Los productos vencidos pasaron una mediana de 2 días en el estante antes de retirarse. Dos lotes de huevos vencieron el 19/09, justo después de la revisión de ese sábado, y siguieron en el estante 7 días hasta la revisión siguiente (D-04).
- Ningún registro de F-02 tiene número de lote, porque hoy no existe (D-03).

---

## 2.5 AG: agotamientos de productos de alta rotación

**Fórmula (Tabla 7.1):** AG = episodios de agotamiento con al menos una solicitud no atendida, de los productos de alta rotación ÷ semanas observadas. Un episodio empieza cuando el producto llega a cero unidades vendibles y termina cuando se repone.

| Periodo | Episodios que cuentan | Solicitudes no atendidas | AG |
|---|---|---|---|
| Semana 1 | 5 | 43 | 5 |
| Semana 2 | 1 | 1 | 1 |
| **Línea base (14 días)** | **6** | **44** | **3,0 episodios por semana** |

![Figura LB-03. Agotamientos de los productos de alta rotación](linea-base/figuras/png/LB-03-agotamientos-alta-rotacion.png)

*Figura LB-03. Episodios de agotamiento de los 9 productos de alta rotación durante los 14 días. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

| Producto | Inicio | Reposición | Duración | Solicitudes no atendidas |
|---|---|---|---|---|
| Huevos AA x 30 | lu 21/09 11:54 | ma 22/09 07:00 | 19,1 h | 2 |
| Pan tajado 500 g | mi 23/09 17:10 | ju 24/09 07:00 | 13,8 h | 5 |
| Pan tajado 500 g | ju 24/09 18:08 | vi 25/09 07:00 | 12,9 h | 3 |
| Tomate chonto | vi 25/09 17:12 | mi 30/09 07:00 | 109,8 h | 30 |
| Arepas de maíz x 10 | do 27/09 17:38 | lu 28/09 07:00 | 13,4 h | 3 |
| Arepas de maíz x 10 | do 04/10 14:13 | después del 04/10 | (abierto) | 1 |

**Lo que muestran los registros:**

- El 24/09 las arepas también llegaron a cero, pero nadie las pidió antes de la reposición. Por la regla de la Tabla 7.1 ese episodio no cuenta (barra gris en la figura).
- La mediana de duración de los episodios cerrados es de 13,8 horas: el producto se acaba en la tarde y se repone con el pedido del día siguiente. El episodio del tomate duró casi cinco días y dejó 30 solicitudes sin atender: el sábado 26/09 no se hizo la compra en la plaza y la siguiente fue el miércoles. Es el caso típico de un pedido sin alerta de mínimos (D-02, D-05).
- Los productos que no son de alta rotación tuvieron otros 6 episodios, con 11 solicitudes no atendidas. No entran en AG.

---

## 2.6 TC: tiempo de consulta de existencias

**Definición (Tabla 7.1):** tiempo desde el inicio de una tarea estandarizada de consulta hasta obtener la cantidad correcta disponible. El indicador es la mediana de las 15 mediciones de la fase (protocolo F-04).

| Estadístico | Valor |
|---|---|
| Mediciones | 15 (3 usuarios × 5 tareas) |
| **Mediana (TC)** | **86 s** |
| Cuartiles (Q1 a Q3) | 52,5 a 119,5 s |
| Mínimo y máximo | 37 y 243 s |
| Media | 100,9 s |
| Mediciones por debajo de 30 s | 0 de 15 |
| Primera respuesta correcta | 12 de 15 (80 %) |

![Figura LB-04. Tiempo de consulta de existencias por tarea y usuario](linea-base/figuras/png/LB-04-tiempo-de-consulta.png)

*Figura LB-04. Tiempo de consulta de existencias de las 15 mediciones, por tarea y usuario. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

| Tarea | Tiempos (s) | Mediana |
|---|---|---|
| T1 Leche entera 1 L | 45, 71, 120 | 71 s |
| T2 Arroz blanco | 74, 158, 243 | 158 s |
| T3 Huevos AA x 30 | 37, 47, 55 | 47 s |
| T4 Café molido 250 g | 50, 113, 119 | 113 s |
| T5 Tomate chonto | 86, 110, 186 | 110 s |

| Usuario | Mediana |
|---|---|
| Propietario | 74 s |
| Empleado 1 | 71 s |
| Empleado 2 | 120 s |

**Lo que muestran los registros:**

- Ni siquiera la tarea más simple, contar huevos en el estante, baja de 30 s. Las tareas que obligan a pesar o a ir a la bodega pasan de dos minutos (D-01).
- En 3 de las 15 mediciones la primera cantidad no coincidía con la verificada y hubo que volver a contar. Esas mediciones son las más largas de su tarea.

---

## 2.7 Valores de la línea base y metas del piloto

| Indicador | Línea base | Meta del anteproyecto | Valor que debe alcanzar el piloto |
|---|---|---|---|
| PV | **4,8 %** | Reducir al menos 30 % | PV ≤ 3,3 % (4,8 × 0,7 = 3,36) |
| AG | **3,0 episodios por semana** | Reducir al menos 40 % | AG ≤ 1,8: como máximo 3 episodios en los 14 días |
| TC | **86 s (mediana)** | Menos de 30 s | Mediana < 30 s |

La variación se calcula como en el anteproyecto (numeral 7.1.6): Δ% = (línea base − piloto) ÷ línea base × 100. Si es positiva, el indicador bajó. Según las hipótesis del anteproyecto, H1 se cumple solo si bajan los tres indicadores.

---

## 2.8 Variabilidad entre semanas

Las dos semanas son muy distintas: PV pasa de 6,3 % a 2,3 % y AG de 5 a 1 episodio. Con solo dos semanas por fase, un par de lotes grandes o un pedido olvidado mueven mucho el resultado. Por eso:

- La comparación del objetivo 4 debe mostrar los valores de cada semana y no solo el de los 14 días.
- Las metas se tratan como resultados esperados sujetos a verificación, como dice el anteproyecto, y no como resultados garantizados.

---

## 2.9 Diferencias con las fórmulas que usaba el sistema (corregidas)

> **Estado (04/12/2026): corregido.** El reporte de indicadores ya usa las fórmulas de la Tabla 7.1 y registra las solicitudes no atendidas (RF-32, botón «Un cliente lo pidió» en *Alertas*). Esta sección queda como registro de la decisión.

REQUISITOS.md §7 exige que el sistema use **las mismas** fórmulas que el instrumento («si difieren, se corrige el sistema, no el instrumento»). Al definir el instrumento con la Tabla 7.1 aparecieron cuatro diferencias con lo que calculaba el reporte de indicadores (RF-29, `ReporteService`):

| Aspecto | Instrumento (Tabla 7.1) | Sistema antes del 04/12/2026 | Efecto con los mismos datos |
|---|---|---|---|
| Productos que entran en PV | Solo perecederos | Todos | El denominador crece con abarrotes que no se vencen |
| Inventario inicial de PV | Vendible (sin vencidos) | Toda la existencia, vencidos incluidos | El denominador crece |
| Periodo de PV | Consolidado de 14 días (y por semana) | Promedio de los PV semanales | Pesos distintos por semana |
| Episodio de AG | Exige al menos una solicitud no atendida | Todo evento en cero (RF-28); no registra solicitudes | Cuenta episodios que el instrumento descarta |

Con los datos de esta línea base, la fórmula anterior daba **PV = 2,6 %** (3,7 % y 1,5 % por semana) y **AG = 3,5** (6 y 1 eventos), en lugar de 4,8 % y 3,0. Están en [`indicadores_con_la_formula_anterior_del_sistema.csv`](linea-base/datos/indicadores_con_la_formula_anterior_del_sistema.csv).

**Qué se hizo (04/12/2026):**

1. **PV** cuenta solo productos perecederos, toma como inventario inicial la existencia vendible (sin lotes ya vencidos ese día) y consolida el periodo con los totales; también muestra cada semana (`ReporteService`, `MovimientoRepository`).
2. **AG** cuenta solo los agotamientos de productos de alta rotación con al menos una solicitud no atendida, ÷ semanas observadas. Las solicitudes se registran en *Alertas* con el botón «Un cliente lo pidió», que suma 1 al evento de agotamiento abierto (migración V4, columna `solicitudes_no_atendidas`). Se puso en *Alertas* y no en *Venta* porque ahí aparece el producto agotado.
3. **Δ %** se calcula como (base − piloto) ÷ base × 100 con un decimal; con línea base 0 se muestra la diferencia absoluta.
4. Las pruebas automatizadas comprueban las fórmulas con casos calculados a mano (`ReporteServiceTest`) y contra PostgreSQL (`ReportesYCargaIntegracionTest`).

Desde este cambio se pueden escribir 4,8 y 3,0 en *Reportes → Indicadores* y la pantalla compara lo mismo que el instrumento.

---

## 2.10 Limitaciones

- **Datos sintéticos:** muestran el método, pero no prueban nada sobre una tienda real. El modelo simplifica: cada venta es de una unidad, las entregas llegan completas y no hay robos, promociones ni devoluciones.
- **Periodo corto:** dos semanas por fase, con mucha variación entre semanas (sección 2.8).
- **Unidades mezcladas:** el volumen de salidas y el denominador de PV suman unidades, kilos y libras. Así lo define la Tabla 7.1; se mantiene igual en el piloto para que la comparación sea válida.
- **Validación con el propietario:** el anteproyecto pide revisar la clasificación con el propietario antes del piloto. En este caso hipotético esa revisión no ocurre, y se deja anotada como supuesto.
- **TC:** 15 mediciones con cinco tareas fijas. Sirven para comparar el mismo protocolo antes y después, no para describir todas las consultas de la tienda.

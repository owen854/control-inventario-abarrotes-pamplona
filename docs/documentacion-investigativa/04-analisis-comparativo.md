# 4. Análisis comparativo de indicadores

**EDT:** 5.3.2 Análisis comparativo
**Objetivo específico 4:** evaluar el sistema comparando los indicadores del piloto con los de la línea base.
**Periodos:** línea base del 21/09 al 04/10/2026 ([documento 2](02-informe-de-linea-base.md)); piloto del 30/11 al 13/12/2026 ([documento 3](03-registros-del-piloto.md)).

> **Datos sintéticos.** Las dos fases son simulaciones del mismo modelo de tienda. Los resultados muestran cómo se hace la evaluación y qué cabe esperar del sistema bajo los supuestos declarados. No son mediciones de una tienda real. Fuente de tablas y figuras: «Datos sintéticos generados para el estudio (elaboración propia)».

---

## 4.1 Resultado general

| Indicador | Línea base | Piloto | Δ % | Meta | ¿Cumple? |
|---|---|---|---|---|---|
| PV: pérdidas por vencimiento | 4,8 % | **2,8 %** | 41,7 % | Reducir al menos 30 % (PV ≤ 3,3 %) | **Sí** |
| AG: agotamientos de alta rotación | 3,0 por semana | **2,0 por semana** | 33,3 % | Reducir al menos 40 % (AG ≤ 1,8) | **No** |
| TC: tiempo de consulta (mediana) | 86 s | **14,2 s** | 83,5 % | Menos de 30 s | **Sí** |

Δ % = (línea base − piloto) ÷ línea base × 100 (numeral 7.1.6 del anteproyecto). PV y AG del piloto los calculó el sistema en *Reportes → Indicadores* y coinciden con el instrumento ([documento 3, §3.8](03-registros-del-piloto.md#38-el-sistema-frente-al-instrumento)).

![Figura PL-01. PV, AG y TC: línea base y piloto](piloto/figuras/png/PL-01-indicadores-linea-base-y-piloto.png)

*Figura PL-01. PV y AG por semana y de los 14 días, y mediana de TC, en la línea base y en el piloto. La línea punteada es la meta. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

**Por semana** (como pide la [sección 2.8](02-informe-de-linea-base.md#28-variabilidad-entre-semanas)):

| Indicador | Semana 1: base → piloto | Δ % | Semana 2: base → piloto | Δ % |
|---|---|---|---|---|
| PV | 6,3 % → 1,4 % | 77,8 % | 2,3 % → 3,3 % | −43,5 % |
| AG (episodios) | 5 → 2 | 60,0 % | 1 → 2 | −100,0 % |

En la semana 2 los dos indicadores suben frente a la semana 2 de la línea base. La línea base tuvo una segunda semana inusualmente buena y el piloto una segunda semana con el tomate como problema (sección 4.2). Por eso la evaluación usa el periodo de 14 días, como define la Tabla 7.1. Las semanas se muestran para ver la variación.

---

## 4.2 PV: bajó, pero no en todos los productos

PV pasó de 64 unidades vencidas de 1 328 disponibles (4,8 %) a 37 de 1 344 (2,8 %).

![Figura PL-03. Unidades dadas de baja por vencimiento: línea base y piloto](piloto/figuras/png/PL-03-bajas-por-vencimiento.png)

*Figura PL-03. Unidades dadas de baja por vencimiento en los 14 días, por producto. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

**Dónde bajó.** Leche (24 → 0), salchichón (14 → 0), arepas y pan (6 → 0 cada uno), cebolla, huevos y yogur dejaron de tener pérdidas. Hay dos causas:

- **FEFO** (RN-01): en la línea base el 80 % de las ventas salía del lote más nuevo y los lotes viejos se quedaban hasta vencerse. Con el sistema sale primero el que vence antes.
- **Pedido con la existencia del sistema**: el propietario ya no pide de más porque cree que tiene menos de lo que hay.

**Dónde subió.** El tomate pasó de 5 a 36 lb dadas de baja: es el 97 % de las pérdidas del piloto. Se combinan tres cosas:

1. **Ahora se ve lo vencido.** En la línea base el empleado encontraba cada noche solo el 60 % del tomate vencido. Lo demás seguía en la canasta, no se anotaba en el F-02 e incluso se contaba como existencia (D-04). Con la alerta de vencimiento cada lote vencido aparece y se registra: los días que pasa lo vencido en el estante bajaron de 2,5 a 1,25 en promedio. Parte del aumento es pérdida que antes existía y no se medía.
2. **El margen de 1,6 no sirve para el tomate.** El tomate llega con 2 a 4 días de vida y se compra en la plaza dos veces por semana. Pedir 1,6 veces lo que se vende hasta la próxima compra deja un sobrante que se vence antes de venderse.
3. **Antes faltaba tomate.** Como el propietario creía tener más de lo que había (contaba el tomate vencido), pedía poco: en la línea base el tomate estuvo agotado 110 horas seguidas y 30 clientes se fueron sin él. En el piloto hubo 5 solicitudes no atendidas. El sistema cambió agotamientos por pérdidas en este producto.

**Lectura.** La reducción de 41,7 % cumple la meta, pero depende de un producto: sin una regla de pedido distinta para el tomate, una semana mala puede dejar PV por encima de 3,3 %, como pasó en la semana 2.

---

## 4.3 AG: bajó, pero no alcanzó la meta

| | Línea base | Piloto |
|---|---|---|
| Episodios que cuentan | 6 (huevos, pan ×2, tomate, arepas ×2) | 4 (pan, huevos, arepas, tomate) |
| Solicitudes no atendidas en esos episodios | 44 | 19 |
| Horas sin el producto en esos episodios | 169 (sin contar el de arepas que seguía abierto el 04/10) | 94 |
| AG | 3,0 por semana | 2,0 por semana |

AG bajó 33,3 % y la meta pedía 40 %. Con 14 días, la diferencia es de un solo episodio: con 3 episodios en lugar de 4, AG habría sido 1,5 y la reducción del 50 %.

Las demás medidas del agotamiento bajaron más que AG: 57 % menos clientes sin atender y 44 % menos horas sin el producto. AG cuenta episodios y no su gravedad. Un agotamiento de pan de 11 horas con una solicitud pesa lo mismo que uno de huevos de 46 horas con 12.

**El episodio que más pesa.** Los huevos se agotaron el domingo 06/12 a las 8:52 y la entrega siguiente era el martes 08/12. El proveedor entrega martes y sábado: lo que llega el sábado debe alcanzar para el fin de semana, cuando más se vende. La alerta de stock mínimo avisa, pero el domingo y el lunes no hay a quién pedir. Este agotamiento no lo resuelve el sistema sino el pedido del viernes.

---

## 4.4 TC: la meta se cumple con margen

![Figura PL-02. Tiempo de consulta de existencias: línea base y piloto](piloto/figuras/png/PL-02-tiempo-de-consulta.png)

*Figura PL-02. Las 15 consultas del F-04 en la línea base (cronometradas en la simulación) y en el piloto (modelo KLM + servidor medido + red). Fuente: datos sintéticos generados para el estudio (elaboración propia).*

- La mediana pasa de 86 s a 14,2 s (Δ 83,5 %). Las 15 consultas del piloto quedan por debajo de 30 s (la más lenta, 24,5 s). En la línea base ninguna lo lograba.
- En la línea base la tarea más lenta era el arroz (158 s: había que pesar el bulto). Con el sistema es de las más rápidas (9,4 s): ya no importa dónde está el producto, solo cuánto se tarda en escribirlo.
- El servidor responde en 35 a 65 ms por consulta: menos del 1 % del tiempo. Casi todo el TC es la persona.
- **Sensibilidad:** si además hay que desbloquear el celular y abrir el navegador (unos 8 s más), la mediana sería de unos 22 s y seguiría bajo la meta.

---

## 4.5 ¿Qué tan típico es este resultado? (robustez)

Un piloto de 14 días es una sola muestra. Para ver cuánto podía variar, [`analizar_piloto.py`](piloto/analizar_piloto.py) repite 1 000 veces la línea base y el piloto con semillas nuevas, con el mismo modelo y los mismos supuestos, y compara cada par.

| Medida (1 000 repeticiones) | Mediana | 90 % de las repeticiones entre |
|---|---|---|
| PV línea base | 5,4 % | 2,9 % y 8,6 % |
| PV piloto | 2,7 % | 1,2 % y 4,6 % |
| Δ PV | 51,5 % | −11,2 % y 80,5 % |
| AG línea base | 3,5 | 2,0 y 5,0 |
| AG piloto | 1,5 | 0,5 y 3,0 |
| Δ AG | 57,1 % | 0,0 % y 87,5 % |
| TC línea base | 91 s | 71 y 114 s |
| TC piloto | 12,2 s | 10,6 y 14,2 s |

| En qué porcentaje de las repeticiones… | % |
|---|---|
| …se cumple la meta de PV | 77,5 |
| …se cumple la meta de AG | 74,0 |
| …se cumple la meta de TC | 100,0 |
| …bajan los tres indicadores (H1) | 84,9 |
| …se cumplen las tres metas | 59,2 |

![Figura PL-04. Reducción de PV y AG en 1 000 repeticiones de la simulación](piloto/figuras/png/PL-04-robustez-de-la-reduccion.png)

*Figura PL-04. Distribución de la reducción de PV y AG en 1 000 pares línea base–piloto simulados. Fuente: datos sintéticos generados para el estudio (elaboración propia).*

**Lectura:**

- El piloto medido no es un caso extraordinario. La reducción de PV (41,7 %) está por debajo de la mediana de las repeticiones (51,5 %), en parte porque la línea base medida (4,8 %) salió más baja que la mediana (5,4 %).
- El AG medido (33,3 %) está por debajo de la mediana (57,1 %). Bajo estos supuestos, el sistema cumple la meta de AG en 3 de cada 4 repeticiones; este piloto cayó en la cuarta.
- Con dos semanas por fase, AG cambia mucho con uno o dos episodios. Una medición real debería durar más (sección 4.8).

---

## 4.6 Verificación de la hipótesis

Según el anteproyecto, **H1 se cumple solo si bajan los tres indicadores** ([documento 2, §2.7](02-informe-de-linea-base.md#27-valores-de-la-línea-base-y-metas-del-piloto)).

| Indicador | ¿Bajó? | ¿Alcanzó la meta? |
|---|---|---|
| PV | Sí (4,8 % → 2,8 %) | Sí |
| AG | Sí (3,0 → 2,0) | No (33,3 % de 40 %) |
| TC | Sí (86 s → 14,2 s) | Sí |

**Conclusión:** en el escenario sintético, **H1 se cumple**: con el sistema bajan los tres indicadores. **Dos de las tres metas se alcanzan**; la de AG no. Como dice la [sección 2.8](02-informe-de-linea-base.md#28-variabilidad-entre-semanas), las metas son resultados esperados sujetos a verificación, y esta evaluación lo informa tal como salió. Los parámetros de la simulación se fijaron antes de correrla y no se ajustaron después para alcanzar las metas.

## 4.7 Recomendaciones para la tienda

1. **Tomate y perecederos de plaza:** comprar para los días que faltan hasta la próxima ida a la plaza sin el margen de 1,6, o ir más seguido con compras más pequeñas. Es el producto que más pesa en PV.
2. **Huevos:** subir el pedido del viernes (entrega del sábado) para cubrir el fin de semana hasta el martes. Es la mayor fuente de clientes sin atender.
3. **Registrar cada solicitud** con «Un cliente lo pidió», aunque sea la primera. Si un episodio queda sin ninguna solicitud registrada, el sistema no lo cuenta en AG.
4. **Atender la alerta de vencimiento el mismo día:** el 10 % de bajas tardías dejó tomate vencido un día más en la canasta.

## 4.8 Limitaciones

- **Datos sintéticos.** Los resultados dependen del modelo y de sus supuestos (sección 3.2): cumplimiento del 90 % en FEFO, bajas y solicitudes, y registro de todas las ventas. Con menos disciplina en la tienda, el efecto sería menor.
- **TC modelado.** El tiempo humano viene del modelo KLM, no de un cronómetro. La red se supuso (1 s por página) y el servidor se midió en el computador de desarrollo con Docker, no en el servidor de producción.
- **Fechas.** El piloto termina el 13/12/2026, después de la fecha de corte (04/12/2026): sus 14 días son una simulación completa del periodo planeado.
- **Periodo corto.** Dos semanas por fase. Una medición real debería cubrir al menos cuatro semanas por fase para que uno o dos episodios no decidan AG.
- **Unidades mezcladas en PV.** El denominador suma unidades y libras, como en la línea base (Tabla 7.1). El tomate se mide en libras y por eso pesa mucho.
- **Reproducción sin pantallas.** Los movimientos del piloto se escribieron directo en la base. Los disparadores del sistema sí actuaron, y las pantallas están cubiertas por las pruebas automatizadas, pero no hubo usuarios usando la aplicación.
- **Mismo modelo en las dos fases.** La comparación aísla el efecto del sistema porque todo lo demás es igual, algo que en una tienda real no se puede garantizar (temporada, precios, proveedores).

## 4.9 Archivos del análisis

| Archivo | Contenido |
|---|---|
| [`comparacion_indicadores.csv`](piloto/datos/comparacion_indicadores.csv) | Tabla de la sección 4.1, con las semanas |
| [`sistema_vs_instrumento.csv`](piloto/datos/sistema_vs_instrumento.csv) | Las 9 medidas del sistema frente al instrumento |
| [`robustez_replicas.csv`](piloto/datos/robustez_replicas.csv) | Las 1 000 repeticiones |
| [`robustez_resumen.csv`](piloto/datos/robustez_resumen.csv) | Medianas, percentiles y porcentajes de la sección 4.5 |
| [`figuras/png`](piloto/figuras/png) y [`figuras/svg`](piloto/figuras/svg) | Figuras PL-01 a PL-04 |

Se generan con `python docs/documentacion-investigativa/piloto/analizar_piloto.py` ([documento 3, §3.9](03-registros-del-piloto.md#39-cómo-reproducir-los-registros)).

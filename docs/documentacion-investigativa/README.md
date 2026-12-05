# Documentación investigativa

**Proyecto:** Sistema web para la gestión integral de existencias y vencimientos en una tienda de abarrotes de Pamplona
**Alcance de esta carpeta:** la parte investigativa del trabajo: instrumentos, línea base, piloto y análisis comparativo.
**Fecha de corte:** 04/12/2026.

> **Datos sintéticos.** El proyecto es un caso hipotético: no hay mediciones en una tienda real. Los datos de la línea base y los del piloto los genera un programa con semilla fija que simula el proceso; los indicadores del piloto los calcula el propio sistema sobre esos datos. Cada documento lo declara, y en el trabajo de grado las tablas y figuras con estos datos llevan la fuente «Datos sintéticos generados para el estudio (elaboración propia)». Nunca se presentan como mediciones de campo.

La parte técnica (caracterización, BPMN, requisitos, diseño, construcción y pruebas) está en [`docs/documentacion-tecnica/`](../documentacion-tecnica/README.md).

---

## Contenido

| N.º | Documento | Objetivo específico | EDT | Estado |
|---|---|---|---|---|
| 1 | [Instrumentos de medición](01-instrumentos-de-medicion.md) | 1. Línea base | 2.2.1 | Listo |
| 2 | [Informe de línea base y productos de alta rotación](02-informe-de-linea-base.md) | 1. Línea base | 2.1.2, 2.2.2 | Listo (datos sintéticos) |
| 3 | [Registros del piloto](03-registros-del-piloto.md) | 4. Evaluar | 5.3.1 | Listo (datos sintéticos) |
| 4 | [Análisis comparativo de indicadores](04-analisis-comparativo.md) | 4. Evaluar | 5.3.2 | Listo (datos sintéticos) |

## Resultados

| Indicador | Línea base | Meta del piloto | Piloto | Δ % | ¿Cumple? |
|---|---|---|---|---|---|
| PV: unidades perdidas por vencimiento | 4,8 % | ≤ 3,3 % (reducción ≥ 30 %) | 2,8 % | 41,7 % | Sí |
| AG: agotamientos de alta rotación | 3,0 episodios por semana | ≤ 1,8 (reducción ≥ 40 %) | 2,0 | 33,3 % | No |
| TC: tiempo de consulta de existencias | 86 s (mediana) | < 30 s | 14,2 s | 83,5 % | Sí |

Bajan los tres indicadores, así que H1 se cumple en el escenario sintético; se alcanzan dos de las tres metas. En 1 000 repeticiones de la simulación las tres metas se cumplen juntas en el 59 % de los casos. Ver el [análisis comparativo](04-analisis-comparativo.md).

Desde el 04/12/2026 el reporte de indicadores del sistema usa las mismas fórmulas que el instrumento. Ver el [informe, sección 2.9](02-informe-de-linea-base.md#29-diferencias-con-las-fórmulas-que-usaba-el-sistema-corregidas).

## Figuras

| Figura | Archivo | Dónde se explica |
|---|---|---|
| LB-01. Clasificación de productos por volumen de salidas | `LB-01-clasificacion-alta-rotacion` | [Doc. 2, §2.3](02-informe-de-linea-base.md#23-productos-de-alta-rotación-edt-212) |
| LB-02. Unidades dadas de baja por vencimiento por producto y semana | `LB-02-bajas-por-vencimiento` | [Doc. 2, §2.4](02-informe-de-linea-base.md#24-pv-porcentaje-de-unidades-perdidas-por-vencimiento) |
| LB-03. Agotamientos de los productos de alta rotación | `LB-03-agotamientos-alta-rotacion` | [Doc. 2, §2.5](02-informe-de-linea-base.md#25-ag-agotamientos-de-productos-de-alta-rotación) |
| LB-04. Tiempo de consulta de existencias por tarea y usuario | `LB-04-tiempo-de-consulta` | [Doc. 2, §2.6](02-informe-de-linea-base.md#26-tc-tiempo-de-consulta-de-existencias) |
| PL-01. PV, AG y TC: línea base y piloto | `PL-01-indicadores-linea-base-y-piloto` | [Doc. 4, §4.1](04-analisis-comparativo.md#41-resultado-general) |
| PL-02. Tiempo de consulta de existencias: línea base y piloto | `PL-02-tiempo-de-consulta` | [Doc. 4, §4.4](04-analisis-comparativo.md#44-tc-la-meta-se-cumple-con-margen) |
| PL-03. Unidades dadas de baja por vencimiento: línea base y piloto | `PL-03-bajas-por-vencimiento` | [Doc. 4, §4.2](04-analisis-comparativo.md#42-pv-bajó-pero-no-en-todos-los-productos) |
| PL-04. Reducción de PV y AG en 1 000 repeticiones | `PL-04-robustez-de-la-reduccion` | [Doc. 4, §4.5](04-analisis-comparativo.md#45-qué-tan-típico-es-este-resultado-robustez) |

Las LB están en [`linea-base/figuras`](linea-base/figuras) y las PL en [`piloto/figuras`](piloto/figuras), en PNG y SVG. Las genera el mismo programa que los datos; las PNG necesitan Chrome o Edge instalados, igual que las figuras de la documentación técnica.

## Cómo regenerar todo

Desde la raíz del repositorio. El tercer paso necesita Docker encendido: reproduce el piloto en una base PostgreSQL con los disparadores del sistema y descarga los indicadores que calcula la aplicación.

```powershell
python docs/documentacion-investigativa/linea-base/generar_linea_base.py
```

```powershell
python docs/documentacion-investigativa/piloto/simular_piloto.py
```

```powershell
.\mvnw.cmd test "-Dtest=MedicionPiloto"
```

```powershell
python docs/documentacion-investigativa/piloto/analizar_piloto.py
```

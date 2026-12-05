# 3. Registros del piloto

**EDT:** 5.3.1 Registros del piloto (y 5.2.2 en lo que toca a la puesta en marcha)
**Objetivo específico 4:** evaluar el sistema con los indicadores de la línea base.
**Periodo de medición:** del lunes 30/11/2026 al domingo 13/12/2026 (semanas 13 y 14 del cronograma, hito H5), 14 días consecutivos.
**Instrumento:** formatos F-01 a F-04 del [documento 1](01-instrumentos-de-medicion.md) y los reportes del sistema.

---

## 3.1 Declaración de datos sintéticos

**Todos los datos de este documento son sintéticos.** Igual que la línea base, el piloto no ocurrió en una tienda real: lo produce un programa que simula la tienda trabajando con el sistema. Además:

- La fecha de corte de esta documentación es el 04/12/2026 y el periodo del piloto llega al 13/12/2026. Los 14 días se simularon completos con el calendario del cronograma. No son registros tomados día a día.
- En el trabajo de grado, cada tabla y figura con estos datos lleva la fuente «Datos sintéticos generados para el estudio (elaboración propia)».
- Todo se puede reproducir: el programa usa una semilla fija (sección 3.7).

## 3.2 Cómo se simuló el piloto

El programa [`piloto/simular_piloto.py`](piloto/simular_piloto.py) importa el modelo de la línea base ([`generar_linea_base.py`](linea-base/generar_linea_base.py)), no lo copia. Así el catálogo, la demanda, los proveedores, el horario y la regla de pedido (cobertura × 1,6) son los mismos. Solo cambia la semilla (20261130) y lo que el sistema cambia en el proceso.

**Calendario simulado:**

| Fechas | Qué pasa |
|---|---|
| 09/11 a 22/11/2026 | La tienda trabaja con el proceso anterior (calentamiento: existencias realistas al arrancar) |
| Lunes 23/11, 6:30 | Carga inicial (EDT 5.2.1): se cuenta la mercancía, se bota lo vencido y se registra cada lote con su fecha |
| 23/11 a 29/11 | Primera semana con el sistema, sin medir (adaptación) |
| 30/11 a 13/12 | Medición del piloto |

**Qué cambia con el sistema y supuesto de cumplimiento:**

| Función del sistema | Efecto en el proceso | Supuesto |
|---|---|---|
| Venta por lote con orden FEFO (RN-01) | El empleado toma el lote que vence primero | Lo hace en el 90 % de las ventas; si no, toma el más nuevo. Se registra el lote que de verdad salió |
| Tarea diaria de vencidos (RF-22) y alerta de vencimiento | A las 00:05 los lotes vencidos quedan marcados y aparecen en *Alertas* | El empleado registra la baja ese día en el 90 % de los casos; si no, al día siguiente |
| Existencias por lote (RF-15) | El propietario pide con la existencia vendible del sistema | Exacta, sin el error de percepción de 0,5 a 1,5 del proceso anterior. Conserva su margen de 1,6 |
| Alerta de stock mínimo (RF-20) | Casi no se olvida revisar un producto al armar el pedido | Se olvida el 3 % de las veces (antes, el 15 %) |
| «Un cliente lo pidió» (RF-32) | Cada cliente que pide un producto agotado se registra | El empleado alcanza a registrar el 90 % de las solicitudes |

Se supone que en el piloto se registran todas las ventas, entradas y bajas. La demanda de los clientes no cambia.

## 3.3 Medición con el propio sistema

PV y AG del piloto no se calculan en una hoja aparte: los calcula el sistema. La clase [`MedicionPiloto`](../../src/test/java/com/tienda/inventario/MedicionPiloto.java) arranca la aplicación con una base PostgreSQL 16 vacía y hace lo siguiente:

1. **Reproduce el piloto.** Ejecuta `reproduccion_piloto.sql`, generado por el simulador: 2 842 unidades de entrada (incluida la carga inicial), 2 284 ventas, 46 unidades dadas de baja por vencimiento y 30 solicitudes no atendidas, cada una con su fecha y hora. Los disparadores del sistema descuentan los lotes, cambian sus estados y abren y cierran los agotamientos. Todo va en una transacción: PostgreSQL fecha los agotamientos con `now()`, y después de cada movimiento el script cambia esa marca por la hora simulada.
2. **Comprueba la reproducción.** Compara 25 totales con los de la simulación: unidades por tipo de movimiento, agotamientos, solicitudes y existencia final de los 19 productos. Coinciden todos.
3. **Pide los reportes como el propietario.** Ingresa con usuario y contraseña y descarga *Reportes → Indicadores* (del 30/11 al 13/12, línea base 4,8 y 3,0) y *Reportes → Bajas* (motivo vencimiento) en CSV.
4. **Cronometra el servidor.** Hace las 15 consultas del F-04 como las haría el usuario: abre *Existencias* y busca el producto. Antes hace 10 consultas sin medir, como un servidor que ya estaba atendiendo.

La reproducción escribe directamente en la base, sin pasar por las pantallas. Las pantallas y sus reglas ya las prueban las 216 pruebas automatizadas del proyecto ([documento técnico 7](../documentacion-tecnica/07-pruebas-y-validacion.md)).

## 3.4 Archivos del piloto

| Archivo | Contenido |
|---|---|
| [`F01_registro_de_inventario.csv`](piloto/datos/F01_registro_de_inventario.csv) | 266 filas (19 productos × 14 días): control de la simulación. En el piloto el sistema reemplaza este formato |
| [`F02_bajas_por_vencimiento.csv`](piloto/datos/F02_bajas_por_vencimiento.csv) | 4 bajas por vencimiento, 37 unidades |
| [`F03_bitacora_de_agotamientos.csv`](piloto/datos/F03_bitacora_de_agotamientos.csv) | 8 agotamientos, con las solicitudes que vio el observador y las que quedaron en el sistema |
| [`F04_tiempos_humanos_klm.csv`](piloto/datos/F04_tiempos_humanos_klm.csv) | Parte humana de las 15 consultas (sección 3.6) |
| [`F04_cronometraje_piloto.csv`](piloto/datos/F04_cronometraje_piloto.csv) | Las 15 consultas completas: humano + servidor + red |
| [`sistema_indicadores.csv`](piloto/datos/sistema_indicadores.csv) | CSV que entregó el sistema en *Reportes → Indicadores* |
| [`sistema_bajas_por_vencimiento.csv`](piloto/datos/sistema_bajas_por_vencimiento.csv) | CSV que entregó el sistema en *Reportes → Bajas* |
| [`sistema_eventos_de_agotamiento.csv`](piloto/datos/sistema_eventos_de_agotamiento.csv) | Agotamientos guardados en la base, desde la puesta en marcha |
| [`sistema_tiempo_de_respuesta.csv`](piloto/datos/sistema_tiempo_de_respuesta.csv) | Milisegundos del servidor en cada consulta |
| [`control_reproduccion.csv`](piloto/datos/control_reproduccion.csv) | Los 25 totales esperados |

`reproduccion_piloto.sql` (1,3 MB) no se versiona: el simulador lo vuelve a generar igual.

---

## 3.5 PV del piloto

Calculado por el sistema (*Reportes → Indicadores*):

| Periodo | Vendible al iniciar (perecederos) | Entradas (perecederos) | Disponibles | Dadas de baja por vencimiento | PV |
|---|---|---|---|---|---|
| Semana 1 (30/11 a 06/12) | 198 | 593 | 791 | 11 | **1,4 %** |
| Semana 2 (07/12 a 13/12) | 232 | 553 | 785 | 26 | **3,3 %** |
| **14 días** | 198 | 1 146 | 1 344 | 37 | **2,8 %** |

Las cuatro bajas del periodo:

| Fecha | Producto | Venció | Unidades | Días vencido antes de la baja |
|---|---|---|---|---|
| 03/12 | Tomate chonto | 02/12 | 11 lb | 1 |
| 07/12 | Tomate chonto | 05/12 | 9 lb | 2 |
| 09/12 | Tomate chonto | 08/12 | 16 lb | 1 |
| 12/12 | Queso campesino 500 g | 11/12 | 1 und | 1 |

El tomate es 36 de las 37 unidades. En la baja del 07/12 el empleado no la registró el primer día de la alerta y lo hizo al siguiente.

## 3.6 AG del piloto

El F-03 del observador registra 8 agotamientos. Cuentan para AG los de productos de alta rotación con al menos una solicitud no atendida:

| Producto | Inicio | Reposición | Horas | Solicitudes (observador) | Registradas en el sistema | Cuenta |
|---|---|---|---|---|---|---|
| Queso campesino 500 g | 01/12 12:37 | 02/12 07:00 | 18,4 | 1 | 1 | No (no es de alta rotación) |
| Pan tajado 500 g | 01/12 20:02 | 02/12 07:00 | 11,0 | 1 | 1 | **Sí** |
| Huevos AA x 30 | 06/12 08:52 | 08/12 07:00 | 46,1 | 12 | 10 | **Sí** |
| Arepas de maíz x 10 | 07/12 17:23 | 08/12 07:00 | 13,6 | 1 | 1 | **Sí** |
| Tomate chonto | 09/12 00:05 | 09/12 07:00 | 6,9 | 0 | 0 | No (sin solicitudes) |
| Tomate chonto | 11/12 08:05 | 12/12 07:00 | 22,9 | 5 | 5 | **Sí** |
| Cebolla cabezona | 11/12 15:18 | 12/12 07:00 | 15,7 | 4 | 2 | No (no es de alta rotación) |
| Arepas de maíz x 10 | 11/12 19:23 | 12/12 07:00 | 11,6 | 0 | 0 | No (sin solicitudes) |

**AG = 4 episodios ÷ 2 semanas = 2,0 episodios por semana** (2 en cada semana). El sistema da el mismo valor.

El agotamiento del tomate del 09/12 empezó a las 00:05: la tarea diaria marcó vencido el último lote y el producto quedó sin existencia vigente hasta la entrega de las 7:00. El sistema lo registró, pero no cuenta para AG porque ningún cliente lo pidió en ese lapso.

De las 24 solicitudes que vio el observador, el sistema tiene 20 (83 %). Los 4 episodios que cuentan tienen al menos una solicitud registrada, así que el AG del sistema coincide con el del F-03.

## 3.7 TC del piloto

El sistema no mide cuánto tarda una persona en consultar, y en este caso hipotético no hay a quién cronometrar. El TC del piloto se arma con tres partes, para las mismas 5 tareas, 3 usuarios y días de la línea base:

| Parte | Cómo se obtiene | Mediana |
|---|---|---|
| Tiempo humano | Modelo *Keystroke-Level* (KLM; Card, Moran y Newell, 1983): pensar (1,35 s), señalar (1,1 s), tocar (0,2 s) y teclear (0,5 s por tecla, persona que no escribe con fluidez). La tarea es tocar *Existencias*, tocar el buscador, escribir el producto y Enter, y leer la cantidad. Se ajusta por la rapidez de cada usuario (0,85 a 1,15), con dispersión lognormal de 0,3, y el 10 % de las veces se busca dos veces | 11,8 s |
| Servidor | Medido por `MedicionPiloto` en cada consulta: 35 a 65 ms por consulta completa | 0,05 s |
| Red y pantalla | Supuesto conservador de 1 s por página cargada (celular con datos móviles) | 2,0 s |
| **TC** | Suma de las tres en cada consulta (por eso no es la suma de las medianas) | **14,2 s** |

Por tarea, la mediana va de 9,4 s (arroz) a 19,4 s (tomate). Las 15 consultas quedan entre 6,5 y 24,5 s. En el piloto la cantidad que se lee es la del sistema. Se supone que coincide con la física porque todos los movimientos se registran (sección 3.2).

## 3.8 El sistema frente al instrumento

REQUISITOS §7 pide que el sistema y el instrumento den lo mismo. [`sistema_vs_instrumento.csv`](piloto/datos/sistema_vs_instrumento.csv) compara lo que entregó el sistema con lo que se calcula a mano desde F-01, F-02 y F-03:

| Medida | Instrumento | Sistema |
|---|---|---|
| PV semana 1 / semana 2 / 14 días | 1,4 % / 3,3 % / 2,8 % | 1,4 % / 3,3 % / 2,8 % |
| Unidades disponibles y vencidas (14 días) | 1 344 y 37 | 1 344 y 37 |
| Episodios que cuentan para AG | 4 | 4 |
| AG | 2,0 | 2,0 |
| Δ PV y Δ AG frente a la línea base | 41,7 % y 33,3 % | 41,7 % y 33,3 % |

Las 9 medidas coinciden. Con esto, durante un piloto real F-01 y F-02 se pueden reemplazar por los reportes del sistema. F-03 conviene llevarlo igual, porque el sistema solo conoce las solicitudes que alguien registra.

## 3.9 Cómo reproducir los registros

Con Docker encendido, desde la raíz del repositorio:

```powershell
python docs/documentacion-investigativa/piloto/simular_piloto.py
```

```powershell
.\mvnw.cmd test "-Dtest=MedicionPiloto"
```

```powershell
python docs/documentacion-investigativa/piloto/analizar_piloto.py
```

El primero escribe los formatos y el script de reproducción; el segundo mide con el sistema (unos 20 s después de compilar); el tercero hace el análisis del [documento 4](04-analisis-comparativo.md). `MedicionPiloto` no corre con `mvnw verify`: no es una prueba de la aplicación sino un instrumento de medición.

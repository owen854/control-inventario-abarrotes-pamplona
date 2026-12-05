# 1. Instrumentos de medición

**EDT:** 2.2.1 Instrumentos de medición
**Entregable:** formatos de registro de PV, AG y tiempo de consulta, y formato de autorización de datos.
**Base:** Tabla 7.1 del anteproyecto (operacionalización de los indicadores) y numeral 7.1.5 (técnicas e instrumentos).

> **Datos sintéticos.** El proyecto es un caso hipotético. Estos formatos son los que se usarían en la tienda; en este trabajo los diligencia el generador de la línea base ([`linea-base/generar_linea_base.py`](linea-base/generar_linea_base.py)) con datos simulados. Ver el [informe de línea base](02-informe-de-linea-base.md#21-declaración-de-datos-sintéticos).

Los cuatro formatos se aplican igual en la línea base (sin sistema) y en el piloto (con el sistema). Durante el piloto, F-01 y F-02 se pueden reemplazar por los reportes del sistema, siempre que den los mismos campos. F-03 se sigue llenando a mano como control cruzado: desde el 04/12/2026 el sistema registra las solicitudes no atendidas (RF-32), pero solo las que el empleado alcanza a anotar. F-04 también se llena a mano, porque el sistema no mide tiempos de consulta.

---

## 1.1 Indicadores que miden

| Indicador | Fórmula (Tabla 7.1) | Unidad | Formatos |
|---|---|---|---|
| PV | Unidades dadas de baja por vencimiento en el periodo ÷ (inventario inicial vendible + entradas del periodo) × 100, solo para los productos con fecha de vencimiento | % | F-01 y F-02 |
| AG | Episodios de agotamiento con al menos una solicitud no atendida, de productos de alta rotación ÷ semanas observadas | Episodios por semana | F-03 (y la clasificación de alta rotación) |
| TC | Mediana del tiempo entre el inicio de una tarea estandarizada de consulta y la obtención de la cantidad correcta disponible | Segundos | F-04 |

Reglas de la Tabla 7.1 que los formatos deben respetar:

- PV no se calcula si el denominador es cero o faltan registros: se informa como «no calculable».
- Una existencia en cero sin solicitudes no atendidas no es un episodio de agotamiento.
- Si la línea base de PV o AG es cero, no se calcula la reducción porcentual: se informa la diferencia absoluta.
- Los periodos se consolidan por semana (lunes a domingo) y por los 14 días.

---

## 1.2 F-01 Registro de inventario

**Quién:** el empleado de turno al abrir y al cerrar; el propietario lo revisa el domingo.
**Cuándo:** todos los días de la medición, para los 19 productos del catálogo.
**Para qué:** da el inventario inicial vendible, las entradas y las salidas. También sirve para clasificar los productos por volumen de salidas (EDT 2.1.2).

| Campo | Descripción |
|---|---|
| Fecha y día | Día de la medición |
| Código y producto | Código interno y nombre |
| Unidad | Unidad de venta (und, kg, lb) |
| Perecedero | Sí, si el producto tiene fecha de vencimiento |
| Existencia al abrir | Unidades contadas al abrir, vencidas incluidas |
| Vendible al abrir | Unidades sin vencer al abrir |
| Entradas | Unidades recibidas en el día |
| Salidas | Unidades vendidas en el día |
| Bajas por vencimiento | Unidades retiradas por vencidas en el día (se detallan en F-02) |
| Existencia al cerrar | Existencia al abrir + entradas − salidas − bajas |

Control: la existencia al cerrar de un día es la existencia al abrir del día siguiente.

Archivo con los datos de la línea base: [`F01_registro_de_inventario.csv`](linea-base/datos/F01_registro_de_inventario.csv).

## 1.3 F-02 Bajas por vencimiento

**Quién:** el empleado de turno (revisión diaria de pan, leche, arepas y tomate) y el propietario (revisión semanal del sábado).
**Cuándo:** cada vez que se retira mercancía vencida.

| Campo | Descripción |
|---|---|
| Fecha y hora | Momento en que se retira |
| Código, producto y unidad | Producto retirado |
| Fecha de vencimiento impresa | La del empaque; sin sistema no hay número de lote (D-03) |
| Unidades | Cantidad retirada |
| Días vencido en el estante | Fecha de retiro − fecha de vencimiento |
| Detectado en | Revisión diaria o revisión semanal |
| Registra | Quién lo anota |

Archivo: [`F02_bajas_por_vencimiento.csv`](linea-base/datos/F02_bajas_por_vencimiento.csv).

## 1.4 F-03 Bitácora de agotamientos

**Quién:** quien atiende el mostrador.
**Cuándo:** cuando un producto se queda sin unidades vendibles, cada vez que un cliente lo pide y no hay, y cuando se repone.

| Campo | Descripción |
|---|---|
| Código y producto | Producto agotado |
| Alta rotación | Sí, si está en la clase A de la clasificación |
| Inicio | Fecha y hora en que la existencia vendible llega a cero |
| Existencia disponible | 0 al iniciar el episodio |
| Reposición | Fecha y hora en que vuelve a haber unidades (la entrada del pedido) |
| Duración | Horas entre el inicio y la reposición |
| Solicitudes no atendidas | Clientes que pidieron el producto mientras estaba agotado (una raya por cliente) |
| Cuenta para AG | Sí, si es de alta rotación y tiene al menos una solicitud no atendida |

Archivo: [`F03_bitacora_de_agotamientos.csv`](linea-base/datos/F03_bitacora_de_agotamientos.csv).

## 1.5 F-04 Cronometraje de consultas

**Quién:** un integrante del equipo como observador, con cronómetro.
**Cuándo:** cinco días de la medición; cada usuario hace una tarea por día.

**Protocolo:**

1. Antes de la tarea, el observador cuenta el producto y anota la cantidad verificada. El usuario no la conoce.
2. El observador dice «¿Cuántas unidades hay de *producto*?» y arranca el cronómetro.
3. El usuario consulta como lo hace normalmente: hoy, va al estante, a la bodega o al cuaderno; en el piloto, usa el sistema.
4. Cuando el usuario dice una cantidad, el observador la compara con la verificada. Si no coincide, se lo dice y el usuario sigue buscando. El cronómetro se detiene cuando el usuario da la cantidad correcta.
5. Se anotan el tiempo total, la primera cantidad dicha y el número de intentos.

**Tareas estandarizadas.** Son las mismas cinco en la línea base y en el piloto, y cada usuario las hace en un orden al azar:

| Tarea | Producto | Dónde se consulta hoy |
|---|---|---|
| T1 | Leche entera 1 L | Nevera y canastas de la bodega |
| T2 | Arroz blanco | Estante y bulto de la bodega (se pesa) |
| T3 | Huevos AA x 30 | Estante |
| T4 | Café molido 250 g | Estante, bodega y cuaderno |
| T5 | Tomate chonto | Canasta del exhibidor (se pesa) |

**Usuarios:** el propietario y los dos empleados. Hay 5 repeticiones por usuario, para un total de 15 mediciones por fase.

| Campo | Descripción |
|---|---|
| N.º, fecha y hora | Identificación de la medición |
| Usuario y repetición | Quién la hace y cuál de sus cinco repeticiones es |
| Tarea, producto y lugar | Tarea estandarizada |
| Tiempo (s) | Del inicio a la cantidad correcta |
| Primera cantidad informada | La primera que dijo el usuario |
| Cantidad verificada | La que contó el observador |
| Primera respuesta correcta | Sí o no |
| Intentos | 1 si acertó a la primera |

Archivo: [`F04_cronometraje_de_consultas.csv`](linea-base/datos/F04_cronometraje_de_consultas.csv).

---

## 1.6 Formato de autorización y aviso de privacidad

Lo firman el propietario y los dos empleados antes de la línea base, conforme a la Ley 1581 de 2012. Los formatos F-01 a F-04 solo registran el rol de cada usuario (propietario, empleado 1, empleado 2), no su nombre. Las ventas no registran datos de clientes.

> **Autorización para el tratamiento de datos personales**
>
> Yo, ____________________, identificado(a) con C. C. N.º ____________, en mi calidad de ☐ propietario ☐ empleado de la tienda de abarrotes ____________________ de Pamplona, autorizo al equipo del proyecto «Sistema web para la gestión integral de existencias y vencimientos» a registrar los tiempos de consulta de existencias que realice y mis observaciones sobre el proceso de inventario durante la línea base y la prueba piloto.
>
> **Finalidad:** calcular los indicadores del trabajo de grado (PV, AG y TC). En los formatos y en el informe se me identifica solo por mi rol.
> **Datos que se recogen:** nombre y documento (solo en esta autorización), rol, tiempos de consulta y respuestas a las tareas.
> **Derechos:** puedo conocer, actualizar y rectificar mis datos, y revocar esta autorización escribiendo a ____________________. Participar es voluntario y no afecta mi relación laboral.
> **Conservación:** los formatos se guardan hasta la entrega del informe final y después se destruyen. Los datos anonimizados pueden quedar en el informe.
>
> Firma: ____________________  Fecha: ____ / ____ / ________

---

## 1.7 Factores que se registran aparte

Según el numeral 7.1.5, se anotan en una bitácora de novedades los hechos que pueden afectar la comparación entre la línea base y el piloto: cambios de proveedor o de días de entrega, promociones, festivos, días sin abrir y productos nuevos o retirados. En la línea base sintética no se simularon novedades.

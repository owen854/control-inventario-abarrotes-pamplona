# Guion para sustentar el pendón

**Pendón:** [`Pendon_control_inventario_abarrotes.pdf`](Pendon_control_inventario_abarrotes.pdf) ([versión editable](Pendon_control_inventario_abarrotes.pptx)).
**Duración:** unos 5 minutos de exposición, más las preguntas.
**Fuentes de las cifras:** [análisis comparativo](../documentacion-investigativa/04-analisis-comparativo.md) e [informe de pruebas](../documentacion-tecnica/07-pruebas-y-validacion.md#74-informe-de-pruebas-del-sistema). Si alguna cambia, actualícela aquí y en el pendón.

**Reparto sugerido:**

- **Persona 1:** problema, objetivos y cierre (secciones 1, 2, 8 y 9).
- **Persona 2:** metodología, requisitos, arquitectura y solución (secciones 3 a 6).
- **Persona 3:** pruebas y resultados (sección 7), y las preguntas sobre los datos.

> **Regla de oro:** cada vez que digan una cifra del piloto, agreguen «en la simulación» o «con datos sintéticos». Si lo dicen ustedes, el jurado ve rigor. Si lo descubre el jurado, pierden credibilidad.

Si adoptan un nombre para el sistema (por ejemplo, VELA), úsenlo en la primera frase: «Les presentamos VELA, un sistema web para…».

---

## Versión corta (1 minuto, para visitantes de paso)

«Hola, hicimos un sistema web para tiendas de abarrotes que controla cada lote con su fecha de vencimiento. Cuando se vende algo, descuenta primero lo que vence antes. Además, avisa cuando un producto está por vencerse o por agotarse.

Lo evaluamos con una simulación de dos semanas sin el sistema y dos semanas con él. Las pérdidas por vencimiento bajaron del 4,8 al 2,8 %. Consultar cuánto queda de un producto pasó de casi minuto y medio a unos 14 segundos. Los agotamientos también bajaron, aunque menos de lo que esperábamos. En el código QR está todo el proyecto.»

---

## Versión completa (unos 5 minutos)

### 1. Apertura y problema · Persona 1 · 40 s

*(Señala el título y luego la sección 1)*

«Buenos días. Somos Owen Fuentes, Cristian Camargo y Jeison Clavijo, de Ingeniería de Sistemas, con la asesoría del profesor Harvey Gamboa. Les presentamos un sistema web para el control de existencias y vencimientos en una tienda de abarrotes de Pamplona.

En una tienda de barrio el inventario se lleva en cuadernos y hojas de cálculo, y eso causa tres problemas:

- para saber cuánto queda de algo, hay que ir a mirar el estante;
- los productos se vencen sin que nadie lo note;
- lo que más se vende se agota.

Medimos esos tres problemas durante 14 días con tres indicadores. Se perdía el 4,8 % de las unidades por vencimiento, había 3 agotamientos por semana en los productos de mayor venta y una consulta tardaba 86 segundos. Aclaramos desde ya que el proyecto es un caso hipotético: esos datos son sintéticos, generados por una simulación del proceso de la tienda.»

### 2. Objetivo · Persona 1 · 20 s

*(Sección 2)*

«Nuestro objetivo fue desarrollar el sistema y evaluar si reduce esos tres indicadores. Para eso caracterizamos el proceso, diseñamos y construimos el sistema, y lo evaluamos con pruebas y con un piloto.»

### 3. Cómo lo hicimos · Persona 2 · 45 s

*(Secciones 3, 4 y 5: recorre los círculos, la lista y las cajas)*

«Trabajamos en cuatro etapas:

1. Diagnóstico, con el diagrama BPMN del proceso y la línea base.
2. Diseño de requisitos, arquitectura y base de datos.
3. Construcción en cuatro sprints con Scrum.
4. Evaluación.

Estos son los requisitos principales: usuarios con perfil de administrador u operador, productos y lotes con fecha de vencimiento, venta FEFO, alertas, registro de los clientes que no se pudieron atender y reportes.

La arquitectura es por capas. La interfaz web, en Thymeleaf y Bootstrap, también funciona en el celular. La aplicación está en Spring Boot con Java 17 y la base de datos es PostgreSQL.

Un detalle clave: las reglas del inventario viven en disparadores de la base de datos. Así, la existencia nunca se descuadra de los movimientos. En producción el sistema corre en Docker, con HTTPS.»

### 4. La solución · Persona 2 · 60 s

*(Sección 6. Si llevan el portátil con la app abierta, háganlo en vivo)*

- *(Señala la captura de venta)* «Esta es la venta. El vendedor solo indica el producto y la cantidad. Aquí se piden 5 panes: el sistema saca 3 del lote que vence mañana y 2 del siguiente, y lo muestra antes de confirmar. Eso es FEFO: primero sale lo que primero vence.»
- *(Captura de inicio)* «Al entrar, el sistema muestra los lotes que vencen esta semana y cuántos días les quedan.»
- *(Captura de alertas)* «Estas son las alertas de stock: los productos agotados y los que están por debajo del mínimo, con los de mayor venta primero. Si un cliente pide huevos y no hay, el empleado oprime "Un cliente lo pidió". Así el sistema sabe que ese agotamiento sí le costó una venta a la tienda, y eso es lo que cuenta el indicador de agotamientos.»

### 5. Resultados · Persona 3 · 75 s

*(Sección 7: primero los recuadros de cifras, luego los gráficos)*

«Primero, la calidad del software. Tiene 216 pruebas automáticas y todas pasan: unitarias, web y de integración contra una base PostgreSQL real. Cubren el 84,7 % del código. Además, comprobamos que los indicadores que calcula el sistema dan lo mismo que el cálculo manual del instrumento: 9 de 9.

Después, el piloto. Son dos semanas simuladas con el sistema, frente a las dos de la línea base, con el mismo modelo de tienda:

- **Pérdidas por vencimiento:** de 4,8 a 2,8 %, una reducción del 41,7 %. La meta era 30 %, así que **cumple**.
- **Tiempo de consulta:** de 86 a 14 segundos. La meta era menos de 30, así que **cumple**.
- **Agotamientos:** de 3 a 2 por semana, un 33 % menos. La meta era 40 %, así que **no cumple**. Nos faltó un solo episodio: con uno menos habríamos llegado al 50 %. El que más pesó fue un agotamiento de huevos un domingo, cuando el proveedor no entrega. Eso no lo resuelve el sistema, sino el pedido del viernes.

Como dos semanas son poco, repetimos la simulación mil veces. Los tres indicadores bajan en el 85 % de los casos, y las tres metas se cumplen juntas en el 59 %.»

### 6. Cierre · Persona 1 · 30 s

*(Sección 8 y luego el código QR)*

«En conclusión: el sistema cubre sus requisitos y pasa sus pruebas. En el escenario simulado bajan los tres indicadores, así que la hipótesis se cumple, con dos de las tres metas alcanzadas.

Recomendamos tres cosas: repetir el piloto en una tienda real, con cronómetro y cuatro semanas por fase; ajustar los pedidos de tomate y huevos; y registrar cada cliente que no se pudo atender. En el QR están el código y la documentación. ¿Tienen alguna pregunta?»

---

## Preguntas probables del jurado

**¿Por qué datos sintéticos? ¿Eso no le quita validez?**
«El proyecto se planteó como caso hipotético y no tuvimos una tienda real donde medir. Lo que sí es real es el software, sus pruebas y el cálculo de los indicadores, que lo hace el propio sistema. Lo simulado es el comportamiento de la tienda. Usamos una semilla fija y el mismo modelo en las dos fases, y fijamos los parámetros antes de correr la simulación, sin ajustarlos después. Por eso no lo presentamos como una medición de campo: muestra cómo se evalúa el sistema y qué cabe esperar bajo esos supuestos.»

**¿Por qué no se cumplió la meta de agotamientos?**
«Faltó un episodio. Además, el indicador cuenta episodios, no su gravedad. Otras medidas bajaron más: los clientes sin atender, un 57 %, y las horas sin el producto, un 44 %. En las mil repeticiones, la meta se cumple 3 de cada 4 veces; este piloto cayó en la cuarta.»

**Las pérdidas del tomate subieron de 5 a 36 libras. ¿Por qué?**
«Por tres razones:

1. Ahora se ve lo vencido. Antes el empleado solo encontraba el 60 % del tomate vencido; el resto seguía en la canasta sin anotarse.
2. Pedir 1,6 veces lo que se vende no sirve para un producto que dura de 2 a 4 días.
3. Antes faltaba tomate: estuvo agotado 110 horas y se fueron 30 clientes sin él.

En el tomate, el sistema cambió agotamientos por pérdidas, y por eso recomendamos una regla de pedido propia para ese producto.»

**¿Cómo midieron el tiempo de consulta sin usuarios?**
«El tiempo de la persona lo estimamos con el modelo KLM de Card, Moran y Newell, que suma los tiempos de cada tecla, cada clic y cada lectura. A eso le sumamos el tiempo real del servidor, que medimos en 35 a 65 milisegundos, y un segundo de red. Aunque agregáramos 8 segundos para desbloquear el celular, la mediana quedaría en unos 22 s, todavía por debajo de la meta.»

**¿Qué diferencia hay entre FEFO y FIFO?**
«FIFO saca primero lo que entró primero. FEFO saca primero lo que vence primero. En los perecederos, un lote que llegó después puede vencer antes; por eso usamos FEFO.»

**¿Cómo evitan que la existencia se descuadre?**
«La existencia la calculan disparadores en la base de datos a partir de los movimientos. Los movimientos no se editan ni se borran; si hay un error, el administrador registra un ajuste. La base rechaza cualquier movimiento que deje un lote en negativo. Hay 19 pruebas solo para los disparadores.»

**¿Y la seguridad y los datos personales?**
«El acceso es con usuario y perfil, y el operador no puede entrar a las pantallas de administración; eso lo verifican las pruebas web. El sistema funciona con HTTPS, la sesión se cierra tras 30 minutos sin uso y tiene el aviso de privacidad de la Ley 1581 de 2012.»

**¿Por qué una aplicación web y no una app móvil?**
«Porque no hay que instalar nada. Funciona en el computador y en el celular de la tienda, y es una sola versión que mantener.»

**¿Se conecta con la caja o con la facturación electrónica?**
«No, quedó fuera del alcance desde el anteproyecto: las ventas se registran a mano en el sistema. Es lo primero que haríamos para llevarlo a una tienda en serio.»

**¿Qué significan las 216 pruebas y el 84,7 %?**
«Las pruebas corren solas en cada cambio, con GitHub Actions. Si una falla, el cambio no se integra. La regla exige al menos 70 % de cobertura en los servicios, y están en 91,6 %.»

**¿Qué harían diferente?**
«Haríamos el piloto en una tienda real, con más semanas por fase, y le pondríamos al tomate una regla de pedido propia, distinta a la de los demás productos.»

---

## Consejos para el día de la feria

- **No lean el pendón:** señalen la sección y hablen mirando al jurado.
- **Ensayen con cronómetro.** Si se pasan de 5 minutos, recorten la sección 3 y no los resultados.
- **Prueben el QR antes de la feria.** Si el repositorio es privado, no abrirá: háganlo público o cambien el QR por el de un video.
- **Lleven el portátil con la app corriendo** y los datos de demostración cargados. Si falla, apóyense en las capturas del pendón.
- **Si no saben algo,** digan «eso no lo medimos, pero…» y respondan con lo que sí tienen. Nunca inventen una cifra.

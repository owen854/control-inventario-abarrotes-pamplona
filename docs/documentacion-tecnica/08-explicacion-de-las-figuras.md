# 8. Explicación de las figuras

**Alcance:** las 14 figuras de la documentación técnica. Para cada una se explica qué muestra, cómo se lee su notación, qué hay que fijarse en ella y qué requisitos o decisiones respalda. También se propone un párrafo para el documento del trabajo de grado.
**Fecha de corte:** 04/12/2026, con `main` en el PR #9.

Las figuras de la línea base (LB-01 a LB-04) usan datos sintéticos y se explican en el [informe de línea base](../documentacion-investigativa/02-informe-de-linea-base.md), secciones 2.3 a 2.6.

---

## 8.1 Cómo usar este documento

- Cada figura tiene cinco partes: **qué muestra**, **cómo se lee**, **en qué fijarse**, **qué respalda** y un **texto sugerido**.
- El texto sugerido se puede pegar en el trabajo de grado debajo de la figura o donde se cita. Si cambia el orden de las figuras, se ajusta el número.
- En el trabajo de grado, cada figura lleva su número, su título y la fuente «Elaboración propia».
- Las imágenes están en [`diagramas/png`](diagramas/png) para pegarlas en el documento y en [`diagramas/svg`](diagramas/svg) para ampliarlas sin perder calidad.

## 8.2 Notaciones usadas

| Notación | Figuras | Para qué sirve | Símbolos principales |
|---|---|---|---|
| BPMN 2.0 | 1 | Modelar un proceso de negocio: quién hace qué y en qué orden | Círculo = evento; rectángulo redondeado = tarea; rombo = decisión; pool y carril = participante |
| UML 2.5, casos de uso | 2 | Lo que cada usuario puede hacer con el sistema | Muñeco = actor; óvalo = caso de uso; rectángulo = límite del sistema |
| Gane y Sarson (diagrama de flujo de datos) | 3 y 4 | Por dónde entran, se guardan y salen los datos | Rectángulo con sombra = entidad externa; rectángulo redondeado con número = proceso; rectángulo abierto con código D = almacén; flecha rotulada = flujo de datos |
| Diagrama de bloques por capas | 5 | La tecnología de cada nivel del sistema | Bloques apilados = capas; flecha = petición entre niveles |
| UML 2.5, paquetes | 6 | Cómo se organiza el código | Carpeta con pestaña = paquete; flecha punteada = «depende de» |
| UML 2.5, despliegue | 7 | En qué máquina y contenedor corre cada pieza | Caja en 3D = nodo; «estereotipo» = tipo de nodo; cilindro = volumen de datos |
| Pata de gallo (Crow's Foot) | 8 | Las tablas de la base de datos y sus relaciones | Tabla con sus columnas; los extremos de cada línea indican la cardinalidad |
| UML 2.5, clases | 9 | Las clases Java que representan los datos | Caja con nombre y atributos; flecha = asociación navegable; números = multiplicidad |
| UML 2.5, máquina de estados | 10 | Los estados por los que pasa un lote | Punto negro = inicio; rectángulo redondeado = estado; flecha rotulada = transición |
| UML 2.5, secuencia | 11 y 12 | El orden de los mensajes entre componentes en un caso de uso | Línea de vida vertical; flecha continua = llamada; flecha punteada = respuesta; marcos `alt` y `loop` |
| Árbol de navegación | 13 | Las pantallas y cómo se llega a ellas | Caja = pantalla con su dirección; línea = se llega desde |
| Diagrama de flujo | 14 | El proceso de trabajo del equipo | Caja numerada = paso; rombo = decisión |

## 8.3 Relación entre las figuras

Las figuras siguen el orden de los objetivos específicos. Cada una se apoya en la anterior:

1. **Proceso actual (Fig. 1).** Muestra cómo trabaja hoy la tienda y dónde están las dificultades D-01 a D-05.
2. **Requisitos (Figs. 2 a 4).** Las dificultades se convierten en necesidades y requisitos. Los casos de uso dicen qué hace cada usuario y los diagramas de flujo de datos dicen qué datos mueve el sistema.
3. **Diseño (Figs. 5 a 13).** Muestran cómo se construyó lo que piden los requisitos:
   - la arquitectura, los paquetes y el despliegue (5 a 7);
   - los datos (8 a 10);
   - el comportamiento de los dos casos con más reglas (11 y 12);
   - las pantallas (13).
4. **Construcción (Fig. 14).** Muestra cómo el equipo integró y probó cada incremento.

---

## Figura 1. Proceso actual de control de inventarios y vencimientos

**Archivo:** `01-bpmn-proceso-actual` · **Notación:** BPMN 2.0 · **Se explica en:** [Doc. 1, §1.6](01-caracterizacion-del-proceso.md#16-diagrama-bpmn-del-proceso-actual)

**Qué muestra.** El proceso de la tienda **antes** del sistema (modelo AS-IS). Tiene tres subprocesos independientes, cada uno con su propio inicio:

- **A. Abastecimiento:** decidir el pedido, recibir la mercancía y anotarla.
- **B. Venta:** atender al cliente que pide un producto.
- **C. Control de vencimientos:** la revisión semanal de fechas.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Pool *Tienda de abarrotes* con carriles *Propietario* y *Empleado* | Quién hace cada tarea: lo que está en un carril lo hace esa persona |
| Pools *Proveedor* y *Cliente* (vacíos) | Participantes externos de «caja negra»: solo interesa lo que intercambian con la tienda, no cómo trabajan por dentro |
| Círculo verde delgado con reloj | Inicio por tiempo: *Día de pedido* (A) y *Revisión semanal* (C) |
| Círculo verde delgado con sobre | Inicio por mensaje: *El cliente pide un producto* (B) |
| Círculo doble con sobre | Espera: *Llega la mercancía*; el flujo se detiene hasta que el proveedor entrega |
| Círculo rojo grueso | Fin: *Sin pedido*, *Mercancía registrada*, *Venta realizada*, *Venta perdida* y *Revisión terminada* |
| Rectángulo redondeado | Tarea (A1 a A8, B1 a B3, C1 a C4) |
| Rombo con X | Decisión exclusiva: solo se toma un camino. Las decisiones son *¿Hay productos por reponer?*, *¿Hay existencia?* y *¿Qué se encontró?*; el cuarto rombo une los caminos de la revisión |
| Flecha continua | Orden de las tareas dentro de la tienda |
| Flecha punteada entre pools | Mensaje con un externo: *Pedido*, *Mercancía y factura*, *Solicitud* y *No hay el producto* |
| Texto con corchete y línea punteada | Anotación: las dificultades D-01 a D-05 unidas a la tarea donde ocurren |

Conteo: 14 tareas, 4 compuertas exclusivas, 9 eventos, 26 flujos de secuencia y 4 flujos de mensajes.

**En qué fijarse.**

- Casi ninguna tarea produce un registro confiable. A1, B1 y C1 son revisiones a la vista. A7 anota la entrada en un cuaderno sin lote ni fecha de vencimiento. B3 no deja ningún rastro.
- El fin *Venta perdida* es el agotamiento: el cliente se va sin el producto y nadie lo anota (D-05). Por eso hoy no se puede medir AG, y el sistema registra cada agotamiento (RF-28).
- La revisión de vencimientos ocurre una vez por semana y producto por producto (D-04). Un lote que vence justo después de la revisión puede quedar hasta siete días en el estante.
- La información pasa dos veces por escrito, del cuaderno a la hoja de cálculo (A7 y A8). Ahí se pierden datos y aparecen diferencias con lo que hay en el estante (D-02).

**Qué respalda.** Objetivo específico 1, primera parte (EDT 2.1.1). Las dificultades D-01 a D-05 llevan a las necesidades N-01 a N-08 y estas a los requisitos ([Doc. 1, §1.5](01-caracterizacion-del-proceso.md#15-necesidades-operativas-y-de-información)). El archivo [`proceso-actual.bpmn`](diagramas/proceso-actual.bpmn) permite abrir el mismo diagrama en Bizagi Modeler.

**Texto sugerido.**

> La Figura 1 modela en BPMN 2.0 el proceso actual de control de inventarios y vencimientos de la tienda, dividido en tres subprocesos: abastecimiento, venta y control de vencimientos. Los carriles separan las tareas del propietario y de los empleados, y los pools del proveedor y del cliente se representan como cajas negras porque solo interesa lo que intercambian con la tienda. Las anotaciones D-01 a D-05 ubican las dificultades encontradas. La consulta de existencias exige ir al estante. Los registros manuales no coinciden con lo físico. Las entradas no registran lote ni vencimiento. La revisión de fechas es semanal y visual. El agotamiento termina en una venta perdida que no queda registrada. Estas dificultades son el origen de las necesidades y de los requisitos del sistema.

---

## Figura 2. Casos de uso del sistema

**Archivo:** `02-casos-de-uso` · **Notación:** UML 2.5 · **Se explica en:** [Doc. 2, §2.2](02-casos-de-uso.md#22-diagrama)

**Qué muestra.** Las 20 funciones del sistema vistas desde quien las usa, y qué actor puede usar cada una.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Muñeco | Actor: *Operador (empleado)*, *Administrador (propietario)* y *Reloj del sistema* |
| Rectángulo grande | Límite del sistema: lo que está dentro lo hace el sistema |
| Óvalo | Caso de uso (CU-01 a CU-21) |
| Línea continua entre actor y óvalo | El actor usa ese caso de uso |
| Flecha con punta de triángulo hueco (arriba, del administrador al operador) | Generalización: el administrador hereda todos los casos de uso del operador |
| Flecha punteada «include» | El caso base siempre ejecuta el incluido: *Registrar venta* siempre *Asigna lotes por FEFO* |
| Flecha punteada «extend» | El caso que extiende es opcional y apunta al caso base. *Registrar ajuste* extiende *Consultar historial* en el punto «corregir un movimiento». *Registrar solicitud no atendida* extiende *Consultar alertas* cuando el producto está agotado. *Exportar a CSV* extiende los dos tipos de reportes |
| Color azul / naranja / gris | Casos del operador / solo del administrador / automático del reloj. CU-19, CU-20 y CU-21 van en blanco porque no los inicia un actor directamente, sino desde otro caso |

**En qué fijarse.**

- El administrador no tiene líneas hacia CU-01 a CU-10 porque los hereda por la generalización. Así el diagrama no repite diez líneas.
- *Marcar lotes vencidos* (CU-18) no lo inicia una persona. Lo dispara el reloj todos los días a las 00:05.
- El control de acceso por perfil (RF-02) y el registro de agotamientos (RF-28) no aparecen como óvalos. Aplican a todos los casos de uso, no son una función que el usuario pida.

**Qué respalda.** Objetivo específico 1, segunda parte (EDT 3.1.1). Cada caso de uso apunta a sus RF en la [lista de casos de uso](02-casos-de-uso.md#23-lista-de-casos-de-uso), y los RF están en [`REQUISITOS.md`](../REQUISITOS.md).

**Texto sugerido.**

> La Figura 2 presenta el diagrama de casos de uso del sistema. El operador registra entradas, ventas y bajas y consulta existencias, lotes, historial, alertas y reportes. El administrador hereda esas funciones y además gestiona usuarios, catálogo, configuración, ajustes, carga inicial y los reportes de bajas e indicadores. Un tercer actor, el reloj del sistema, dispara cada día el marcado de lotes vencidos. La relación «include» indica que toda venta asigna los lotes por FEFO (primero en vencer, primero en salir). Las relaciones «extend» muestran funciones opcionales: la exportación a CSV, la corrección de un movimiento mediante un ajuste y el registro de un cliente que pidió un producto agotado, dato que necesita el indicador AG.

---

## Figura 3. Diagrama de contexto (DFD nivel 0)

**Archivo:** `03-dfd-nivel-0` · **Notación:** Gane y Sarson · **Se explica en:** [Doc. 3, §3.1](03-flujo-de-datos.md#31-diagrama-de-contexto-nivel-0)

**Qué muestra.** El sistema completo como un solo proceso (0) y los datos que intercambia con sus tres entidades externas.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Rectángulo con sombra | Entidad externa: *Operador (empleado)*, *Administrador (propietario)* y *Reloj del sistema* |
| Rectángulo redondeado con el número 0 | El sistema como un todo |
| Flecha hacia el proceso | Dato que entra al sistema |
| Flecha desde el proceso | Dato que sale del sistema |

| Entidad | Entrega | Recibe |
|---|---|---|
| Operador | Credenciales; entradas, ventas y bajas; criterios de búsqueda | Existencias, lotes, alertas y reportes |
| Administrador | Datos de usuarios y catálogo; ajustes, umbral y carga inicial (CSV) | Reportes de bajas e indicadores PV/AG; archivos CSV y contraseñas temporales |
| Reloj | Fecha del día (tarea de las 00:05) | — |

**En qué fijarse.**

- No hay clientes ni proveedores. El sistema no les vende ni les pide nada directamente; los datos de una venta o de una entrega los digita el operador.
- Del administrador solo aparecen sus flujos propios. Lo que hace como operador ya está del lado izquierdo, como aclara la nota al pie.

**Qué respalda.** Delimita el alcance del sistema (EDT 3.1.1): qué entra, qué sale y con quién habla. Es coherente con los actores de la Figura 2.

**Texto sugerido.**

> La Figura 3 muestra el diagrama de contexto del sistema en notación de Gane y Sarson. El sistema se representa como un único proceso que intercambia datos con tres entidades externas. El operador entrega credenciales, movimientos y criterios de consulta, y recibe existencias, lotes, alertas y reportes. El administrador entrega datos de usuarios y catálogo, ajustes y la carga inicial, y recibe los reportes de bajas, los indicadores PV y AG, los archivos CSV y las contraseñas temporales. El reloj del sistema entrega la fecha del día para marcar los lotes vencidos.

---

## Figura 4. DFD nivel 1

**Archivo:** `04-dfd-nivel-1` · **Notación:** Gane y Sarson · **Se explica en:** [Doc. 3, §3.2](03-flujo-de-datos.md#32-nivel-1)

**Qué muestra.** El proceso 0 de la Figura 3 abierto en siete procesos (1.0 a 7.0), con los seis almacenes de datos (D1 a D6) que leen o escriben.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Rectángulo redondeado con número | Proceso: 1.0 Autenticar, 2.0 Catálogo, 3.0 Registrar movimientos, 4.0 Consultar, 5.0 Alertas, 6.0 Reportes e indicadores, 7.0 Marcar vencidos |
| Rectángulo abierto con código D | Almacén de datos: D1 Usuarios, D2 Catálogo, D3 Lotes, D4 Movimientos, D5 Eventos de agotamiento, D6 Parámetros |
| Flecha hacia el almacén | El proceso escribe |
| Flecha desde el almacén | El proceso lee |
| Flecha de doble punta | El proceso lee y escribe (por ejemplo, 3.0 con D3 *lote y existencia*) |
| Raya en la esquina de una entidad o junto al código de un almacén | Ese elemento aparece repetido en el diagrama (regla de Gane y Sarson para no cruzar líneas) |

**En qué fijarse.**

- Solo 3.0 escribe movimientos (D4) y cambia la existencia de los lotes (D3). 7.0 también escribe en D3, pero solo para cambiar el estado a `VENCIDO`.
- D5 lo llena 3.0 a través del disparador de la base, no el usuario. Por eso la flecha dice *evento (disparador)*.
- Los procesos de consulta (4.0, 5.0 y 6.0) solo tienen flechas que salen de los almacenes: leen y no escriben.
- 6.0 recibe del administrador el *periodo y línea base* y calcula PV con D4 (movimientos) y AG con D5 (eventos).

**Qué respalda.** Diseño del flujo de información (EDT 3.1.1 y 3.2.1). Cada proceso lista sus RF en la [tabla de procesos](03-flujo-de-datos.md#procesos). Los almacenes coinciden con las tablas de la Figura 8.

**Texto sugerido.**

> La Figura 4 descompone el sistema en siete procesos y seis almacenes de datos. El registro de movimientos (3.0) es el único proceso que modifica las existencias. Cada entrada, venta, baja o ajuste queda en el almacén de movimientos y actualiza el lote correspondiente. Cuando un producto se queda sin existencia, la base de datos abre un evento de agotamiento. Los procesos de consulta, alertas y reportes solo leen los almacenes. El marcado diario de lotes vencidos (7.0) cambia únicamente el estado de los lotes. Con esta separación, las existencias solo cambian por un movimiento registrado y con autor.

---

## Figura 5. Arquitectura tecnológica

**Archivo:** `05-arquitectura` · **Notación:** diagrama de bloques por capas · **Se explica en:** [Doc. 4, §4.1](04-diseno-del-sistema.md#41-arquitectura-tecnológica)

**Qué muestra.** Las tres partes del sistema y la tecnología de cada capa:

- **Cliente:** el navegador y la interfaz.
- **Servidor de aplicaciones:** Caddy y la aplicación Spring Boot.
- **Base de datos:** PostgreSQL 16.

**Cómo se lee.**

- Los tres recuadros punteados son los niveles: capa cliente, servidor de aplicaciones y servidor de base de datos.
- Se lee de izquierda a derecha, siguiendo una petición. El navegador llama por HTTPS (puerto 443) a Caddy. Caddy la pasa por HTTP (8080) a la aplicación, que consulta la base por JDBC (5432).
- Dentro de la aplicación, las capas se apilan en el orden en que se llaman: presentación (Thymeleaf), control (Spring MVC), negocio (servicios con `@Transactional`) y persistencia (Spring Data JPA, Hibernate y Flyway).
- La caja vertical *Seguridad* (Spring Security) cruza todas las capas porque revisa cada petición antes de que llegue al controlador.
- La nota al pie aclara que en el entorno local no hay Caddy: la aplicación atiende en el 8080 y PostgreSQL corre en Docker en el puerto 5433.

**En qué fijarse.**

- Es un **monolito por capas**: una sola aplicación que genera las páginas en el servidor. Se eligió por el tamaño del problema: tres usuarios en una tienda, un equipo de tres personas y 16 semanas. También por la conexión móvil de la tienda (RNF-11).
- La base de datos no es solo almacenamiento. Tiene disparadores y una función que protegen las existencias aunque se use otra herramienta para escribir en ella.
- Todas las fechas se guardan en UTC y se muestran en hora de Colombia (RNF-12).

**Qué respalda.** EDT 3.2.1 y las decisiones de [`ARQUITECTURA.md`](../ARQUITECTURA.md). Requisitos RNF-03 (diseño adaptable), RNF-04 y RNF-05 (HTTPS y seguridad), RNF-11 (páginas livianas) y RNF-13 (software libre).

**Texto sugerido.**

> La Figura 5 resume la arquitectura tecnológica. Se trata de una aplicación web monolítica organizada por capas, con las páginas generadas en el servidor. El navegador del computador o del teléfono se conecta por HTTPS a un proxy inverso (Caddy), que entrega la petición a la aplicación Spring Boot. La aplicación separa presentación, control, lógica de negocio y persistencia, con Spring Security como capa transversal. Los datos se guardan en PostgreSQL 16, que además aplica disparadores para mantener la coherencia de las existencias. La elección responde al tamaño del problema (tres usuarios y una tienda), al tiempo disponible y a la conexión móvil de la tienda, que exige páginas livianas.

---

## Figura 6. Paquetes

**Archivo:** `06-paquetes` · **Notación:** UML 2.5 · **Se explica en:** [Doc. 4, §4.2](04-diseno-del-sistema.md#42-paquetes)

**Qué muestra.** Cómo está organizado el código de `com.tienda.inventario`: cada paquete, las clases que contiene y de qué otros paquetes depende.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Carpeta con pestaña | Paquete; dentro van sus clases principales |
| Carpetas azules | Las cuatro capas del sistema: `controller`, `service`, `repository` y `model` |
| Carpetas grises | Recursos que no son clases Java: `templates` (Thymeleaf) y `resources/db` (migraciones) |
| Flecha punteada | «Depende de»: el paquete de origen usa al de destino |

**En qué fijarse.**

- Las dependencias van en un solo sentido, de arriba abajo: `controller` → `service` → `repository` → `model`. Ninguna flecha sube. Así se puede cambiar la presentación sin tocar la lógica de negocio.
- Los controladores usan servicios y DTO, pero nunca repositorios. Toda la lógica y las transacciones están en `service`.
- `scheduler` (la tarea diaria) y `security` también pasan por `service`, no van directo a la base.
- `model` *valida el esquema* de `resources/db`. Hibernate solo comprueba que las entidades coincidan con las tablas que creó Flyway; nunca crea ni cambia tablas.

**Qué respalda.** Las reglas de capas de `ARQUITECTURA.md` y RNF-08 (mantenibilidad). La regla de diseño de cada paquete está en la [tabla de paquetes](04-diseno-del-sistema.md#42-paquetes).

**Texto sugerido.**

> La Figura 6 muestra los paquetes del sistema y sus dependencias. Las dependencias van en un solo sentido: los controladores llaman a los servicios, los servicios usan los repositorios y estos trabajan sobre las entidades del modelo. Los controladores no acceden a la base de datos, y todas las transacciones están en la capa de servicios. La tarea programada y el módulo de seguridad también delegan en los servicios. Las entidades solo validan el esquema que crean las migraciones versionadas. Esta organización facilita las pruebas y permite cambiar una capa sin afectar a las demás.

---

## Figura 7. Despliegue

**Archivo:** `07-despliegue` · **Notación:** UML 2.5 · **Se explica en:** [Doc. 4, §4.3](04-diseno-del-sistema.md#43-despliegue)

**Qué muestra.** Dónde corre cada parte en producción y cómo se comunican las partes.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Caja en 3D con «dispositivo», «servidor» o «servicio» | Nodo: una máquina o un servicio externo |
| Caja en 3D con «contenedor» dentro del servidor | Contenedor Docker: `caddy`, `app` y `db` |
| Cilindro | Volumen: datos que sobreviven si el contenedor se reconstruye |
| Línea continua rotulada | Conexión con su protocolo y puerto: HTTPS 443, HTTP 8080 (red interna) y JDBC 5432 |
| Flecha punteada | Dependencia o acción ocasional: pedir el certificado (ACME), el respaldo con `pg_dump`, `git push` y despliega |

**En qué fijarse.**

- Solo `caddy` tiene puertos abiertos hacia afuera (80 y 443). La aplicación y la base solo se ven dentro de la red interna de Docker.
- Caddy pide y renueva por sí mismo el certificado HTTPS a Let's Encrypt.
- Los datos (`datos-postgres-produccion`) y los certificados (`certificados-caddy`) están en volúmenes. Un `cron` saca una copia diaria con `pg_dump` y guarda 30 días (RNF-10).
- El equipo sube el código a GitHub, donde GitHub Actions lo prueba. El despliegue se hace con el comando de la nota al pie.
- El servidor dice «en la nube» porque el proveedor de alojamiento aún no se ha elegido ([`ARQUITECTURA.md`](../ARQUITECTURA.md) §10).

**Qué respalda.** RNF-04 (disponible por HTTPS durante el piloto), RNF-05 (seguridad), RNF-09 (imagen Docker con variables de entorno) y RNF-10 (respaldo). Los pasos están en [`PUESTA_EN_MARCHA.md`](../PUESTA_EN_MARCHA.md).

**Texto sugerido.**

> La Figura 7 presenta el diagrama de despliegue en producción. Un servidor Linux con Docker Compose ejecuta tres contenedores: Caddy como proxy inverso con HTTPS automático, la aplicación Spring Boot con Java 17 y PostgreSQL 16. Solo Caddy expone puertos hacia Internet; la aplicación y la base de datos se comunican por una red interna. Los datos y los certificados se guardan en volúmenes persistentes. Una tarea programada hace un respaldo diario de la base y conserva los últimos 30 días. El código se versiona en GitHub, donde la integración continua lo compila y prueba antes de desplegarlo.

---

## Figura 8. Modelo entidad-relación

**Archivo:** `08-modelo-entidad-relacion` · **Notación:** pata de gallo (Crow's Foot) · **Se explica en:** [Doc. 5, §5.1](05-modelo-de-datos.md#51-modelo-entidad-relación)

**Qué muestra.** Las 8 tablas de la base de datos con sus columnas, tipos, restricciones y relaciones.

**Cómo se lee.**

| Símbolo | Significado |
|---|---|
| PK / FK | Clave primaria / clave foránea |
| NN / UQ / CK | Obligatorio / único / restricción de verificación (por ejemplo `≥ 0`, `> 0` o una lista de valores) |
| IDENTITY | La base genera el número |
| ─┼┼ (dos rayas) | Uno y solo uno |
| ─○┼ (círculo y raya) | Cero o uno |
| ─┼< (raya y pata de gallo) | Uno o muchos |
| ─○< (círculo y pata de gallo) | Cero o muchos |

Cada relación se lee desde un extremo hacia el otro. Por ejemplo, en *producto — tiene — lote* el lado de `producto` tiene dos rayas y el de `lote` tiene círculo y pata de gallo. Se lee así: «cada lote pertenece a un solo producto, y un producto puede tener cero o muchos lotes».

**En qué fijarse.**

- `lote — registra — movimiento` es **uno a uno o muchos**: un lote nunca existe sin al menos su movimiento `ENTRADA`.
- `movimiento — corrige — movimiento` es una relación de la tabla consigo misma. Un ajuste puede apuntar (cero o uno) al movimiento que corrige. Así se corrigen errores sin borrar ni editar nada (RN-06).
- `proveedor` se relaciona dos veces. Como *suministra*, es el proveedor habitual del producto. Como *entrega*, es el proveedor del lote. Las dos relaciones son opcionales.
- `evento_agotamiento` guarda el inicio y el fin de cada periodo sin existencia, con `fin ≥ inicio`, y cuántos clientes pidieron el producto sin poder comprarlo (`solicitudes_no_atendidas`, migración V4). De aquí sale el indicador AG: solo cuentan los eventos de productos de alta rotación con al menos una solicitud.
- `parametro_sistema` no se relaciona con nada. Guarda configuración, como los días de anticipación de las alertas.
- Las cantidades son `NUMERIC(12,2)` para vender a granel en kg o libras. Los precios son `NUMERIC(12,0)` porque el peso colombiano no usa decimales.

**Qué respalda.** EDT 3.2.2 (modelo de datos y script SQL). El script versionado está en [`V1__esquema_inicial.sql`](../../src/main/resources/db/migration/V1__esquema_inicial.sql) y el completo en [`base-de-datos/inventario_completo.sql`](../../base-de-datos/inventario_completo.sql).

**Texto sugerido.**

> La Figura 8 presenta el modelo entidad-relación en notación de pata de gallo. El modelo tiene ocho tablas. El catálogo lo forman categorías, proveedores y productos. Cada entrada de mercancía crea un lote con su fecha de vencimiento y su existencia. Toda variación de existencias queda en la tabla de movimientos, que funciona como libro mayor: cada fila registra el tipo, la cantidad, el usuario y la fecha y hora. Los errores se corrigen con un ajuste que referencia el movimiento original, sin modificar ni borrar registros. La tabla de eventos de agotamiento guarda el inicio y el fin de cada periodo sin existencia, que es la base del indicador AG. Las restricciones de la base impiden cantidades negativas y estados inválidos.

---

## Figura 9. Clases del dominio

**Archivo:** `09-clases-del-dominio` · **Notación:** UML 2.5 · **Se explica en:** [Doc. 5, §5.3](05-modelo-de-datos.md#53-clases-del-dominio)

**Qué muestra.** Las 8 clases Java (entidades JPA) que representan las tablas de la Figura 8, sus atributos con tipo Java y las 4 enumeraciones.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Caja con nombre y atributos | Clase. El signo `-` indica atributo privado. El compartimento de abajo, vacío, es el de métodos: no se dibujan porque las entidades solo tienen acceso a sus datos |
| Flecha con punta abierta | Asociación navegable en un solo sentido: la clase de origen conoce a la de destino, no al revés |
| Texto en cursiva junto a la flecha | Nombre del atributo que guarda la asociación, por ejemplo `producto` o `movimientoOrigen` |
| `1`, `0..1`, `*`, `1..*` | Multiplicidad: uno, cero o uno, cero o muchos, uno o muchos |
| Caja gris con «enumeration» | Lista cerrada de valores: `Rol`, `UnidadMedida`, `EstadoLote` y `TipoMovimiento` |

**En qué fijarse.**

- Todas las flechas van del hijo al padre (de `Lote` a `Producto`, de `Movimiento` a `Usuario`). Un producto no carga en memoria todos sus lotes; los lotes se piden con una consulta cuando se necesitan.
- `Lote` tiene el atributo `version`, que permite detectar si dos personas modifican el mismo lote al mismo tiempo (RNF-07).
- `TipoMovimiento` tiene los 7 tipos de RN-08. `EstadoLote` tiene los 4 estados de la Figura 10.
- La nota indica que las enumeraciones se guardan como texto y que las asociaciones son `@ManyToOne` de carga diferida.

**Qué respalda.** EDT 3.2.2. Es el puente entre el modelo de datos (Fig. 8) y el código del paquete `model` (Fig. 6).

**Texto sugerido.**

> La Figura 9 muestra el diagrama de clases del dominio. Cada clase corresponde a una tabla del modelo de datos y cada atributo a una columna, con su tipo en Java. Las asociaciones son navegables en un solo sentido, del elemento dependiente hacia el principal (por ejemplo, del lote al producto). Así cada consulta carga solo los datos que necesita. Las enumeraciones fijan los valores posibles de perfil de usuario, unidad de medida, estado del lote y tipo de movimiento, y se guardan como texto para que los datos sean legibles. El atributo de versión del lote permite controlar la concurrencia cuando dos usuarios operan sobre el mismo lote.

---

## Figura 10. Estados del lote

**Archivo:** `10-estados-del-lote` · **Notación:** UML 2.5 (máquina de estados) · **Se explica en:** [Doc. 5, §5.4](05-modelo-de-datos.md#54-ciclo-de-vida-del-lote)

**Qué muestra.** Los cuatro estados de un lote y los eventos que lo hacen pasar de uno a otro.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Punto negro | Inicio: el lote nace al *registrar entrada* |
| Rectángulo redondeado | Estado, con una línea que dice qué significa |
| Flecha rotulada | Transición: el evento que cambia el estado |
| Texto entre corchetes | Condición que debe cumplirse: `[vencimiento < hoy]` |
| Flecha que sale y vuelve al mismo estado | El evento no cambia el estado (venta, baja o ajuste parcial) |

| Estado | Color | Significado |
|---|---|---|
| `VIGENTE` | Azul | Tiene existencia y se puede vender |
| `AGOTADO` | Gris | Quedó en 0 por ventas o por un ajuste negativo |
| `DADO_DE_BAJA` | Rojo | Quedó en 0 por bajas |
| `VENCIDO` | Naranja | La fecha ya pasó; solo admite baja por vencimiento |

**En qué fijarse.**

- Solo el administrador saca un lote de `AGOTADO` o `DADO_DE_BAJA`, con un ajuste positivo.
- De `VENCIDO` solo se sale con una baja por vencimiento. No se puede vender (RN-03) y no vuelve a `VIGENTE`.
- No hay estado final. Un lote en 0 se conserva para el historial y los reportes, porque los movimientos no se borran.
- La nota explica quién cambia los estados. Los cambia el disparador `tg_movimiento_aplicar` al registrar cada movimiento, y la función `marcar_lotes_vencidos`, que llama la tarea diaria. Un lote con fecha pasada no se vende aunque la tarea no haya corrido.

**Qué respalda.** RN-03 y RN-09, RF-22 (marcar vencidos) y RF-18 (ajustes).

**Texto sugerido.**

> La Figura 10 describe el ciclo de vida de un lote mediante un diagrama de estados. Un lote nace vigente al registrar la entrada y puede pasar a agotado, cuando las ventas o un ajuste dejan su existencia en cero, o a dado de baja, cuando lo dejan en cero las bajas. Si su fecha de vencimiento pasa, la tarea diaria lo marca como vencido. Desde ese momento solo admite bajas por vencimiento y no participa en ventas. Únicamente el administrador puede devolver un lote agotado o dado de baja al estado vigente, mediante un ajuste positivo. Los cambios de estado los aplica la base de datos con cada movimiento, de modo que no dependen de que la aplicación lo recuerde.

---

## Figura 11. Secuencia: registrar venta (FEFO)

**Archivo:** `11-secuencia-registrar-venta` · **Notación:** UML 2.5 · **Se explica en:** [Doc. 4, §4.5](04-diseno-del-sistema.md#45-interacción-entre-componentes)

**Qué muestra.** Paso a paso, qué componentes participan en una venta y en qué orden, desde que el operador escribe la cantidad hasta que ve la venta registrada.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Columnas con línea vertical punteada | Líneas de vida, de izquierda a derecha: Operador, Navegador, `MovimientoController`, `MovimientoService`, `InventarioService`, `LoteRepository`, `MovimientoRepository` y PostgreSQL |
| Flecha continua | Llamada o petición |
| Flecha punteada | Respuesta |
| Flecha que sale y vuelve a la misma línea | Acción interna (aquí, los disparadores de la base) |
| Nota amarilla | Aclaración: desde ahí todo ocurre en una sola transacción |
| Marco `alt` | Alternativa: se ejecuta solo una de sus partes, según la condición entre corchetes |
| Marco `loop` | Repetición: se ejecuta una vez por cada lote del plan FEFO |

El tiempo corre de arriba hacia abajo.

**En qué fijarse.**

- La venta tiene **dos fases**:
  - **Vista previa (GET).** El sistema calcula de qué lotes saldrá la venta, en orden FEFO, y se lo muestra al operador. No modifica nada.
  - **Confirmación (POST con token CSRF).** El servicio abre una transacción, bloquea los lotes con `SELECT … FOR UPDATE` y vuelve a calcular el plan. Así, dos ventas al mismo tiempo no pueden vender la misma unidad.
- En el `alt`, si la existencia no alcanza, se lanza `ExistenciaInsuficienteException` y no se registra nada.
- Si alcanza, el `loop` guarda un movimiento `SALIDA_VENTA` por cada lote, todos con la misma referencia. En la base:
  - `tg_movimiento_aplicar` descuenta cada lote y lo deja `AGOTADO` si llega a 0;
  - `tg_lote_evento_agotamiento` abre un evento si el producto queda sin existencia.
- La respuesta final es una redirección (302). Si el usuario recarga la página, la venta no se repite (patrón POST-redirect-GET).

**Qué respalda.** RF-13 (venta), RN-01 (FEFO), RN-02 (sin existencias negativas), RF-28 (registro de agotamientos), RNF-05 (CSRF) y RNF-07 (transacción y concurrencia).

**Texto sugerido.**

> La Figura 11 detalla la interacción entre componentes al registrar una venta. Primero, el sistema calcula una vista previa con los lotes que se descontarán en orden FEFO, sin modificar datos. Cuando el operador confirma, el servicio abre una transacción, bloquea esos lotes en la base de datos y vuelve a calcular el plan. Así se evita que dos ventas simultáneas descuenten las mismas unidades. Si la existencia no alcanza, la venta se rechaza completa. Si alcanza, se registra un movimiento por cada lote afectado. Los disparadores de la base descuentan las cantidades, actualizan el estado del lote y registran el agotamiento si el producto queda sin existencia.

---

## Figura 12. Secuencia: registrar entrada

**Archivo:** `12-secuencia-registrar-entrada` · **Notación:** UML 2.5 · **Se explica en:** [Doc. 4, §4.5](04-diseno-del-sistema.md#45-interacción-entre-componentes)

**Qué muestra.** Cómo se registra la llegada de mercancía y cómo nace un lote.

**Cómo se lee.** Igual que la Figura 11. Las líneas de vida son Operador, Navegador, `MovimientoController`, `MovimientoService`, `LoteRepository`, `MovimientoRepository` y PostgreSQL.

**En qué fijarse.**

- La validación (`validarEntrada`) se hace antes de guardar nada y revisa todo el formulario:
  - la fecha de vencimiento es obligatoria si el producto es perecedero;
  - la fecha no puede ser anterior a hoy;
  - el proveedor debe estar activo.
- En el `alt`, si hay errores, se devuelven todos a la vez, cada uno junto a su campo.
- Si los datos son válidos, ocurren dos inserciones:
  - primero el lote, **con existencia 0**;
  - luego el movimiento `ENTRADA` por la cantidad recibida.
- La cantidad no la escribe la aplicación: la suma el disparador `tg_movimiento_aplicar`. Así la existencia del lote siempre es igual a la suma de sus movimientos.
- Si el producto estaba agotado, `tg_lote_evento_agotamiento` cierra el evento abierto. Con esa hora de cierre se calcula cuánto duró el agotamiento.

**Qué respalda.** RF-10 y RF-12 (entrada con lote y vencimiento), RF-28 (cierre del agotamiento) y RNF-07 (existencia igual a la suma de movimientos). Atiende la dificultad D-03 de la Figura 1: las entradas no registraban lote ni fecha.

**Texto sugerido.**

> La Figura 12 muestra la secuencia para registrar una entrada de mercancía. El servicio valida el formulario completo antes de guardar: fecha de vencimiento obligatoria para los perecederos, fecha no anterior al día actual y proveedor activo. Si hay errores, los devuelve todos a la vez. Si los datos son válidos, crea el lote con existencia cero y registra el movimiento de entrada. Un disparador de la base suma la cantidad al lote y, si el producto estaba agotado, cierra el evento de agotamiento. De esta forma, la existencia de cada lote coincide siempre con la suma de sus movimientos.

---

## Figura 13. Mapa de navegación

**Archivo:** `13-mapa-de-navegacion` · **Notación:** árbol de navegación · **Se explica en:** [Doc. 4, §4.4](04-diseno-del-sistema.md#44-navegación-e-interfaces)

**Qué muestra.** Todas las pantallas del sistema, su dirección web y cómo se llega a cada una desde el inicio de sesión.

**Cómo se lee.**

| Símbolo | Significado en esta figura |
|---|---|
| Caja con nombre y ruta | Pantalla; la ruta es la dirección que se ve en el navegador, por ejemplo `/movimientos/venta` |
| Caja de encabezado (azul o naranja) | Sección del menú: Operación, Consultas, Reportes, Administración y Cuenta |
| Línea continua | Se llega desde la pantalla de arriba |
| Línea punteada | Camino condicional o enlace secundario |
| ★ y color naranja | Solo para el administrador |

**En qué fijarse.**

- Desde el inicio de sesión hay dos caminos:
  - con una **clave temporal**, el usuario debe cambiar la contraseña antes de entrar al panel;
  - con su **clave definitiva**, va directo al panel de inicio.
- El aviso de privacidad es público (Ley 1581 de 2012).
- El operador no ve la sección Administración ni los reportes de bajas e indicadores. Si escribe esas direcciones a mano, el servidor le niega el acceso.
- Operación tiene una pantalla por cada movimiento: venta, entrada y baja (RNF-01).
- La nota al pie describe tres cosas más:
  - en el teléfono, una barra inferior lleva a Inicio, Venta, Entrada y Alertas;
  - desde una alerta de lote vencido se abre la baja ya diligenciada;
  - desde el historial, *Corregir* abre el ajuste.

**Qué respalda.** EDT 3.2.3 (diseño de interfaz), RF-02 (acceso por perfil), RNF-01 (una pantalla por operación) y RNF-03 (teléfono desde 360 px).

**Texto sugerido.**

> La Figura 13 presenta el mapa de navegación del sistema. Después de iniciar sesión, el usuario llega a un panel con las alertas y el resumen del día. Desde ahí accede a cinco secciones: operación (venta, entrada y baja), consultas, reportes, administración y cuenta. Las opciones marcadas con estrella son exclusivas del administrador, y el servidor bloquea el acceso del operador aunque escriba la dirección. Cada movimiento se registra en una sola pantalla. En el teléfono, una barra inferior da acceso directo a las cuatro acciones más frecuentes. Además, algunos atajos llevan de una alerta de vencimiento a la baja ya diligenciada.

---

## Figura 14. Flujo de construcción e integración continua

**Archivo:** `14-integracion-continua` · **Notación:** diagrama de flujo · **Se explica en:** [Doc. 6, §6.4](06-construccion-e-integracion.md#64-integración-continua)

**Qué muestra.** La forma de trabajo del equipo, de una historia de usuario a producción, y la línea de tiempo de los nueve incrementos integrados en `main`.

**Cómo se lee.**

- Los pasos 1 a 4 se leen en la fila de arriba, de izquierda a derecha: historia de usuario, rama de trabajo, commits y pull request. Desde el paso 5 se baja y se sigue de derecha a izquierda.
- El paso 5 (verde) es lo que hace GitHub Actions en cada pull request:
  - compilar;
  - ejecutar las 216 pruebas, con PostgreSQL 16 en Testcontainers;
  - exigir al menos 70 % de cobertura de líneas en `service` con JaCoCo.
- El rombo amarillo pregunta *¿Pasan las pruebas y la revisión?*:
  - **No:** se corrige en la misma rama y se vuelve a los commits.
  - **Sí:** sigue la revisión y el merge (6) y el despliegue (7, naranja).
- La línea de tiempo de abajo muestra los PR #1 a #9, del 23/11 al 04/12, con lo que integró cada uno y su sprint.

**En qué fijarse.**

- Nadie trabaja directamente sobre `main`. Todo entra por un pull request que otro integrante revisa.
- La integración se detiene sola si una prueba falla o si baja la cobertura.
- Los incrementos siguen el orden de los sprints: esqueleto y esquema, usuarios y catálogo (S1), productos y entradas (S2), ventas, bajas y alertas (S3), reportes y carga inicial (S4). Después vienen el cierre, la producción con HTTPS y el entorno local.

**Qué respalda.** Objetivo específico 3 (EDT 4.1.1 y 4.2.1 a 4.2.5), RNF-08 (cobertura) y la [definición de terminado](06-construccion-e-integracion.md#66-definición-de-terminado).

**Texto sugerido.**

> La Figura 14 resume el proceso de construcción e integración continua. Cada historia de usuario se desarrolla en una rama propia, con commits que citan los requisitos que atienden, y se integra mediante un pull request. En cada pull request, GitHub Actions compila el proyecto y ejecuta 216 pruebas unitarias, web y de integración sobre PostgreSQL 16. También verifica que la cobertura de la capa de servicios no baje del 70 %. Si algo falla, el cambio se corrige en la misma rama. Si pasa la verificación y la revisión de otro integrante, se integra en la rama principal y se despliega. La línea de tiempo muestra los nueve incrementos integrados entre el 23 de noviembre y el 4 de diciembre.

---

## 8.4 Cómo actualizar este documento

Si una figura cambia, se corrige en [`diagramas/generar_diagramas.py`](diagramas/generar_diagramas.py), se vuelve a generar y se revisa aquí su explicación. Hay que revisar sobre todo los conteos, los nombres de las clases y los números de requisito. Las figuras se generan así:

```powershell
python docs/documentacion-tecnica/diagramas/generar_diagramas.py
```

# Manual de usuario

**Sistema de control de existencias y vencimientos · Tienda de abarrotes, Pamplona**
Paquete 5.2.2 (manual y capacitación). Para el propietario (perfil **Administrador**) y los empleados (perfil **Operador**).

---

## 1. Antes de empezar

- El sistema se abre en el navegador (Chrome o Edge) del computador o del teléfono Android, en la dirección que entregue el equipo del proyecto.
- Hay dos perfiles:
  - **Operador**: registra entradas, ventas y bajas, y consulta existencias, alertas, movimientos y los reportes de existencias y de próximos a vencer.
  - **Administrador**: además gestiona usuarios, categorías, proveedores y productos. También hace ajustes de inventario y la carga inicial, cambia la configuración y ve los reportes de bajas y de indicadores del piloto.
- **Cantidades:** se escriben con coma decimal (`2,5` kg).
- **Fechas:** se muestran como `dd/mm/aaaa`.
- **Pesos:** se escriben sin decimales; puedes usar punto de miles (`4.500`).

## 2. Ingresar al sistema

1. Escribe tu **usuario** y tu **contraseña**, y pulsa **Ingresar**.
2. La primera vez, el sistema te pide **cambiar la contraseña temporal**: escribe la actual y la nueva (mínimo 8 caracteres) dos veces.
3. Para salir, usa **Cerrar sesión**, arriba a la derecha. Si no usas el sistema durante 30 minutos, la sesión se cierra sola por seguridad.

¿Olvidaste la contraseña? Pídele al administrador que la restablezca (sección 6.1).

## 3. Cómo moverse

- **Computador:** el menú está a la izquierda, con las secciones Operación, Consultas y Administración (esta última solo para el administrador).
- **Teléfono:** el botón **☰** abre el menú. La barra inferior tiene los accesos rápidos: Inicio, Venta, Entrada y Alertas.
- **Contador de alertas:** el número rojo junto a **Alertas** indica cuántas hay pendientes.
- **Inicio:** muestra los productos agotados, los que están bajo el mínimo, los lotes que vencen en los próximos días, los vencidos con existencia, los lotes que vencen esta semana y los últimos movimientos.

## 4. Operación diaria

### 4.1 Registrar entrada (compra de mercancía)

Cada entrada crea un **lote**, es decir, las unidades que llegaron juntas con la misma fecha de vencimiento.

1. Menú **Registrar entrada**.
2. Elige el **producto**. La unidad de medida aparece junto a la cantidad.
3. Escribe la **cantidad**.
4. Escribe la **fecha de vencimiento**. Es obligatoria si el producto es perecedero y no puede ser anterior a hoy.
5. Opcional: código de lote (si no lo escribes, el sistema genera uno), proveedor, costo unitario y observación.
6. Pulsa **Guardar entrada**. El mensaje verde confirma el lote creado.

### 4.2 Registrar venta

El sistema descuenta primero del lote que vence antes (**FEFO**). No tienes que elegir el lote.

1. Menú **Registrar venta**, o **Venta** en el teléfono.
2. Busca el producto por nombre o código y tócalo.
3. Ajusta la cantidad con **−** y **+** o escríbela.
4. Revisa **"Así se descontará"**: muestra de qué lotes saldrá la venta.
5. Pulsa **Confirmar venta**.

Los lotes vencidos no se venden. Si no hay existencia suficiente, el sistema avisa cuántas unidades quedan.

### 4.3 Registrar baja (mercancía que no se vendió)

1. Menú **Registrar baja**.
2. Elige el producto y el **lote**. Cada lote muestra su vencimiento y su existencia.
3. Elige el **motivo**:
   - **Vencimiento**: el producto venció. Un lote vencido solo admite este motivo.
   - **Daño**: roto, abierto o en mal estado.
   - **Otro**: hay que describir el motivo en la observación.
4. Escribe la cantidad y pulsa **Registrar baja**.

Desde una alerta de lote vencido, el botón **Registrar baja** abre el formulario ya diligenciado.

> **Importante para el piloto:** registra **todas** las bajas por vencimiento el mismo día y con el motivo correcto. Con ellas se calcula el indicador de pérdidas por vencimiento (PV).

### 4.4 Alertas

- **Stock:** productos agotados o con existencia igual o menor a su stock mínimo. El botón **Registrar entrada** lleva a la compra.
- **Un cliente lo pidió:** si un cliente pide un producto **agotado** y no se le puede vender, oprime este botón en la alerta del producto, una vez por cliente. La alerta muestra cuántos clientes quedaron sin atender en ese agotamiento. Con este dato se calcula el indicador AG: un agotamiento sin solicitudes no cuenta.
- **Vencimiento:** lotes que vencen dentro del número de días configurado (7 por defecto) y lotes ya vencidos.
- Los filtros permiten ver, por ejemplo, solo los agotados o solo los vencidos.
- Cada noche el sistema marca como vencidos los lotes cuya fecha ya pasó.

### 4.5 Consultas

- **Existencias:** existencia actual de cada producto frente a su stock mínimo. **Ver lotes** abre el detalle.
- **Productos:** catálogo con búsqueda y filtro por categoría. El detalle muestra los lotes en orden FEFO (el primero es el que sale en la próxima venta).
- **Movimientos:** historial de entradas, ventas, bajas y ajustes, filtrable por fechas, producto, tipo y usuario. Los movimientos **no se editan ni se borran**: los errores se corrigen con un ajuste (sección 6.5).

## 5. Reportes

Menú **Reportes**. Cada reporte tiene filtros y el botón **Exportar CSV**, que descarga un archivo que se abre directamente en Excel.

| Reporte | Quién | Qué muestra |
|---|---|---|
| Existencias | Todos | Existencia y valor estimado por producto (según el costo de cada lote), con el total. |
| Próximos a vencer | Todos | Lotes que vencen en 7, 15, 30 o 60 días, incluidos los vencidos. |
| Bajas | Administrador | Bajas de un periodo por motivo, con cantidades y valor. |
| Indicadores del piloto | Administrador | PV (% de unidades de perecederos perdidas por vencimiento) y AG (agotamientos de productos de alta rotación en los que un cliente se quedó sin comprar, por semana), por semana y del periodo completo, con gráfica. Si escribes la línea base, muestra el cambio frente a las metas: −30 % en PV y −40 % en AG. |

## 6. Administración (solo el administrador)

### 6.1 Usuarios

- **Nuevo usuario:**
  1. Escribe el nombre completo, el usuario (sin espacios), el perfil y una contraseña temporal.
  2. Entrégale la contraseña temporal a la persona: la cambiará en su primer ingreso.
- **Restablecer contraseña:** genera una contraseña temporal nueva que se muestra **una sola vez**. Cópiala y entrégala.
- **Desactivar:** la persona ya no puede ingresar, pero su historial se conserva. **Activar** lo revierte.

### 6.2 Categorías y proveedores

Sirven para organizar los productos. No se borran: se desactivan.

### 6.3 Productos

Al crear o editar un producto se definen:

- **Código:** interno o de barras.
- **Nombre** y **categoría**.
- **Proveedor habitual.**
- **Unidad de medida:** und, kg, lb o L.
- **Stock mínimo:** por debajo de él aparece una alerta.
- **Precio de venta.**
- **Perecedero:** exige fecha de vencimiento en cada entrada.
- **Alta rotación:** producto de venta frecuente. Sus agotamientos con clientes sin atender cuentan en el indicador AG, así que márcalo según la lista acordada para el piloto.
- **Perecedero:** producto con fecha de vencimiento. Solo los perecederos cuentan en el indicador PV.

### 6.4 Configuración

Días de anticipación para las alertas de vencimiento, entre 1 y 60.

### 6.5 Ajustes de inventario

Úsalos cuando el conteo físico de un lote no coincide con el sistema, o para corregir un movimiento registrado con error.

1. Menú **Ajustes de inventario**. Para corregir un movimiento puntual, usa **Corregir** en **Movimientos**: el formulario llega con el producto y el lote elegidos.
2. Elige el producto y el lote que contaste. Cada lote muestra cuánto tiene en el sistema.
3. Escribe la **cantidad contada**. Debajo aparece el ajuste que se registrará, por ejemplo: «Se registrará un ajuste negativo de −2 und».
4. Escribe el **motivo**, que es obligatorio.
5. Pulsa **Registrar ajuste** y confirma.

Si alguien registró una venta mientras contabas, el sistema avisa que la existencia cambió y pide revisar el conteo. Las unidades que faltan de un lote **vencido** no se ajustan: se registran como baja por vencimiento.

### 6.6 Carga inicial

Sirve una sola vez, al empezar, para pasar al sistema el inventario que hay en la tienda.

1. Crea primero las categorías y los productos.
2. **Descarga la plantilla CSV** y llénala en Excel, una fila por lote:
   - **código:** el código del producto;
   - **cantidad**;
   - **fecha de vencimiento:** `aaaa-mm-dd` o `dd/mm/aaaa`, obligatoria para perecederos;
   - **lote** y **costo:** opcionales.
3. Guarda el archivo como CSV y súbelo con **Revisar archivo**.
4. La vista previa marca cada fila como válida o con su error. Corrige el archivo y vuelve a subirlo hasta que no haya errores.
5. Pulsa **Confirmar carga**. Si alguna fila falla al guardar, no se carga ninguna.

Si ya hay movimientos registrados, el sistema avisa, porque la carga suma a las existencias actuales.

## 7. Problemas frecuentes

| Mensaje o situación | Qué hacer |
|---|---|
| «No tienes permiso para ver esta página» | Esa sección es del administrador. |
| «Tu usuario está desactivado» | Pídele al administrador que lo active. |
| «Solo hay N und disponibles» al vender | No hay existencia suficiente: revisa si falta registrar una entrada. |
| «Un lote vencido solo puede darse de baja por vencimiento» | Elige el motivo Vencimiento. |
| «La existencia del lote cambió mientras contabas» | Otra persona registró un movimiento en ese lote. Revisa el conteo y vuelve a enviarlo. |
| La sesión se cerró sola | Pasaron 30 minutos sin uso. Vuelve a ingresar. |
| El sistema no carga | Avisa al equipo del proyecto. Durante el piloto, anota la hora en la bitácora de disponibilidad y registra las operaciones en papel para pasarlas después. |

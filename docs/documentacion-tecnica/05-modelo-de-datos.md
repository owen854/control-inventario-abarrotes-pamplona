# 5. Modelo de datos

**Objetivo específico 2** · **EDT 3.2.2** Modelo de datos · **Entregable:** modelo entidad-relación y script SQL de la base de datos
**Criterio de aceptación (EDT):** modelo y script revisados por el equipo y el asesor.

| Entregable | Archivo |
|---|---|
| Modelo entidad-relación | Figura 8 de este documento |
| Script SQL del esquema (versionado) | [`V1__esquema_inicial.sql`](../../src/main/resources/db/migration/V1__esquema_inicial.sql), [`V2__disparadores.sql`](../../src/main/resources/db/migration/V2__disparadores.sql), [`V3__datos_iniciales.sql`](../../src/main/resources/db/migration/V3__datos_iniciales.sql) |
| Script SQL completo (esquema, funciones, disparadores y datos de demostración) | [`base-de-datos/inventario_completo.sql`](../../base-de-datos/inventario_completo.sql) |

Las migraciones las aplica Flyway al arrancar la aplicación. Hibernate solo **valida** que las entidades coincidan con las tablas (`ddl-auto=validate`); nunca crea ni cambia tablas.

---

## 5.1 Modelo entidad-relación

![Figura 8. Modelo entidad-relación](diagramas/png/08-modelo-entidad-relacion.png)

*Figura 8. Modelo entidad-relación de la base de datos (notación pata de gallo). Elaboración propia.*

### Relaciones

| Relación | Cardinalidad | Significado |
|---|---|---|
| categoria — producto | 1 a 0..N | Todo producto pertenece a una categoría |
| proveedor — producto | 0..1 a 0..N | Proveedor habitual del producto (opcional) |
| producto — lote | 1 a 0..N | Cada entrada crea un lote del producto |
| proveedor — lote | 0..1 a 0..N | Proveedor que entregó ese lote (opcional) |
| lote — movimiento | 1 a 1..N | Todo lote nace con su movimiento `ENTRADA` |
| usuario — movimiento | 1 a 0..N | Todo movimiento registra quién lo hizo |
| movimiento — movimiento | 0..1 a 0..N | Un ajuste puede referenciar el movimiento que corrige |
| producto — evento_agotamiento | 1 a 0..N | Periodos en que el producto estuvo sin existencia vigente |

`parametro_sistema` no se relaciona con otras tablas: guarda valores de configuración como `dias_alerta_vencimiento = 7` (RF-21).

### Diccionario de datos resumido

| Tabla | Propósito | Restricciones principales |
|---|---|---|
| `usuario` | Personas que ingresan al sistema | `username` único sin distinguir mayúsculas y sin espacios; `rol` en (`ADMIN`, `OPERADOR`); `debe_cambiar_clave` inicia en verdadero |
| `categoria` | Agrupación de productos | `nombre` único sin distinguir mayúsculas |
| `proveedor` | Quien suministra la mercancía | Se desactiva en lugar de borrarse (RN-07) |
| `producto` | Artículo que vende la tienda | `codigo` único; `unidad_medida` en (`UND`, `KG`, `LB`, `L`); `stock_minimo` ≥ 0; `precio_venta` ≥ 0 o nulo |
| `lote` | Unidades de un producto que entraron juntas, con su fecha de vencimiento | `cantidad_inicial` > 0; `cantidad_actual` ≥ 0; `estado` en (`VIGENTE`, `AGOTADO`, `VENCIDO`, `DADO_DE_BAJA`); `version` para concurrencia |
| `movimiento` | Libro mayor del inventario: cada entrada, venta, baja y ajuste | `cantidad` > 0; `tipo` en los 7 tipos de RN-08; observación obligatoria en `BAJA_OTRO` y en ajustes; no admite `UPDATE`, `DELETE` ni `TRUNCATE` |
| `evento_agotamiento` | Inicio y fin de cada agotamiento y solicitudes no atendidas durante él (indicador AG, RF-32) | `fin` ≥ `inicio`; un solo evento abierto por producto (índice único parcial); `solicitudes_no_atendidas` ≥ 0 (V4) |
| `parametro_sistema` | Configuración editable | Clave primaria `clave` |

Índices adicionales: `lote(producto_id, estado, fecha_vencimiento)` para el orden FEFO; `movimiento(fecha_hora)`, `movimiento(lote_id)` y `movimiento(referencia)` para el historial y las ventas de varios lotes; `producto(nombre)` y `producto(categoria_id)` para la búsqueda.

Tipos de dato: cantidades `NUMERIC(12,2)` para admitir ventas a granel en kg o libras; precios y costos `NUMERIC(12,0)` porque el peso colombiano se maneja sin decimales; fechas y horas `TIMESTAMPTZ` guardadas en UTC y mostradas en hora de Colombia (RNF-12).

### Decisión de existencias

La existencia de cada lote se guarda en `lote.cantidad_actual` y la tabla `movimiento` es el libro mayor. Para que las dos nunca se contradigan:

1. Un lote nace con existencia 0; solo un movimiento puede cambiarla (`tg_lote_proteger_existencia`).
2. Cada movimiento suma o resta en su lote dentro de la misma transacción (`tg_movimiento_aplicar`).
3. Los movimientos no se modifican ni se borran (`tg_movimiento_inmutable`, `tg_movimiento_sin_truncate`).
4. Una prueba automatizada verifica que `cantidad_actual` = suma de los movimientos del lote (RNF-07).

## 5.2 Lógica en la base de datos

| Objeto | Momento | Qué hace | Regla |
|---|---|---|---|
| `tg_movimiento_aplicar` | Antes de insertar un movimiento | Bloquea el lote, valida y aplica la cantidad; cambia el estado a `AGOTADO` o `DADO_DE_BAJA` al llegar a 0. Rechaza existencias negativas, ventas de lotes no vigentes, bajas distintas a vencimiento en lotes vencidos y ajustes de usuarios que no son administradores | RN-02, RN-03, RN-09, RF-18 |
| `tg_lote_proteger_existencia` | Antes de insertar o actualizar un lote | Impide cambiar la existencia por fuera de un movimiento | RNF-07 |
| `tg_movimiento_inmutable`, `tg_movimiento_sin_truncate` | Antes de `UPDATE`, `DELETE` o `TRUNCATE` | Los rechaza | RN-06 |
| `tg_lote_evento_agotamiento` | Después de cambiar un lote | Abre un evento si la existencia vigente del producto llega a 0 y lo cierra cuando vuelve a haber existencia | RF-28 |
| `marcar_lotes_vencidos(hoy)` | La llama la tarea diaria | Pasa a `VENCIDO` los lotes vigentes con fecha anterior a hoy | RF-22 |

Los rechazos usan códigos SQLSTATE propios (`IN001` a `IN006`) que la aplicación traduce a mensajes claros para el usuario.

## 5.3 Clases del dominio

![Figura 9. Clases del dominio](diagramas/png/09-clases-del-dominio.png)

*Figura 9. Diagrama de clases del dominio (entidades JPA y enumeraciones). Elaboración propia.*

Las entidades del paquete `model` corresponden una a una con las tablas. Las asociaciones son `@ManyToOne` de carga diferida y navegan en un solo sentido (del hijo al padre), así las consultas solo traen lo que necesitan. Las enumeraciones se guardan como texto, lo que hace legibles los datos y los reportes SQL.

## 5.4 Ciclo de vida del lote

![Figura 10. Estados del lote](diagramas/png/10-estados-del-lote.png)

*Figura 10. Diagrama de estados del lote. Elaboración propia.*

| Estado | Significado | Cómo se llega | Cómo se sale |
|---|---|---|---|
| `VIGENTE` | Tiene existencia y se puede vender | Al registrar la entrada; por un ajuste positivo desde `AGOTADO` o `DADO_DE_BAJA` | Venta, baja, ajuste o vencimiento |
| `AGOTADO` | Quedó en 0 por ventas o por un ajuste negativo | Venta o ajuste que deja la existencia en 0 | Ajuste positivo del administrador |
| `DADO_DE_BAJA` | Quedó en 0 por bajas | Baja (por daño, otro o vencimiento) que deja la existencia en 0 | Ajuste positivo del administrador |
| `VENCIDO` | La fecha de vencimiento ya pasó y aún tiene existencia | Tarea diaria de las 00:05 | Baja por vencimiento que lo deja en 0 |

Aunque la tarea diaria no haya corrido (por ejemplo, si la aplicación estuvo apagada), un lote con fecha pasada no se vende: la consulta FEFO lo excluye por fecha.

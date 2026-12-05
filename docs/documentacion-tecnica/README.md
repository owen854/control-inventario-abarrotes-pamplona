# Documentación técnica

**Proyecto:** Sistema web para la gestión integral de existencias y vencimientos en una tienda de abarrotes de Pamplona
**Alcance de esta carpeta:** la parte técnica del trabajo (objetivos específicos 1 a 4, sin la parte investigativa).
**Fecha de corte:** 04/12/2026, con `main` en el PR #9.

No incluye la línea base, el piloto, las mediciones de PV, AG y TC ni su análisis estadístico. Esos entregables (EDT 2.1.2, 2.2.1, 2.2.2, 5.3.1 y 5.3.2) son de la parte investigativa y están en [`docs/documentacion-investigativa/`](../documentacion-investigativa/README.md).

---

## Contenido

| N.º | Documento | Objetivo específico | EDT |
|---|---|---|---|
| 1 | [Caracterización del proceso actual y diagrama BPMN](01-caracterizacion-del-proceso.md) | 1. Caracterizar el proceso | 2.1.1 |
| 2 | [Casos de uso](02-casos-de-uso.md) | 1. Requisitos | 3.1.1 |
| 3 | [Diagramas de flujo de datos](03-flujo-de-datos.md) | 1. Requisitos / 2. Diseño | 3.1.1, 3.2.1 |
| 4 | [Diseño del sistema: arquitectura, componentes, navegación e interacción](04-diseno-del-sistema.md) | 2. Diseñar | 3.2.1, 3.2.3 |
| 5 | [Modelo de datos](05-modelo-de-datos.md) | 2. Diseñar | 3.2.2 |
| 6 | [Construcción e integración](06-construccion-e-integracion.md) | 3. Implementar | 4.1.1, 4.2.1 a 4.2.5 |
| 7 | [Plan, casos e informe de pruebas](07-pruebas-y-validacion.md) | 4. Evaluar (parte técnica) | 5.1.1, 5.1.2 |
| 8 | [Explicación de las figuras](08-explicacion-de-las-figuras.md) | 1 a 3 (apoyo para el documento del trabajo de grado) | — |

Documentos del repositorio que esta carpeta resume y no repite:

- [`docs/REQUISITOS.md`](../REQUISITOS.md): requisitos funcionales (RF), no funcionales (RNF) y reglas de negocio (RN).
- [`docs/ARQUITECTURA.md`](../ARQUITECTURA.md): decisiones de arquitectura, capas, disparadores y seguridad.
- [`docs/MANUAL_DE_USUARIO.md`](../MANUAL_DE_USUARIO.md), [`docs/OPERACION.md`](../OPERACION.md) y [`docs/PUESTA_EN_MARCHA.md`](../PUESTA_EN_MARCHA.md).

---

## Lista de figuras

Todas las figuras están en [`diagramas/png`](diagramas/png) (para pegar en el documento del trabajo de grado) y en [`diagramas/svg`](diagramas/svg) (vectoriales, se amplían sin perder calidad).

| Figura | Archivo | Notación | Dónde se explica |
|---|---|---|---|
| 1. Proceso actual de control de inventarios y vencimientos | `01-bpmn-proceso-actual` | BPMN 2.0 | [Doc. 1](01-caracterizacion-del-proceso.md#16-diagrama-bpmn-del-proceso-actual) |
| 2. Casos de uso del sistema | `02-casos-de-uso` | UML 2.5 | [Doc. 2](02-casos-de-uso.md) |
| 3. Diagrama de contexto (DFD nivel 0) | `03-dfd-nivel-0` | Gane y Sarson | [Doc. 3](03-flujo-de-datos.md) |
| 4. DFD nivel 1 | `04-dfd-nivel-1` | Gane y Sarson | [Doc. 3](03-flujo-de-datos.md) |
| 5. Arquitectura tecnológica | `05-arquitectura` | Diagrama de bloques por capas | [Doc. 4](04-diseno-del-sistema.md) |
| 6. Paquetes | `06-paquetes` | UML 2.5 | [Doc. 4](04-diseno-del-sistema.md) |
| 7. Despliegue | `07-despliegue` | UML 2.5 | [Doc. 4](04-diseno-del-sistema.md) |
| 8. Modelo entidad-relación | `08-modelo-entidad-relacion` | Pata de gallo (Crow's Foot) | [Doc. 5](05-modelo-de-datos.md) |
| 9. Clases del dominio | `09-clases-del-dominio` | UML 2.5 | [Doc. 5](05-modelo-de-datos.md) |
| 10. Estados del lote | `10-estados-del-lote` | UML 2.5 (máquina de estados) | [Doc. 5](05-modelo-de-datos.md) |
| 11. Secuencia: registrar venta (FEFO) | `11-secuencia-registrar-venta` | UML 2.5 | [Doc. 4](04-diseno-del-sistema.md) |
| 12. Secuencia: registrar entrada | `12-secuencia-registrar-entrada` | UML 2.5 | [Doc. 4](04-diseno-del-sistema.md) |
| 13. Mapa de navegación | `13-mapa-de-navegacion` | Árbol de navegación | [Doc. 4](04-diseno-del-sistema.md) |
| 14. Flujo de construcción e integración continua | `14-integracion-continua` | Diagrama de flujo | [Doc. 6](06-construccion-e-integracion.md) |

En el documento del trabajo de grado, cada figura lleva número, título y la fuente «Elaboración propia».

El [documento 8](08-explicacion-de-las-figuras.md) explica cada figura: qué muestra, cómo se lee su notación, en qué fijarse y qué requisitos respalda, con un párrafo sugerido para el trabajo de grado.

---

## Cómo se generan las figuras

Las figuras salen de un solo script, [`diagramas/generar_diagramas.py`](diagramas/generar_diagramas.py), que usa solo la biblioteca estándar de Python. Así se pueden corregir y volver a generar sin programas de pago.

```powershell
python docs/documentacion-tecnica/diagramas/generar_diagramas.py
```

- Escribe los SVG en `diagramas/svg` y el archivo BPMN `diagramas/proceso-actual.bpmn`.
- Convierte cada SVG a PNG (al doble de resolución) con Chrome o Edge instalados, en modo sin ventana. Si el navegador está en otra ruta, se indica con la variable `CHROME`.
- Para generar solo algunas figuras se pasa el inicio del nombre: `python docs/documentacion-tecnica/diagramas/generar_diagramas.py 01 08`.

El diagrama BPMN, además de la figura, se entrega como [`diagramas/proceso-actual.bpmn`](diagramas/proceso-actual.bpmn) (BPMN 2.0 con la información gráfica) para abrirlo en Bizagi Modeler, como pide el paquete 2.1.1. Los pasos están en el [documento 1](01-caracterizacion-del-proceso.md#17-abrir-el-diagrama-en-bizagi-modeler).

---

## Qué falta y no depende del código

| Pendiente | Documento | Responsable sugerido |
|---|---|---|
| Revisar la caracterización y el BPMN con el propietario y diligenciar el registro de revisión (Tabla 5.2) | 1 | Cristian |
| Importar el BPMN en Bizagi Modeler, guardar el `.bpm` y exportar la imagen | 1 | Cristian |
| Validar los puntos pendientes de `REQUISITOS.md` §9 | 2 | Cristian |
| Revisar el diseño de pantallas con el propietario (3.2.3) | 4 | Owen |
| Ejecutar las pruebas de aceptación con los tres usuarios y medir tiempos | 7 | Jeison |

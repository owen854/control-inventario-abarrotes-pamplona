# Licencias de componentes de terceros

Inventario Tienda usa los componentes de software libre siguientes. La tabla se elaboró a partir de las dependencias
del `pom.xml`, del `Dockerfile` y de los archivos Compose. **Antes de la entrega, verifique cada licencia en el sitio
oficial del componente y en la versión usada** (los nombres son SPDX).

| Componente | Uso | Licencia |
|---|---|---|
| Spring Boot, Spring Framework, Spring Security, Spring Data JPA | Framework de la aplicación | Apache-2.0 |
| Apache Tomcat (embebido) | Servidor web | Apache-2.0 |
| Thymeleaf y Thymeleaf Extras Spring Security | Vistas | Apache-2.0 |
| Hibernate ORM y Hibernate Validator | Persistencia y validación | Apache-2.0 |
| HikariCP | Pool de conexiones | Apache-2.0 |
| Flyway Community | Migraciones de la base | Apache-2.0 |
| PostgreSQL JDBC Driver | Conexión a la base | BSD-2-Clause |
| PostgreSQL | Base de datos | PostgreSQL License |
| Lombok | Generación de código repetitivo | MIT |
| Bootstrap 5.3.3 (`static/vendor`) | Estilos y componentes de la interfaz | MIT |
| JUnit 5 | Pruebas | EPL-2.0 |
| Mockito | Pruebas | MIT |
| AssertJ | Pruebas | Apache-2.0 |
| Testcontainers | Pruebas de integración | MIT |
| JaCoCo | Cobertura de pruebas | EPL-2.0 |
| Eclipse Temurin (imágenes `eclipse-temurin:17`) | Java en la imagen Docker | GPL-2.0 con Classpath Exception |
| Caddy (imagen `caddy:2-alpine`) | Proxy inverso con HTTPS | Apache-2.0 |
| Let's Encrypt | Certificados HTTPS (servicio) | Condiciones del servicio ISRG |

El código propio del proyecto se distribuye bajo la licencia del archivo `LICENSE`.

# syntax=docker/dockerfile:1
#
# Imagen de producción (RNF-09). Las pruebas corren en CI, no al construir la imagen.
#   Construir:  docker build -t inventario .
#   Ejecutar:   docker run --env-file .env -e DB_URL=jdbc:postgresql://<host>:<puerto>/<base> -p 8080:8080 inventario
# La configuración llega por variables de entorno (ARQUITECTURA.md §8); la imagen no lleva credenciales.

# 1. Compilación con el Maven Wrapper; la caché de Maven se reutiliza entre construcciones.
FROM eclipse-temurin:17-jdk-noble AS compilacion
WORKDIR /fuente
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -ntp package -DskipTests -Djacoco.skip=true \
    && cp target/*.jar aplicacion.jar \
    && java -Djarmode=tools -jar aplicacion.jar extract --layers --destination capas

# 2. Ejecución: solo el JRE y la aplicación en capas, con un usuario sin privilegios.
FROM eclipse-temurin:17-jre-noble
WORKDIR /app
RUN useradd --system --no-create-home --shell /usr/sbin/nologin inventario
COPY --from=compilacion /fuente/capas/dependencies/ ./
COPY --from=compilacion /fuente/capas/spring-boot-loader/ ./
COPY --from=compilacion /fuente/capas/snapshot-dependencies/ ./
COPY --from=compilacion /fuente/capas/application/ ./
USER inventario
ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=America/Bogota
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "aplicacion.jar"]

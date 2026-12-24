# Etapa 1 — Compilacion con cache de dependencias Maven
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

# Etapa 2 — Imagen de ejecucion endurecida (usuario no-root + flags JVM de contenedor)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S denraf && adduser -S denraf -G denraf

COPY --from=build --chown=denraf:denraf /app/target/*.jar /app/app.jar

USER denraf:denraf

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Duser.timezone=America/Lima"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD nc -z localhost 8080 || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

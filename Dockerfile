# syntax=docker/dockerfile:1
# Imagem multi-arquitetura: eclipse-temurin:21-jdk e :21-jre-alpine publicam
# linux/amd64 e linux/arm64/v8, então a mesma Dockerfile serve para a Blitz.cloud
# (amd64) e para a instância Oracle Ampere A1 (arm64). JVM pura (Spring Boot,
# Flyway, PostgreSQL JDBC, PDFBox, AWS SDK v2) — sem dependências nativas por
# arquitetura, logo nenhuma reescrita é necessária para ARM64.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw --batch-mode --no-transfer-progress -DskipTests dependency:go-offline
COPY src src
COPY frontend frontend
RUN ./mvnw --batch-mode --no-transfer-progress -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Usuário sem privilégios. /data/documents guarda os PDFs enviados quando o
# provider de storage é filesystem (padrão na VM Oracle); montado como volume.
RUN addgroup -S app && adduser -S -G app -h /app app \
    && mkdir -p /data/documents \
    && chown -R app:app /app /data/documents
USER app

COPY --from=build --chown=app:app /workspace/target/pentefino-*.jar app.jar

EXPOSE 8080

# JVM ciente de container (respeita o cgroup na instância compartilhada A1).
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:InitialRAMPercentage=40"

# Health real: actuator/health (exposto em management.endpoints) via wget do
# busybox (já presente no Alpine). start-period alto cobre migrações Flyway no boot.
HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

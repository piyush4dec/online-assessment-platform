# syntax=docker/dockerfile:1
# =============================================================================
# ChalkNBoard API — multi-stage build (Spring Boot 4 / Java 25)
# =============================================================================

# Stage 1: build the runnable jar
FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /app

# Warm the dependency cache independently of source changes
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -DskipTests dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -DskipTests clean package

# Stage 2: minimal runtime
FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S app && adduser -S -G app app
COPY --from=builder --chown=app:app /app/target/*.jar app.jar

USER app
EXPOSE 8080

# Container-friendly JVM defaults. Override at runtime with -e JAVA_OPTS="...".
ENV JAVA_OPTS="-XX:MaxRAMPercentage=40 -XX:InitialRAMPercentage=15 -XX:MaxMetaspaceSize=192m -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -Xss512k -XX:TieredStopAtLevel=1"

HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=20 \
    CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]

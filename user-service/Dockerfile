# syntax=docker/dockerfile:1.4
# ─── Stage 1: Build ───────────────────────────────────────────────────────────
FROM maven:3.9.6-eclipse-temurin-21 AS builder
# CHANGED: maven:3.8.8-eclipse-temurin-11 → maven:3.9.6-eclipse-temurin-21

WORKDIR /app

# ADDED: BuildKit cache mount — Maven deps cached across builds; only re-downloads on pom.xml change
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B

COPY src ./src

RUN --mount=type=cache,target=/root/.m2 \
    mvn clean package -DskipTests -B

# ─── Stage 2: Extract layered JAR ─────────────────────────────────────────────
# ADDED: Spring Boot layered JAR extraction for optimal Docker layer caching.
# Splits the fat JAR into 4 layers (dependencies, spring-boot-loader,
# snapshot-dependencies, application) so that only changed layers are rebuilt.
FROM eclipse-temurin:21-jre-alpine AS extractor
# CHANGED: eclipse-temurin:11-jre-alpine → eclipse-temurin:21-jre-alpine

WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar
RUN java -Djarmode=layertools -jar app.jar extract

# ─── Stage 3: Runtime ─────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine
# CHANGED: eclipse-temurin:11-jre-alpine → eclipse-temurin:21-jre-alpine

WORKDIR /app

# Non-root user for security (unchanged pattern)
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

# CHANGED: Copy 4 extracted layers individually (cache-friendly ordering:
# least-changed layers first, most-changed last)
COPY --from=extractor /app/dependencies/          ./
COPY --from=extractor /app/spring-boot-loader/    ./
COPY --from=extractor /app/snapshot-dependencies/ ./
COPY --from=extractor /app/application/           ./

# CHANGED: Java 21 JVM flags
# - Removed: -XX:+UseG1GC  (ZGC is better default for latency-sensitive services on Java 21)
# - Added:   -XX:+UseZGC   (low-pause GC, excellent for microservices)
# - Added:   -XX:+ZGenerational (Java 21 Generational ZGC — experimental but stable)
# - Kept:    UseContainerSupport + MaxRAMPercentage (container-aware heap sizing)
# - Kept:    HeapDumpOnOutOfMemoryError for production diagnostics
ENV JAVA_OPTS="-XX:+UseContainerSupport \
               -XX:MaxRAMPercentage=75.0 \
               -XX:+UseZGC \
               -XX:+ZGenerational \
               -XX:+HeapDumpOnOutOfMemoryError \
               -XX:HeapDumpPath=/tmp/heapdump.hprof \
               -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

# CHANGED: Spring Boot 3.x layered JAR entry point uses JarLauncher
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]

# syntax=docker/dockerfile:1

# ---- build ----
FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# ---- run ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S leaklens && adduser -S leaklens -G leaklens
WORKDIR /app
COPY --from=build /src/target/leaklens-*.jar app.jar
USER leaklens
EXPOSE 8080
# Set LEAKLENS_MASTER_SECRET at runtime; the bundled dev secret is for local use only.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s \
  CMD wget -qO- http://localhost:8080/actuator/health/liveness || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

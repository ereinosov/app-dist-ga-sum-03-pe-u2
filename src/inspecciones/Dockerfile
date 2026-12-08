FROM maven:3.9.13-eclipse-temurin-21-alpine AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp -DskipTests package && cp target/*.jar /app.jar

FROM eclipse-temurin:21.0.9_10-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /app.jar .
USER app
EXPOSE 8082
HEALTHCHECK --interval=10s --timeout=3s --retries=5 --start-period=40s \
    CMD wget -qO- "http://127.0.0.1:${SERVER_PORT:-8082}/actuator/health" | grep -Eq '"status"[[:space:]]*:[[:space:]]*"UP"'
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

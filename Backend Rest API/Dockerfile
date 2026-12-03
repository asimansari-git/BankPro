FROM eclipse-temurin:25-jdk-alpine AS builder
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B
COPY src src
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -g 1001 bankapp && adduser -D -u 1001 -G bankapp bankapp
WORKDIR /app
COPY --from=builder /app/target/*.jar app.jar
RUN chown bankapp:bankapp app.jar
USER bankapp
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-jar", "app.jar"]

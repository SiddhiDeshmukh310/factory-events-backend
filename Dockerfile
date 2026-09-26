# Multi-stage Dockerfile for Factory Events Backend System
# Stage 1: Build Application with Maven
FROM eclipse-temurin:17-jdk-alpine AS builder
WORKDIR /app
COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN ./mvnw dependency:go-offline -B
COPY src ./src
RUN ./mvnw clean package -DskipTests

# Stage 2: Runtime Container
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S factory && adduser -S factory -G factory
USER factory:factory
COPY --from=builder /app/target/factory-events-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
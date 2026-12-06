# syntax=docker/dockerfile:1

# ---- Build stage: compile the Spring Boot jar with Maven ----
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

# Copy the Maven descriptor first so dependencies can be cached as a layer.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

# Copy the source and build the jar (tests are run separately with `mvn test`).
COPY src ./src
RUN mvn -q -B clean package -DskipTests

# ---- Runtime stage: a small JRE image that only contains the jar ----
FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/target/rental-app.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

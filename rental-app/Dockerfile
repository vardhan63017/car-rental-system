# syntax=docker/dockerfile:1

# ---- Stage 1: build the React (Vite) frontend ----
FROM node:20-alpine AS frontend

WORKDIR /app/frontend

# Copy manifests first so npm dependencies are cached as a layer.
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund

# Copy the rest of the frontend and build it.
# vite.config.ts writes the output to ../src/main/resources/static.
COPY frontend/ ./
RUN npm run build

# ---- Stage 2: build the Spring Boot jar (with the built SPA inside) ----
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

# Copy the Maven descriptor first so dependencies can be cached as a layer.
COPY pom.xml .
RUN mvn -q -B dependency:go-offline

# Copy the backend source and the freshly built frontend static assets.
COPY src ./src
COPY --from=frontend /app/src/main/resources/static ./src/main/resources/static

# Build the jar (tests are run separately with `mvn test`).
RUN mvn -q -B clean package -Dmaven.test.skip=true

# ---- Stage 3: small JRE image that only contains the jar ----
FROM eclipse-temurin:17-jre

WORKDIR /app

ENV TZ=Asia/Kolkata

COPY --from=build /app/target/rental-app.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]

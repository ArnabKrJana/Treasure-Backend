# Stage 1: Build the application using Gradle
FROM gradle:9.4.1-jdk25 AS builder
WORKDIR /app
COPY build.gradle.kts settings.gradle.kts ./
COPY src ./src
# Build the bootJar (skip tests to speed up local builds)
RUN gradle bootJar -x test

# Stage 2: Create the minimal runtime image
FROM amazoncorretto:25-alpine
WORKDIR /app

# Copy the built jar from the builder stage
COPY --from=builder /app/build/libs/*.jar app.jar

EXPOSE 8080

# Force Java to only use 350MB of RAM (Safe for a 2GB t3.small with 3 other containers)
ENTRYPOINT ["java", "-Xmx350m", "-Xms150m", "-jar", "app.jar"]
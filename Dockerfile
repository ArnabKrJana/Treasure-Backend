# aws
FROM amazoncorretto:25-alpine
WORKDIR /app
COPY *.jar app.jar
# Force Java to only use 250MB of RAM
ENTRYPOINT ["java", "-Xmx250m", "-Xms100m", "-jar", "app.jar"]

#local docker env
# Stage 1: Build the application using Gradle
#FROM gradle:9.4.1-jdk25 AS builder
#WORKDIR /app
#COPY build.gradle.kts settings.gradle.kts ./
#COPY src ./src
## Build the bootJar (skip tests to speed up local builds)
#RUN gradle bootJar -x test
#
## Stage 2: Create the minimal runtime image
#FROM amazoncorretto:25-alpine
#WORKDIR /app
#
## Copy the built jar from the builder stage
#COPY --from=builder /app/build/libs/*.jar app.jar
#
#EXPOSE 8080
#
## The ENTRYPOINT runs the app. We leave environment variables to Docker Compose.
#ENTRYPOINT ["java", "-jar", "app.jar"]
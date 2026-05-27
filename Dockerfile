## Use the same lightweight Corretto image you have cached locally
#FROM amazoncorretto:25-alpine
#
#WORKDIR /app
#
## Copy the pre-built jar from your local machine's build/libs directory
#COPY build/libs/*.jar app.jar
#
## Enforce strict RAM caps on the JVM:
## -Xmx300m: Max heap size allowed is 300MB
## -Xms150m: Start initial allocation at 150MB
#ENTRYPOINT ["java", "-Xmx300m", "-Xms150m", "-jar", "app.jar"]

FROM amazoncorretto:25-alpine

WORKDIR /app

# Look in the same folder as the Dockerfile for the jar
COPY *.jar app.jar

# Enforce strict RAM caps on the JVM
ENTRYPOINT ["java", "-Xmx450m", "-Xms250m", "-jar", "app.jar"]
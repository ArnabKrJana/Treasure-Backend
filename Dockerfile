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
COPY *.jar app.jar
# Force Java to only use 250MB of RAM
ENTRYPOINT ["java", "-Xmx250m", "-Xms100m", "-jar", "app.jar"]
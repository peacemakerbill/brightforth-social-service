FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
COPY console console
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg ghostscript && apt-get clean
WORKDIR /app
COPY --from=build /build/target/brightforth-social-service-1.0.0.jar app.jar
USER 65534
ENV PORT=9102
EXPOSE 9102
ENTRYPOINT ["sh", "-c", "exec java -XX:MaxRAMPercentage=75 -jar app.jar --server.port=${PORT}"]

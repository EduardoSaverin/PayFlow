# One recipe for every Java service. Build with --build-arg MODULE=<folder>.
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src
COPY pom.xml .
COPY auth-service auth-service
COPY payment-service payment-service
COPY gateway-simulator gateway-simulator
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -q -B -pl ${MODULE} -am package \
 && mvn -q -B dependency:copy -Dartifact=io.opentelemetry.javaagent:opentelemetry-javaagent:2.34.0 \
      -DoutputDirectory=/out -Dmdep.stripVersion=true -N \
 && cp ${MODULE}/target/app.jar /out/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /out/ .
USER 10001
ENTRYPOINT ["java", "-javaagent:/app/opentelemetry-javaagent.jar", "-XX:MaxRAMPercentage=70", "-jar", "/app/app.jar"]

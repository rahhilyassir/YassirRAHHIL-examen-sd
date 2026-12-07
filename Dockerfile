# syntax=docker/dockerfile:1.7
# One build recipe for every Spring Boot module. MODULE is a Maven module path.
ARG MODULE=gateway-service

FROM maven:3.9.16-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -ntp -pl "${MODULE}" -am package -DskipTests

FROM eclipse-temurin:21.0.13.1_2-jre-jammy
ARG MODULE
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app \
    && useradd --system --gid app --home /app app
WORKDIR /app
COPY --from=build "/workspace/${MODULE}/target/"*.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

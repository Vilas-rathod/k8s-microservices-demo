# ---------- Stage 1: build the jar ----------
# Uses a Maven image so you do not need Maven on your machine at all.
# The cache mount keeps ~/.m2 between builds, so only the first build is slow.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
COPY src ./src

RUN --mount=type=cache,target=/root/.m2 mvn -B clean package -DskipTests

# ---------- Stage 2: the image you actually ship ----------
# Only a JRE and the jar - roughly 1/4 the size of the build image.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=build /build/target/app.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

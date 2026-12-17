# syntax=docker/dockerfile:1
FROM docker.io/library/eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app

COPY mvnw .
COPY .mvn .mvn
RUN chmod +x mvnw

COPY pom.xml .
RUN ./mvnw dependency:go-offline -B

COPY src ./src
RUN ./mvnw package -DskipTests -B

FROM docker.io/library/eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S ttncrm && adduser -S ttncrm -G ttncrm
COPY --from=builder /app/target/*.jar app.jar
RUN chown ttncrm:ttncrm app.jar
USER ttncrm

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

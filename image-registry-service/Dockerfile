FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline
COPY src/ ./src/

RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-jammy


COPY --from=builder /app/target/*-SNAPSHOT.jar /image-registry-service.jar

EXPOSE 8084

ENTRYPOINT ["java", "-jar", "/image-registry-service.jar"]

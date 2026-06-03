FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app

# Stage 1: Create Jars
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src/ ./src/

RUN mvn clean package -DskipTests

# Stage 2: Create Image
FROM eclipse-temurin:21-jre-jammy
COPY --from=builder /app/target/*-SNAPSHOT.jar /discovery-server.jar

ENTRYPOINT ["java","-jar","/discovery-server.jar"]




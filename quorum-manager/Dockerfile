FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline
COPY src/ ./src/

RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jdk-jammy
COPY --from=builder /app/target/*-SNAPSHOT.jar /quorum-manager.jar

# Bytedeco often needs GTK if we use highgui, imshow, or certain codecs:
RUN apt-get update && apt-get install -y \
    libgtk2.0-0 \
    && rm -rf /var/lib/apt/lists/*

ENTRYPOINT ["java", "-jar", "/quorum-manager.jar"]

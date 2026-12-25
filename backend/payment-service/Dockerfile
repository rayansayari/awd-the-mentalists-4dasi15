FROM maven:3.9.9-eclipse-temurin-17 AS build
COPY pom.xml /app/pom.xml
COPY src /app/src
RUN mvn -f /app/pom.xml -B clean package -DskipTests
FROM eclipse-temurin:17-jre
COPY --from=build /app/target/payment-service-0.0.1-SNAPSHOT.jar /app.jar
ENTRYPOINT ["java","-jar","/app.jar"]

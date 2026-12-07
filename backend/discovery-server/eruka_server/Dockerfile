FROM gradle:9.8.2-jdk17 AS build
WORKDIR /app
COPY . .
RUN gradle --no-daemon clean bootJar -x test && cp "$(find build/libs -type f -name '*.jar' ! -name '*-plain.jar' | head -n 1)" /app/app.jar
FROM eclipse-temurin:17-jre
COPY --from=build /app/app.jar /app.jar
EXPOSE 8761
ENTRYPOINT ["java","-jar","/app.jar"]

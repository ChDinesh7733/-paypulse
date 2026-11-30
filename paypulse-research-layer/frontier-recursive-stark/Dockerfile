FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/frontier-recursive-stark-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8102
ENTRYPOINT ["java", "-jar", "app.jar"]

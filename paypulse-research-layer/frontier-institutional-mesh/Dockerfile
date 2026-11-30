FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/frontier-institutional-mesh-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8104
ENTRYPOINT ["java", "-jar", "app.jar"]

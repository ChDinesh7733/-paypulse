FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/frontier-agentic-gate-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8103
ENTRYPOINT ["java", "-jar", "app.jar"]

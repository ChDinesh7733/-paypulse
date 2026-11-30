FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-graph-fraud/target/*.jar app.jar
EXPOSE 8097
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

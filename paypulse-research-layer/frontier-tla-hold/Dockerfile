FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-tla-hold/target/*.jar app.jar
EXPOSE 8098
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

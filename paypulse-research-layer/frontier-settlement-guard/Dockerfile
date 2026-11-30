FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-settlement-guard/target/*.jar app.jar
EXPOSE 8094
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

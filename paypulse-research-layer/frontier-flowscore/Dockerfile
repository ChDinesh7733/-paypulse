FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-flowscore/target/*.jar app.jar
EXPOSE 8100
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

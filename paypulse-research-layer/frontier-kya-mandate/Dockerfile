FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-kya-mandate/target/*.jar app.jar
EXPOSE 8096
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

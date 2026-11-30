FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-pqc-agility/target/*.jar app.jar
EXPOSE 8099
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

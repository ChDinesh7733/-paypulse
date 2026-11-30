FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY paypulse-research-layer/frontier-residual-trust-ledger/target/*.jar app.jar
EXPOSE 8095
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]

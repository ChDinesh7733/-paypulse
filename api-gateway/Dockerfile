FROM eclipse-temurin:17-jre-alpine
LABEL maintainer="PayPulse Engineering Team"

WORKDIR /app

# Non-root user for security best practices
RUN addgroup -S paypulse && adduser -S paypulse -G paypulse
USER paypulse:paypulse

ARG JAR_FILE=target/api-gateway-1.0.0-SNAPSHOT.jar
COPY ${JAR_FILE} app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-XX:+UseG1GC", "-XX:MaxRAMPercentage=75.0", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

FROM eclipse-temurin:17-jre-alpine
LABEL maintainer="PayPulse Engineering Team"

WORKDIR /app

RUN addgroup -S paypulse && adduser -S paypulse -G paypulse
USER paypulse:paypulse

ARG JAR_FILE=target/notification-service-1.0.0-SNAPSHOT.jar
COPY ${JAR_FILE} app.jar

EXPOSE 8083

ENTRYPOINT ["java", "-XX:+UseG1GC", "-XX:MaxRAMPercentage=75.0", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

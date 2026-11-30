package com.paypulse.payment.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paymentServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse :: Payment & Saga Orchestration API")
                        .description("Distributed payment settlement orchestrator with Redis idempotency and Apache Kafka event streaming")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("PayPulse Engineering Team")
                                .email("engineering@paypulse.io"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}

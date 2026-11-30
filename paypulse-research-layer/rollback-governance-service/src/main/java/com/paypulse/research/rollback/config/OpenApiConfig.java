package com.paypulse.research.rollback.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI researchRollbackOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse Research Layer :: Risk-Bounded Rollback Governance API (F4)")
                        .description("Executable 5-dimension governance policy engine evaluating signed execution traces, distinguishing non-delivery from unsatisfactory quality, and executing Saga compensating settlement instructions.")
                        .version("1.0.0-RESEARCH")
                        .contact(new Contact()
                                .name("PayPulse Cryptography & Systems Research")
                                .email("research@paypulse.internal"))
                        .license(new License().name("Apache 2.0")));
    }
}

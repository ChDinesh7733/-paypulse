package com.paypulse.research.trust.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI researchTrustOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse Research Layer :: Residual Trust Accounting API (F5)")
                        .description("Quantitative registry of institutional trust assumptions vs proven cryptographic primitives, backed by live Ed25519 signatures, nullifier double-spend prevention, and balance-band verification.")
                        .version("1.0.0-RESEARCH")
                        .contact(new Contact()
                                .name("PayPulse Cryptography & Systems Research")
                                .email("research@paypulse.internal"))
                        .license(new License().name("Apache 2.0")));
    }
}

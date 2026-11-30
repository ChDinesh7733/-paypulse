package com.paypulse.research.batch.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI batchPqOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse Batch Aggregation & Post-Quantum (ML-DSA-65) Service API")
                        .description("PayPulse Research Layer Feature F2: Merkle Tree Batch Aggregation with NIST FIPS 204 ML-DSA-65 (CRYSTALS-Dilithium3) signatures and Transactional Outbox pattern for modern settlement rails (FedNow/ACH).")
                        .version("1.0.0")
                        .contact(new Contact().name("PayPulse Cryptography Engineering").email("crypto@paypulse.internal"))
                        .license(new License().name("Apache 2.0")));
    }
}

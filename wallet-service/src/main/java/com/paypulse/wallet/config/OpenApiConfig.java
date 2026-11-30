package com.paypulse.wallet.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 / Swagger documentation configuration for Wallet Service.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI walletServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse :: Wallet & Ledger Service API")
                        .description("High-throughput double-entry accounting ledger engine with Redisson distributed locking")
                        .version("v1.0.0")
                        .contact(new Contact()
                                .name("PayPulse Engineering Team")
                                .email("engineering@paypulse.io"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}

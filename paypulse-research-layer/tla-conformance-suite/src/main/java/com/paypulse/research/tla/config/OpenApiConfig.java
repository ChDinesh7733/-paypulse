package com.paypulse.research.tla.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI tlaConformanceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("PayPulse Research :: TLA+ Conformance & Formal Methods Suite (F3)")
                        .description("Feature 3: Formally specified payment lifecycle in TLA+, TLC model checker invariants, and 10 seeded bug conformance harness")
                        .version("1.0.0")
                        .contact(new Contact().name("PayPulse Engineering Team").email("engineering@paypulse.internal"))
                        .license(new License().name("Apache 2.0")));
    }
}

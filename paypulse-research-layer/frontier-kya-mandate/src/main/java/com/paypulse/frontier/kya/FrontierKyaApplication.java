package com.paypulse.frontier.kya;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * PayPulse Frontier Lab :: Stage 3 - KYA Mandate Provenance Application
 *
 * Microservice providing Know-Your-Agent cryptographic delegations, monotonic attenuation, and revocation.
 * Port: 8096
 */
@SpringBootApplication
@EntityScan(basePackages = "com.paypulse.frontier.kya.entity")
@EnableJpaRepositories(basePackages = "com.paypulse.frontier.kya.repository")
public class FrontierKyaApplication {

    public static void main(String[] args) {
        SpringApplication.run(FrontierKyaApplication.class, args);
    }
}

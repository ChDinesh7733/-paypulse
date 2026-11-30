package com.paypulse.frontier.trust;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * PayPulse Frontier Lab :: Stage 2 - Residual Trust Ledger Application
 *
 * Microservice providing BFT Consensus, Causal Vector Clocks, and Dynamic Residual Trust Slashing.
 * Port: 8095
 */
@SpringBootApplication
@EntityScan(basePackages = "com.paypulse.frontier.trust.entity")
@EnableJpaRepositories(basePackages = "com.paypulse.frontier.trust.repository")
public class FrontierResidualTrustApplication {

    public static void main(String[] args) {
        SpringApplication.run(FrontierResidualTrustApplication.class, args);
    }
}

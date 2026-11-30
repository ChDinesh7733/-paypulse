package com.paypulse.frontier.guard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * PayPulse Frontier Lab :: Stage 1 - SMT/Z3 Settlement Guard Application
 *
 * Microservice providing pre-commit mathematical invariant checking for distributed settlements.
 * Port: 8094
 */
@SpringBootApplication
@EntityScan(basePackages = "com.paypulse.frontier.guard.entity")
@EnableJpaRepositories(basePackages = "com.paypulse.frontier.guard.repository")
public class SettlementGuardApplication {

    public static void main(String[] args) {
        SpringApplication.run(SettlementGuardApplication.class, args);
    }
}

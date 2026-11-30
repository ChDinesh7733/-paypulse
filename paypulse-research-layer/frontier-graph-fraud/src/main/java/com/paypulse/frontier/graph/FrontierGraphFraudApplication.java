package com.paypulse.frontier.graph;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * PayPulse Frontier Lab :: Stage 4 - Streaming Graph Fraud Ring Detection Application
 *
 * Microservice providing in-stream cycle mining, sliding-window directed graphs, and mule ring detection.
 * Port: 8097
 */
@SpringBootApplication
@EntityScan(basePackages = "com.paypulse.frontier.graph.entity")
@EnableJpaRepositories(basePackages = "com.paypulse.frontier.graph.repository")
public class FrontierGraphFraudApplication {

    public static void main(String[] args) {
        SpringApplication.run(FrontierGraphFraudApplication.class, args);
    }
}

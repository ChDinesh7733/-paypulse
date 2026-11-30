package com.paypulse.frontier.sce;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@EntityScan(basePackages = "com.paypulse.frontier.sce.model")
@EnableJpaRepositories(basePackages = "com.paypulse.frontier.sce.repository")
public class SceEngineApplication {

    public static void main(String[] args) {
        SpringApplication.run(SceEngineApplication.class, args);
    }
}

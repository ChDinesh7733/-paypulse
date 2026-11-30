package com.paypulse.research.trust;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@SpringBootApplication
@EnableTransactionManagement
public class TrustAccountingApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrustAccountingApplication.class, args);
    }
}

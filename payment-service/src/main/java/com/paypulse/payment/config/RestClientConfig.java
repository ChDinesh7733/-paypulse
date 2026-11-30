package com.paypulse.payment.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class RestClientConfig {

    @Value("${paypulse.wallet-service.url:http://localhost:8081}")
    private String walletServiceUrl;

    @Value("${paypulse.wallet-service.connect-timeout-ms:5000}")
    private int connectTimeoutMs;

    @Value("${paypulse.wallet-service.read-timeout-ms:10000}")
    private int readTimeoutMs;

    @Bean
    public RestClient walletRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return RestClient.builder()
                .baseUrl(walletServiceUrl)
                .requestFactory(requestFactory)
                .build();
    }
}

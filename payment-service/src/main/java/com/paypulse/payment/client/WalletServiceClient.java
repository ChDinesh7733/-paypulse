package com.paypulse.payment.client;

import com.paypulse.common.dto.ApiResponse;
import com.paypulse.common.dto.WalletResponse;
import com.paypulse.common.exception.PaymentFailedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Modern RestClient communicating with wallet-service for Saga debit and credit steps,
 * protected by Resilience4j Circuit Breaker against cascading failures.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WalletServiceClient {

    private final RestClient walletRestClient;

    private static final ParameterizedTypeReference<ApiResponse<WalletResponse>> WALLET_RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {};

    @CircuitBreaker(name = "walletService", fallbackMethod = "debitFallback")
    public WalletResponse debit(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId) {
        log.info("Calling wallet-service DEBIT for wallet [{}], amount: {}, txId: [{}]", walletId, amount, transactionId);

        try {
            ApiResponse<WalletResponse> response = walletRestClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/wallets/{walletId}/debit")
                            .queryParam("amount", amount)
                            .queryParam("transactionId", transactionId)
                            .queryParam("description", description)
                            .queryParam("referenceId", referenceId)
                            .build(walletId))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("Debit failed on wallet [{}]: status {} body {}", walletId, res.getStatusCode(), body);
                        throw new PaymentFailedException("Debit failed on wallet: " + body);
                    })
                    .body(WALLET_RESPONSE_TYPE);

            if (response == null || response.data() == null) {
                throw new PaymentFailedException("Null response received from wallet debit");
            }
            return response.data();
        } catch (PaymentFailedException pfe) {
            throw pfe;
        } catch (Exception e) {
            log.error("Exception during wallet debit: {}", e.getMessage());
            throw new PaymentFailedException("Wallet debit error: " + e.getMessage(), e);
        }
    }

    @CircuitBreaker(name = "walletService", fallbackMethod = "creditFallback")
    public WalletResponse credit(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId) {
        log.info("Calling wallet-service CREDIT for wallet [{}], amount: {}, txId: [{}]", walletId, amount, transactionId);

        try {
            ApiResponse<WalletResponse> response = walletRestClient.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/wallets/{walletId}/credit")
                            .queryParam("amount", amount)
                            .queryParam("transactionId", transactionId)
                            .queryParam("description", description)
                            .queryParam("referenceId", referenceId)
                            .build(walletId))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        String body = new String(res.getBody().readAllBytes());
                        log.error("Credit failed on wallet [{}]: status {} body {}", walletId, res.getStatusCode(), body);
                        throw new PaymentFailedException("Credit failed on wallet: " + body);
                    })
                    .body(WALLET_RESPONSE_TYPE);

            if (response == null || response.data() == null) {
                throw new PaymentFailedException("Null response received from wallet credit");
            }
            return response.data();
        } catch (PaymentFailedException pfe) {
            throw pfe;
        } catch (Exception e) {
            log.error("Exception during wallet credit: {}", e.getMessage());
            throw new PaymentFailedException("Wallet credit error: " + e.getMessage(), e);
        }
    }

    // =========================================================================
    // Resilience4j Fallback Handlers
    // =========================================================================

    public WalletResponse debitFallback(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId, Throwable t) {
        log.error("CIRCUIT BREAKER: Debit fallback triggered for wallet [{}] due to: {}", walletId, t.getMessage());
        throw new PaymentFailedException("Wallet Service is currently unavailable or circuit is open: " + t.getMessage(), t);
    }

    public WalletResponse creditFallback(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId, Throwable t) {
        log.error("CIRCUIT BREAKER: Credit fallback triggered for wallet [{}] due to: {}", walletId, t.getMessage());
        throw new PaymentFailedException("Wallet Service is currently unavailable or circuit is open: " + t.getMessage(), t);
    }
}

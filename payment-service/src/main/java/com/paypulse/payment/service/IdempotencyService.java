package com.paypulse.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.common.dto.PaymentInitiateResponse;
import com.paypulse.common.exception.DuplicateTransactionException;
import com.paypulse.common.exception.PayPulseException;
import com.paypulse.payment.entity.PaymentOrder;
import com.paypulse.payment.repository.PaymentOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Enterprise idempotency coordinator backed by Redis TTL keys.
 * Ensures zero double-charging or duplicate processing when clients retry requests.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {

    private final RedissonClient redissonClient;
    private final PaymentOrderRepository paymentOrderRepository;
    private final ObjectMapper objectMapper;

    @Value("${paypulse.idempotency.in-flight-ttl-seconds:120}")
    private long inFlightTtlSeconds;

    @Value("${paypulse.idempotency.completed-ttl-hours:24}")
    private long completedTtlHours;

    private static final String IDEMPOTENCY_PREFIX = "idempotency:";
    private static final String STATUS_PROCESSING = "PROCESSING";

    /**
     * Atomically attempts to claim the idempotency key.
     *
     * @param idempotencyKey client-supplied unique token
     * @return Optional containing previously completed response if key was already processed,
     *         or empty Optional if this is a fresh request that was successfully locked.
     * @throws DuplicateTransactionException if this request is currently being processed by another thread
     */
    public Optional<PaymentInitiateResponse> tryAcquire(String idempotencyKey) {
        String redisKey = IDEMPOTENCY_PREFIX + idempotencyKey;
        RBucket<String> bucket = redissonClient.getBucket(redisKey);

        // Atomic SETNX with in-flight TTL
        boolean acquired = bucket.setIfAbsent(STATUS_PROCESSING, Duration.ofSeconds(inFlightTtlSeconds));

        if (acquired) {
            log.info("Idempotency key [{}] claimed as in-flight", idempotencyKey);
            return Optional.empty();
        }

        // Key already exists! Inspect whether completed or currently in-flight
        String existingValue = bucket.get();
        if (STATUS_PROCESSING.equals(existingValue)) {
            log.warn("Concurrent request collision on idempotency key [{}]", idempotencyKey);
            throw new DuplicateTransactionException(idempotencyKey, 
                    "Transaction is currently in-flight. Please await completion.");
        }

        // If completed JSON is cached in Redis, deserialize and return immediately
        if (existingValue != null && existingValue.startsWith("{")) {
            try {
                PaymentInitiateResponse cachedResponse = objectMapper.readValue(existingValue, PaymentInitiateResponse.class);
                log.info("Returning cached completed payment response for idempotency key [{}]", idempotencyKey);
                return Optional.of(cachedResponse);
            } catch (JsonProcessingException e) {
                log.warn("Failed to deserialize cached idempotency response: {}", e.getMessage());
            }
        }

        // Fallback: check database for existing finalized payment
        Optional<PaymentOrder> existingOrder = paymentOrderRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOrder.isPresent()) {
            PaymentOrder order = existingOrder.get();
            PaymentInitiateResponse response = new PaymentInitiateResponse(
                    order.getId(),
                    order.getIdempotencyKey(),
                    order.getSourceWalletId(),
                    order.getTargetWalletId(),
                    order.getAmount(),
                    order.getCurrency(),
                    order.getStatus(),
                    "Previously processed transaction",
                    order.getCreatedAt()
            );
            return Optional.of(response);
        }

        throw new DuplicateTransactionException(idempotencyKey, 
                "Duplicate request detected for idempotency key: " + idempotencyKey);
    }

    /**
     * Caches successful completion of the payment under the idempotency key for 24h.
     */
    public void markCompleted(String idempotencyKey, PaymentInitiateResponse response) {
        String redisKey = IDEMPOTENCY_PREFIX + idempotencyKey;
        try {
            String json = objectMapper.writeValueAsString(response);
            RBucket<String> bucket = redissonClient.getBucket(redisKey);
            bucket.set(json, Duration.ofHours(completedTtlHours));
            log.info("Idempotency key [{}] marked COMPLETED with 24h TTL", idempotencyKey);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize completed payment response: {}", e.getMessage(), e);
        }
    }

    /**
     * Clears or releases the idempotency key on unexpected failure to allow safe retry.
     */
    public void release(String idempotencyKey) {
        String redisKey = IDEMPOTENCY_PREFIX + idempotencyKey;
        RBucket<String> bucket = redissonClient.getBucket(redisKey);
        bucket.delete();
        log.info("Released in-flight idempotency key [{}] after failure", idempotencyKey);
    }
}

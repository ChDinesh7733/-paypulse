package com.paypulse.payment.service.impl;

import com.paypulse.common.dto.PaymentInitiateRequest;
import com.paypulse.common.dto.PaymentInitiateResponse;
import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.events.TransactionEvent;
import com.paypulse.common.exception.PayPulseException;
import com.paypulse.payment.entity.PaymentOrder;
import com.paypulse.payment.event.PaymentEventPublisher;
import com.paypulse.payment.repository.PaymentOrderRepository;
import com.paypulse.payment.saga.PaymentSagaOrchestrator;
import com.paypulse.payment.service.IdempotencyService;
import com.paypulse.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final PaymentOrderRepository paymentOrderRepository;
    private final IdempotencyService idempotencyService;
    private final PaymentSagaOrchestrator sagaOrchestrator;
    private final PaymentEventPublisher eventPublisher;

    @Override
    public PaymentInitiateResponse initiatePayment(String idempotencyKey, PaymentInitiateRequest request) {
        log.info("Processing payment request for key [{}], amount: {} {}",
                idempotencyKey, request.amount(), request.currency());

        // 1. Idempotency Check with Redis TTL
        Optional<PaymentInitiateResponse> cached = idempotencyService.tryAcquire(idempotencyKey);
        if (cached.isPresent()) {
            return cached.get();
        }

        PaymentOrder order = PaymentOrder.builder()
                .idempotencyKey(idempotencyKey)
                .sourceWalletId(request.sourceWalletId())
                .targetWalletId(request.targetWalletId())
                .amount(request.amount())
                .currency(request.currency())
                .status(PaymentStatus.PENDING)
                .description(request.description() != null ? request.description() : "Peer-to-Peer Settlement")
                .build();

        PaymentOrder savedOrder = paymentOrderRepository.save(order);

        // 2. Stream PAYMENT_INITIATED event
        eventPublisher.publish(TransactionEvent.ofInitiated(
                savedOrder.getId(),
                idempotencyKey,
                savedOrder.getSourceWalletId(),
                savedOrder.getTargetWalletId(),
                savedOrder.getAmount(),
                savedOrder.getCurrency(),
                request.metadata()
        ));

        // 3. Orchestrate Distributed Saga with compensation on failure
        try {
            PaymentOrder completed = sagaOrchestrator.executeSaga(savedOrder);
            PaymentInitiateResponse response = mapToResponse(completed, "Payment processed successfully");

            // 4. Cache completion under idempotency key
            idempotencyService.markCompleted(idempotencyKey, response);
            return response;

        } catch (Exception e) {
            log.error("Payment settlement failed for key [{}]: {}", idempotencyKey, e.getMessage());
            idempotencyService.release(idempotencyKey);
            throw e;
        }
    }

    @Override
    public PaymentInitiateResponse getPayment(UUID paymentId) {
        PaymentOrder order = paymentOrderRepository.findById(paymentId)
                .orElseThrow(() -> new PayPulseException("PAYMENT_NOT_FOUND", "Payment [" + paymentId + "] not found"));
        return mapToResponse(order, "Payment retrieved successfully");
    }

    @Override
    public PaymentInitiateResponse getPaymentByIdempotencyKey(String idempotencyKey) {
        PaymentOrder order = paymentOrderRepository.findByIdempotencyKey(idempotencyKey)
                .orElseThrow(() -> new PayPulseException("PAYMENT_NOT_FOUND",
                        "Payment for idempotency key [" + idempotencyKey + "] not found"));
        return mapToResponse(order, "Payment retrieved successfully");
    }

    private PaymentInitiateResponse mapToResponse(PaymentOrder order, String message) {
        return new PaymentInitiateResponse(
                order.getId(),
                order.getIdempotencyKey(),
                order.getSourceWalletId(),
                order.getTargetWalletId(),
                order.getAmount(),
                order.getCurrency(),
                order.getStatus(),
                message,
                order.getCreatedAt() != null ? order.getCreatedAt() : Instant.now()
        );
    }
}

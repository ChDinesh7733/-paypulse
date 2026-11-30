package com.paypulse.payment.saga;

import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.enums.SagaStepStatus;
import com.paypulse.common.events.TransactionEvent;
import com.paypulse.common.exception.SagaExecutionException;
import com.paypulse.payment.client.WalletServiceClient;
import com.paypulse.payment.entity.PaymentOrder;
import com.paypulse.payment.entity.SagaStepLog;
import com.paypulse.payment.event.PaymentEventPublisher;
import com.paypulse.payment.metrics.PaymentMetrics;
import com.paypulse.payment.repository.PaymentOrderRepository;
import com.paypulse.payment.repository.SagaStepLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Saga Orchestrator coordinating multi-service payment settlements
 * with automated backward recovery (compensating transactions)
 * and real-time Prometheus metrics instrumentation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentSagaOrchestrator {

    private final WalletServiceClient walletServiceClient;
    private final PaymentOrderRepository paymentOrderRepository;
    private final SagaStepLogRepository sagaStepLogRepository;
    private final PaymentEventPublisher paymentEventPublisher;
    private final PaymentMetrics paymentMetrics;

    private static final String STEP_DEBIT_SOURCE = "DEBIT_SOURCE_WALLET";
    private static final String STEP_CREDIT_TARGET = "CREDIT_TARGET_WALLET";
    private static final String STEP_COMPENSATE_SOURCE = "COMPENSATE_SOURCE_WALLET";

    public PaymentOrder executeSaga(PaymentOrder order) {
        long startTime = System.currentTimeMillis();
        log.info("Starting Saga execution for payment order [{}]", order.getId());
        order.setStatus(PaymentStatus.PROCESSING);
        paymentOrderRepository.save(order);

        boolean sourceDebited = false;

        try {
            // =========================================================================
            // Step 1: Debit Source Wallet (Forward Step)
            // =========================================================================
            logStep(order, STEP_DEBIT_SOURCE, SagaStepStatus.STARTED, "Initiating debit on source wallet");
            walletServiceClient.debit(
                    order.getSourceWalletId(),
                    order.getAmount(),
                    order.getId(),
                    "Payment debit: " + order.getDescription(),
                    order.getIdempotencyKey()
            );
            sourceDebited = true;
            logStep(order, STEP_DEBIT_SOURCE, SagaStepStatus.SUCCEEDED, "Source wallet successfully debited");

            // =========================================================================
            // Step 2: Credit Target Wallet (Forward Step)
            // =========================================================================
            logStep(order, STEP_CREDIT_TARGET, SagaStepStatus.STARTED, "Initiating credit on target wallet");
            walletServiceClient.credit(
                    order.getTargetWalletId(),
                    order.getAmount(),
                    order.getId(),
                    "Payment credit: " + order.getDescription(),
                    order.getIdempotencyKey()
            );
            logStep(order, STEP_CREDIT_TARGET, SagaStepStatus.SUCCEEDED, "Target wallet successfully credited");

            // =========================================================================
            // Settlement Success
            // =========================================================================
            order.setStatus(PaymentStatus.COMPLETED);
            PaymentOrder finalized = paymentOrderRepository.save(order);

            // Record Prometheus metrics
            long duration = System.currentTimeMillis() - startTime;
            paymentMetrics.recordSuccess(duration);

            // Stream completion event to Kafka
            paymentEventPublisher.publish(TransactionEvent.ofCompleted(
                    order.getId(),
                    order.getIdempotencyKey(),
                    order.getSourceWalletId(),
                    order.getTargetWalletId(),
                    order.getAmount(),
                    order.getCurrency(),
                    null
            ));

            log.info("Saga execution succeeded for payment [{}] in {}ms", order.getId(), duration);
            return finalized;

        } catch (Exception e) {
            log.error("Saga step execution failed for payment [{}]: {}", order.getId(), e.getMessage(), e);

            if (sourceDebited) {
                // =====================================================================
                // Compensating Rollback: Reverse Step 1 by crediting source wallet
                // =====================================================================
                log.warn("Executing compensating rollback on source wallet [{}]", order.getSourceWalletId());
                logStep(order, STEP_COMPENSATE_SOURCE, SagaStepStatus.COMPENSATING, "Compensating source debit failure: " + e.getMessage());

                try {
                    walletServiceClient.credit(
                            order.getSourceWalletId(),
                            order.getAmount(),
                            order.getId(),
                            "Compensating rollback for failed payment",
                            "COMP-" + order.getIdempotencyKey()
                    );
                    logStep(order, STEP_COMPENSATE_SOURCE, SagaStepStatus.COMPENSATED, "Source wallet compensation successful");
                    order.setStatus(PaymentStatus.COMPENSATED);
                    paymentMetrics.recordCompensated();
                } catch (Exception compEx) {
                    log.error("CRITICAL: Compensation failed for payment [{}]: {}", order.getId(), compEx.getMessage(), compEx);
                    logStep(order, STEP_COMPENSATE_SOURCE, SagaStepStatus.FAILED, "Compensation failed: " + compEx.getMessage());
                    order.setStatus(PaymentStatus.FAILED);
                    paymentMetrics.recordFailure();
                }
            } else {
                logStep(order, STEP_DEBIT_SOURCE, SagaStepStatus.FAILED, e.getMessage());
                order.setStatus(PaymentStatus.FAILED);
                paymentMetrics.recordFailure();
            }

            order.setFailureReason(e.getMessage());
            paymentOrderRepository.save(order);

            // Stream failure / compensation event to Kafka
            paymentEventPublisher.publish(TransactionEvent.ofFailed(
                    order.getId(),
                    order.getIdempotencyKey(),
                    order.getSourceWalletId(),
                    order.getTargetWalletId(),
                    order.getAmount(),
                    order.getCurrency(),
                    e.getMessage(),
                    null
            ));

            throw new SagaExecutionException(order.getId().toString(), 
                    sourceDebited ? STEP_CREDIT_TARGET : STEP_DEBIT_SOURCE, e.getMessage(), e);
        }
    }

    private void logStep(PaymentOrder order, String stepName, SagaStepStatus status, String details) {
        SagaStepLog stepLog = SagaStepLog.builder()
                .paymentId(order.getId())
                .stepName(stepName)
                .status(status)
                .details(details)
                .build();
        sagaStepLogRepository.save(stepLog);
    }
}

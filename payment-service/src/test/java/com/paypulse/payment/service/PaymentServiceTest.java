package com.paypulse.payment.service;

import com.paypulse.common.dto.PaymentInitiateRequest;
import com.paypulse.common.dto.PaymentInitiateResponse;
import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.enums.SagaStepStatus;
import com.paypulse.common.exception.PaymentFailedException;
import com.paypulse.common.exception.SagaExecutionException;
import com.paypulse.payment.client.WalletServiceClient;
import com.paypulse.payment.entity.PaymentOrder;
import com.paypulse.payment.event.PaymentEventPublisher;
import com.paypulse.payment.repository.PaymentOrderRepository;
import com.paypulse.payment.repository.SagaStepLogRepository;
import com.paypulse.payment.saga.PaymentSagaOrchestrator;
import com.paypulse.payment.service.impl.PaymentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentOrderRepository paymentOrderRepository;

    @Mock
    private SagaStepLogRepository sagaStepLogRepository;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private PaymentEventPublisher eventPublisher;

    @Mock
    private WalletServiceClient walletServiceClient;

    @Mock
    private com.paypulse.payment.metrics.PaymentMetrics paymentMetrics;

    private PaymentSagaOrchestrator sagaOrchestrator;
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        sagaOrchestrator = new PaymentSagaOrchestrator(
                walletServiceClient, paymentOrderRepository, sagaStepLogRepository, eventPublisher, paymentMetrics);

        paymentService = new PaymentServiceImpl(
                paymentOrderRepository, idempotencyService, sagaOrchestrator, eventPublisher);
    }

    @Test
    void testInitiatePayment_Success() {
        String key = "test-idemp-1";
        UUID source = UUID.randomUUID();
        UUID target = UUID.randomUUID();

        PaymentInitiateRequest request = new PaymentInitiateRequest(
                key, source, target, new BigDecimal("100.00"), Currency.USD, "Test payment", null
        );

        when(idempotencyService.tryAcquire(key)).thenReturn(Optional.empty());

        PaymentOrder order = PaymentOrder.builder()
                .id(UUID.randomUUID())
                .idempotencyKey(key)
                .sourceWalletId(source)
                .targetWalletId(target)
                .amount(new BigDecimal("100.00"))
                .currency(Currency.USD)
                .status(PaymentStatus.PENDING)
                .createdAt(Instant.now())
                .build();

        when(paymentOrderRepository.save(any(PaymentOrder.class))).thenReturn(order);

        PaymentInitiateResponse response = paymentService.initiatePayment(key, request);

        assertThat(response).isNotNull();
        assertThat(response.idempotencyKey()).isEqualTo(key);
        verify(walletServiceClient).debit(eq(source), any(), any(), any(), eq(key));
        verify(walletServiceClient).credit(eq(target), any(), any(), any(), eq(key));
        verify(idempotencyService).markCompleted(eq(key), any());
    }

    @Test
    void testInitiatePayment_IdempotentCachedHit() {
        String key = "test-idemp-cached";
        PaymentInitiateResponse cachedResponse = new PaymentInitiateResponse(
                UUID.randomUUID(), key, UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("50.00"), Currency.USD, PaymentStatus.COMPLETED, "Cached", Instant.now()
        );

        when(idempotencyService.tryAcquire(key)).thenReturn(Optional.of(cachedResponse));

        PaymentInitiateRequest request = new PaymentInitiateRequest(
                key, cachedResponse.sourceWalletId(), cachedResponse.targetWalletId(),
                new BigDecimal("50.00"), Currency.USD, "Test", null
        );

        PaymentInitiateResponse result = paymentService.initiatePayment(key, request);

        assertThat(result).isSameAs(cachedResponse);
        verifyNoInteractions(walletServiceClient);
        verifyNoInteractions(paymentOrderRepository);
    }

    @Test
    void testSaga_CompensatesWhenCreditFails() {
        UUID paymentId = UUID.randomUUID();
        String key = "test-saga-comp";
        UUID source = UUID.randomUUID();
        UUID target = UUID.randomUUID();

        PaymentOrder order = PaymentOrder.builder()
                .id(paymentId)
                .idempotencyKey(key)
                .sourceWalletId(source)
                .targetWalletId(target)
                .amount(new BigDecimal("50.00"))
                .currency(Currency.USD)
                .status(PaymentStatus.PENDING)
                .build();

        // Step 1 debit succeeds
        when(walletServiceClient.debit(eq(source), any(), eq(paymentId), any(), eq(key)))
                .thenReturn(null);

        // Step 2 credit fails
        when(walletServiceClient.credit(eq(target), any(), eq(paymentId), any(), eq(key)))
                .thenThrow(new PaymentFailedException("Target wallet connection error"));

        assertThatThrownBy(() -> sagaOrchestrator.executeSaga(order))
                .isInstanceOf(SagaExecutionException.class);

        // Verify compensating rollback: source wallet credited back
        verify(walletServiceClient).credit(eq(source), any(), eq(paymentId), contains("Compensating"), any());
        assertThat(order.getStatus()).isEqualTo(PaymentStatus.COMPENSATED);
    }
}

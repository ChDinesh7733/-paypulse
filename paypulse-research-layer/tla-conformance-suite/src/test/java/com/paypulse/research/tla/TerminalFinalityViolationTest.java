package com.paypulse.research.tla;

import com.paypulse.research.tla.exception.InvalidStateTransitionException;
import com.paypulse.research.tla.exception.TlaInvariantViolationException;
import com.paypulse.research.tla.model.dto.CreatePaymentRequest;
import com.paypulse.research.tla.model.dto.PaymentLifecycleResponse;
import com.paypulse.research.tla.model.dto.TransitionRequest;
import com.paypulse.research.tla.model.enums.PaymentAction;
import com.paypulse.research.tla.model.enums.PaymentState;
import com.paypulse.research.tla.service.PaymentLifecycleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class TerminalFinalityViolationTest {

    @Autowired
    private PaymentLifecycleService lifecycleService;

    @Test
    @DisplayName("Verify terminal states (REFUNDED, FAILED) cannot be reopened and enforce InvTerminalFinality")
    @Transactional
    public void testTerminalFinalityEnforcement() {
        // 1. Progress to REFUNDED (terminal state)
        CreatePaymentRequest createReq = CreatePaymentRequest.builder()
                .idempotencyKey("IDEM-TERMINAL-001")
                .debtorAccount("ACC-BUYER-TLA-04")
                .creditorAccount("ACC-SELLER-TLA-04")
                .amountUsd(new BigDecimal("100.00"))
                .authTtlMs(500_000L)
                .build();

        PaymentLifecycleResponse p = lifecycleService.createPayment(createReq, "CORR-TERM-1");
        p = lifecycleService.transitionPayment(p.getPaymentId(), TransitionRequest.builder().action(PaymentAction.AUTHORIZE).build(), "CORR-TERM-2");
        p = lifecycleService.transitionPayment(p.getPaymentId(), TransitionRequest.builder().action(PaymentAction.CAPTURE).build(), "CORR-TERM-3");
        p = lifecycleService.transitionPayment(p.getPaymentId(), TransitionRequest.builder().action(PaymentAction.SETTLE).build(), "CORR-TERM-4");
        p = lifecycleService.transitionPayment(p.getPaymentId(), TransitionRequest.builder().action(PaymentAction.REFUND).build(), "CORR-TERM-5");

        assertEquals(PaymentState.REFUNDED, p.getState());
        final String refundedPaymentId = p.getPaymentId();

        // 2. Attempt illegal transition out of terminal state: REFUNDED -> CAPTURE
        assertThrows(
                RuntimeException.class,
                () -> lifecycleService.transitionPayment(
                        refundedPaymentId,
                        TransitionRequest.builder().action(PaymentAction.CAPTURE).build(),
                        "CORR-TERM-ILLEGAL-CAPTURE"
                )
        );

        // 3. Verify payment is strictly immutable in REFUNDED state
        PaymentLifecycleResponse finalCheck = lifecycleService.getPaymentById(refundedPaymentId);
        assertEquals(PaymentState.REFUNDED, finalCheck.getState());
    }

    @Test
    @DisplayName("Verify FAILED payment cannot transition to SETTLED (InvNoSettleAfterFail)")
    @Transactional
    public void testFailedPaymentCannotSettle() {
        CreatePaymentRequest createReq = CreatePaymentRequest.builder()
                .idempotencyKey("IDEM-FAILED-002")
                .debtorAccount("ACC-BUYER-TLA-05")
                .creditorAccount("ACC-SELLER-TLA-05")
                .amountUsd(new BigDecimal("75.00"))
                .authTtlMs(500_000L)
                .build();

        PaymentLifecycleResponse p = lifecycleService.createPayment(createReq, "CORR-FAIL-1");
        p = lifecycleService.transitionPayment(p.getPaymentId(), TransitionRequest.builder().action(PaymentAction.FAIL).build(), "CORR-FAIL-2");
        assertEquals(PaymentState.FAILED, p.getState());
        final String failedPaymentId = p.getPaymentId();

        // Attempt to SETTLE a failed payment
        assertThrows(
                RuntimeException.class,
                () -> lifecycleService.transitionPayment(
                        failedPaymentId,
                        TransitionRequest.builder().action(PaymentAction.SETTLE).build(),
                        "CORR-FAIL-SETTLE"
                )
        );

        PaymentLifecycleResponse finalCheck = lifecycleService.getPaymentById(p.getPaymentId());
        assertEquals(PaymentState.FAILED, finalCheck.getState());
    }
}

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
public class AuthorizationExpiryInvariantTest {

    @Autowired
    private PaymentLifecycleService lifecycleService;

    @Test
    @DisplayName("Verify authorization expiration enforces InvAuthExpiryInvariance and rejects late captures")
    @Transactional
    public void testAuthorizationExpiryRejectsCapture() {
        CreatePaymentRequest createReq = CreatePaymentRequest.builder()
                .idempotencyKey("IDEM-AUTH-EXPIRY-001")
                .debtorAccount("ACC-BUYER-TLA-02")
                .creditorAccount("ACC-SELLER-TLA-02")
                .amountUsd(new BigDecimal("150.00"))
                .authTtlMs(100_000L)
                .build();

        PaymentLifecycleResponse p1 = lifecycleService.createPayment(createReq, "CORR-EXP-1");
        assertEquals(PaymentState.INIT, p1.getState());

        // 1. Authorize
        PaymentLifecycleResponse p2 = lifecycleService.transitionPayment(
                p1.getPaymentId(),
                TransitionRequest.builder().action(PaymentAction.AUTHORIZE).build(),
                "CORR-EXP-2"
        );
        assertEquals(PaymentState.AUTHORIZED, p2.getState());
        assertFalse(p2.isAuthExpired());

        // 2. Trigger Expire Authorization Action: AUTHORIZED -> FAILED
        PaymentLifecycleResponse p3 = lifecycleService.transitionPayment(
                p1.getPaymentId(),
                TransitionRequest.builder().action(PaymentAction.EXPIRE_AUTH).build(),
                "CORR-EXP-3"
        );
        assertEquals(PaymentState.FAILED, p3.getState());
        assertTrue(p3.isAuthExpired());

        // 3. Attempt to capture expired authorization -> must be rejected
        assertThrows(
                RuntimeException.class,
                () -> lifecycleService.transitionPayment(
                        p1.getPaymentId(),
                        TransitionRequest.builder().action(PaymentAction.CAPTURE).build(),
                        "CORR-EXP-LATE-CAPTURE"
                )
        );

        // Payment must remain FAILED
        PaymentLifecycleResponse current = lifecycleService.getPaymentById(p1.getPaymentId());
        assertEquals(PaymentState.FAILED, current.getState());
        assertTrue(current.isAuthExpired());
    }
}

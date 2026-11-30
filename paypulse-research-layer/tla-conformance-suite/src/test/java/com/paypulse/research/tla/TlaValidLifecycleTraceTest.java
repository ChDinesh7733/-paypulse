package com.paypulse.research.tla;

import com.paypulse.research.tla.model.dto.CreatePaymentRequest;
import com.paypulse.research.tla.model.dto.PaymentLifecycleResponse;
import com.paypulse.research.tla.model.dto.TransitionAuditDto;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class TlaValidLifecycleTraceTest {

    @Autowired
    private PaymentLifecycleService lifecycleService;

    @Test
    @DisplayName("Verify complete valid lifecycle trace INIT -> AUTHORIZED -> CAPTURED -> SETTLED -> REFUNDED")
    @Transactional
    public void testValidLifecycleTrace() {
        // 1. Create Payment (INIT)
        CreatePaymentRequest createReq = CreatePaymentRequest.builder()
                .idempotencyKey("IDEM-TRACE-VALID-001")
                .debtorAccount("ACC-BUYER-TLA-01")
                .creditorAccount("ACC-SELLER-TLA-01")
                .amountUsd(new BigDecimal("250.00"))
                .authTtlMs(300_000L) // 5 minutes
                .build();

        PaymentLifecycleResponse p1 = lifecycleService.createPayment(createReq, "CORR-TRACE-1");
        assertNotNull(p1);
        assertEquals(PaymentState.INIT, p1.getState());
        assertEquals(0, p1.getCaptureCount());
        assertFalse(p1.isAuthExpired());

        // 2. Authorize: INIT -> AUTHORIZED
        PaymentLifecycleResponse p2 = lifecycleService.transitionPayment(
                p1.getPaymentId(),
                TransitionRequest.builder().action(PaymentAction.AUTHORIZE).build(),
                "CORR-TRACE-2"
        );
        assertEquals(PaymentState.AUTHORIZED, p2.getState());

        // 3. Capture: AUTHORIZED -> CAPTURED
        PaymentLifecycleResponse p3 = lifecycleService.transitionPayment(
                p1.getPaymentId(),
                TransitionRequest.builder().action(PaymentAction.CAPTURE).build(),
                "CORR-TRACE-3"
        );
        assertEquals(PaymentState.CAPTURED, p3.getState());
        assertEquals(1, p3.getCaptureCount());

        // 4. Settle: CAPTURED -> SETTLED
        PaymentLifecycleResponse p4 = lifecycleService.transitionPayment(
                p1.getPaymentId(),
                TransitionRequest.builder().action(PaymentAction.SETTLE).build(),
                "CORR-TRACE-4"
        );
        assertEquals(PaymentState.SETTLED, p4.getState());
        assertNotNull(p4.getSettledEpochMs());

        // 5. Refund: SETTLED -> REFUNDED
        PaymentLifecycleResponse p5 = lifecycleService.transitionPayment(
                p1.getPaymentId(),
                TransitionRequest.builder().action(PaymentAction.REFUND).build(),
                "CORR-TRACE-5"
        );
        assertEquals(PaymentState.REFUNDED, p5.getState());

        // 6. Audit Trail Verification
        List<TransitionAuditDto> transitions = lifecycleService.getTransitions(p1.getPaymentId());
        assertNotNull(transitions);
        assertTrue(transitions.size() >= 5);
        transitions.forEach(t -> assertTrue(t.isInvariantCheckPassed()));
    }
}

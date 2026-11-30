package com.paypulse.research.tla;

import com.paypulse.research.tla.model.dto.CreatePaymentRequest;
import com.paypulse.research.tla.model.dto.PaymentLifecycleResponse;
import com.paypulse.research.tla.model.entity.PaymentLifecycleEntity;
import com.paypulse.research.tla.repository.PaymentLifecycleRepository;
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
public class IdempotentTransitionReplayTest {

    @Autowired
    private PaymentLifecycleService lifecycleService;

    @Autowired
    private PaymentLifecycleRepository paymentRepository;

    @Test
    @DisplayName("Verify identical idempotency key yields cached payment with 0 duplicate ledger records")
    @Transactional
    public void testIdempotentReplayNoDuplicate() {
        String key = "IDEM-TLA-KEY-77001";
        CreatePaymentRequest request = CreatePaymentRequest.builder()
                .idempotencyKey(key)
                .debtorAccount("ACC-BUYER-TLA-03")
                .creditorAccount("ACC-SELLER-TLA-03")
                .amountUsd(new BigDecimal("500.00"))
                .authTtlMs(600_000L)
                .build();

        // 1. Initial creation
        PaymentLifecycleResponse firstResp = lifecycleService.createPayment(request, "CORR-IDEM-1");
        assertNotNull(firstResp);
        assertFalse(firstResp.isIdempotentReplay());

        // 2. Replay with identical key
        PaymentLifecycleResponse secondResp = lifecycleService.createPayment(request, "CORR-IDEM-2");
        assertNotNull(secondResp);
        assertTrue(secondResp.isIdempotentReplay());
        assertEquals(firstResp.getPaymentId(), secondResp.getPaymentId());
        assertEquals(firstResp.getAmountUsd(), secondResp.getAmountUsd());

        // 3. Verify exactly one payment in database
        List<PaymentLifecycleEntity> payments = paymentRepository.findAll().stream()
                .filter(p -> p.getIdempotencyKey().equals(key))
                .toList();

        assertEquals(1, payments.size(), "Strictly 1 payment record must exist for idempotency key");
    }
}

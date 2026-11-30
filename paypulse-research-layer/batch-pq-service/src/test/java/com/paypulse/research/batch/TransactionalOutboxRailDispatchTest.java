package com.paypulse.research.batch;

import com.paypulse.research.batch.model.dto.BatchDetailsResponse;
import com.paypulse.research.batch.model.dto.CreateBatchRequest;
import com.paypulse.research.batch.model.dto.PaymentItemDto;
import com.paypulse.research.batch.model.entity.BatchedPaymentEntity;
import com.paypulse.research.batch.model.entity.OutboxEventEntity;
import com.paypulse.research.batch.model.entity.PaymentBatchEntity;
import com.paypulse.research.batch.model.enums.BatchStatus;
import com.paypulse.research.batch.model.enums.OutboxStatus;
import com.paypulse.research.batch.model.enums.SettlementRail;
import com.paypulse.research.batch.repository.BatchedPaymentRepository;
import com.paypulse.research.batch.repository.OutboxEventRepository;
import com.paypulse.research.batch.repository.PaymentBatchRepository;
import com.paypulse.research.batch.service.BatchAggregationService;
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
@DisplayName("Test 4: Transactional Outbox Pattern & Rail Dispatch Integration")
class TransactionalOutboxRailDispatchTest {

    @Autowired
    private BatchAggregationService batchAggregationService;

    @Autowired
    private PaymentBatchRepository batchRepository;

    @Autowired
    private BatchedPaymentRepository paymentRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Test
    @Transactional
    @DisplayName("Should atomically persist batch, leaves, and outbox event, then dispatch to FedNow rail")
    void shouldCreateBatchWithTransactionalOutboxAndDispatch() {
        CreateBatchRequest request = CreateBatchRequest.builder()
                .rail(SettlementRail.FEDNOW)
                .payments(List.of(
                        PaymentItemDto.builder()
                                .paymentId("PAY-TX-001")
                                .debtorAccount("ACC-DEBTOR-A")
                                .creditorAccount("ACC-CREDITOR-B")
                                .amountUsd(new BigDecimal("150.00"))
                                .rail(SettlementRail.FEDNOW)
                                .build(),
                        PaymentItemDto.builder()
                                .paymentId("PAY-TX-002")
                                .debtorAccount("ACC-DEBTOR-C")
                                .creditorAccount("ACC-CREDITOR-D")
                                .amountUsd(new BigDecimal("250.50"))
                                .rail(SettlementRail.FEDNOW)
                                .build(),
                        PaymentItemDto.builder()
                                .paymentId("PAY-TX-003")
                                .debtorAccount("ACC-DEBTOR-E")
                                .creditorAccount("ACC-CREDITOR-F")
                                .amountUsd(new BigDecimal("99.95"))
                                .rail(SettlementRail.FEDNOW)
                                .build()
                ))
                .build();

        BatchDetailsResponse response = batchAggregationService.createBatchAndSign(request);

        assertNotNull(response);
        assertNotNull(response.getBatchId());
        assertEquals(3, response.getPaymentCount());
        assertEquals(new BigDecimal("500.45"), response.getTotalVolumeUsd());
        assertEquals(BatchStatus.DISPATCHED, response.getStatus());
        assertEquals(SettlementRail.FEDNOW, response.getRail());
        assertNotNull(response.getMerkleRootHex());
        assertNotNull(response.getPqSignatureHex());

        // Verify Database Persistence
        PaymentBatchEntity persistedBatch = batchRepository.findById(response.getBatchId()).orElse(null);
        assertNotNull(persistedBatch);
        assertEquals(BatchStatus.DISPATCHED, persistedBatch.getStatus());
        assertNotNull(persistedBatch.getDispatchedEpochMs());

        // Verify Batched Payments
        List<BatchedPaymentEntity> persistedPayments = paymentRepository.findByBatchIdOrderByLeafIndexAsc(response.getBatchId());
        assertEquals(3, persistedPayments.size());
        assertEquals(0, persistedPayments.get(0).getLeafIndex());
        assertEquals(1, persistedPayments.get(1).getLeafIndex());
        assertEquals(2, persistedPayments.get(2).getLeafIndex());
        assertEquals("PAY-TX-001", persistedPayments.get(0).getPaymentId());

        // Verify Outbox Event
        List<OutboxEventEntity> outboxEvents = outboxEventRepository.findByAggregateId(response.getBatchId());
        assertEquals(1, outboxEvents.size());
        OutboxEventEntity outboxEvent = outboxEvents.get(0);
        assertEquals("BATCH_SIGNED_PQ", outboxEvent.getEventType());
        assertEquals(OutboxStatus.DISPATCHED, outboxEvent.getStatus());
        assertNotNull(outboxEvent.getProcessedEpochMs());
        assertTrue(outboxEvent.getPayload().contains(response.getBatchId()));
    }
}

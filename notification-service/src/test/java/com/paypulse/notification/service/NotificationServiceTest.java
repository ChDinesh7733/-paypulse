package com.paypulse.notification.service;

import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.EventType;
import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.events.TransactionEvent;
import com.paypulse.common.exception.PayPulseException;
import com.paypulse.notification.entity.AuditLog;
import com.paypulse.notification.entity.ReceiptRecord;
import com.paypulse.notification.pdf.PdfReceiptGenerator;
import com.paypulse.notification.repository.AuditLogRepository;
import com.paypulse.notification.repository.ReceiptRecordRepository;
import com.paypulse.notification.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private ReceiptRecordRepository receiptRecordRepository;

    @Mock
    private PdfReceiptGenerator pdfReceiptGenerator;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationServiceImpl(auditLogRepository, receiptRecordRepository, pdfReceiptGenerator);
    }

    @Test
    void testProcessPaymentEvent_Completed_GeneratesReceipt() {
        UUID txId = UUID.randomUUID();
        TransactionEvent event = TransactionEvent.ofCompleted(
                txId, "idemp-key-1", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("250.00"), Currency.USD, null
        );

        byte[] fakePdf = "%PDF-1.4 Mock receipt content".getBytes(StandardCharsets.UTF_8);
        when(receiptRecordRepository.findByTransactionId(txId)).thenReturn(Optional.empty());
        when(pdfReceiptGenerator.generateReceipt(event)).thenReturn(fakePdf);

        notificationService.processPaymentEvent(event);

        verify(auditLogRepository).save(any(AuditLog.class));
        verify(pdfReceiptGenerator).generateReceipt(event);
        verify(receiptRecordRepository).save(any(ReceiptRecord.class));
    }

    @Test
    void testProcessPaymentEvent_Initiated_OnlyLogsAudit() {
        UUID txId = UUID.randomUUID();
        TransactionEvent event = TransactionEvent.ofInitiated(
                txId, "idemp-key-init", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("100.00"), Currency.USD, null
        );

        notificationService.processPaymentEvent(event);

        verify(auditLogRepository).save(any(AuditLog.class));
        verifyNoInteractions(pdfReceiptGenerator);
        verify(receiptRecordRepository, never()).save(any());
    }

    @Test
    void testGetReceiptPdf_Success() {
        UUID txId = UUID.randomUUID();
        byte[] pdfBytes = "%PDF-1.4 Data".getBytes(StandardCharsets.UTF_8);

        ReceiptRecord record = ReceiptRecord.builder()
                .id(UUID.randomUUID())
                .transactionId(txId)
                .pdfData(pdfBytes)
                .amount(new BigDecimal("100.00"))
                .currency(Currency.USD)
                .build();

        when(receiptRecordRepository.findByTransactionId(txId)).thenReturn(Optional.of(record));

        byte[] result = notificationService.getReceiptPdf(txId);
        assertThat(result).isEqualTo(pdfBytes);
    }

    @Test
    void testGetReceiptPdf_NotFound() {
        UUID txId = UUID.randomUUID();
        when(receiptRecordRepository.findByTransactionId(txId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.getReceiptPdf(txId))
                .isInstanceOf(PayPulseException.class)
                .hasMessageContaining("Receipt not found");
    }

    @Test
    void testPdfReceiptGenerator_GeneratesValidPdfBytes() {
        PdfReceiptGenerator generator = new PdfReceiptGenerator();
        TransactionEvent event = TransactionEvent.ofCompleted(
                UUID.randomUUID(), "test-pdf-idemp", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("499.99"), Currency.USD, null
        );

        byte[] pdf = generator.generateReceipt(event);

        assertThat(pdf).isNotNull();
        assertThat(pdf.length).isGreaterThan(500);
        // Verify standard PDF header magic number %PDF-
        String header = new String(pdf, 0, 5, StandardCharsets.US_ASCII);
        assertThat(header).isEqualTo("%PDF-");
    }
}

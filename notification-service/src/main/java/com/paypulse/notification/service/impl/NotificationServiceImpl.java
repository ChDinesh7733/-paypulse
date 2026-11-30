package com.paypulse.notification.service.impl;

import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.events.TransactionEvent;
import com.paypulse.common.exception.PayPulseException;
import com.paypulse.notification.dto.AuditLogResponse;
import com.paypulse.notification.entity.AuditLog;
import com.paypulse.notification.entity.ReceiptRecord;
import com.paypulse.notification.pdf.PdfReceiptGenerator;
import com.paypulse.notification.repository.AuditLogRepository;
import com.paypulse.notification.repository.ReceiptRecordRepository;
import com.paypulse.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final AuditLogRepository auditLogRepository;
    private final ReceiptRecordRepository receiptRecordRepository;
    private final PdfReceiptGenerator pdfReceiptGenerator;

    @Override
    @Transactional
    public void processPaymentEvent(TransactionEvent event) {
        log.info("Persisting audit log for event [{}] txId [{}]", event.eventId(), event.transactionId());

        AuditLog auditLog = AuditLog.builder()
                .eventId(event.eventId())
                .transactionId(event.transactionId())
                .idempotencyKey(event.idempotencyKey())
                .eventType(event.eventType())
                .status(event.status())
                .amount(event.amount())
                .currency(event.currency())
                .sourceWalletId(event.sourceWalletId())
                .targetWalletId(event.targetWalletId())
                .failureReason(event.failureReason())
                .eventTimestamp(event.timestamp())
                .build();

        auditLogRepository.save(auditLog);

        // On COMPLETED payment, automatically generate and store the official PDF receipt
        if (event.status() == PaymentStatus.COMPLETED) {
            if (receiptRecordRepository.findByTransactionId(event.transactionId()).isEmpty()) {
                byte[] pdfBytes = pdfReceiptGenerator.generateReceipt(event);

                ReceiptRecord record = ReceiptRecord.builder()
                        .transactionId(event.transactionId())
                        .idempotencyKey(event.idempotencyKey())
                        .amount(event.amount())
                        .currency(event.currency())
                        .pdfData(pdfBytes)
                        .build();

                receiptRecordRepository.save(record);
                log.info("PDF receipt generated and persisted for transaction [{}]", event.transactionId());
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getReceiptPdf(UUID transactionId) {
        ReceiptRecord record = receiptRecordRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new PayPulseException("RECEIPT_NOT_FOUND",
                        "Receipt not found for transaction [" + transactionId + "]"));
        return record.getPdfData();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogsForTransaction(UUID transactionId) {
        return auditLogRepository.findByTransactionIdOrderByRecordedAtDesc(transactionId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private AuditLogResponse mapToResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getEventId(),
                log.getTransactionId(),
                log.getIdempotencyKey(),
                log.getEventType(),
                log.getStatus(),
                log.getAmount(),
                log.getCurrency(),
                log.getSourceWalletId(),
                log.getTargetWalletId(),
                log.getFailureReason(),
                log.getEventTimestamp(),
                log.getRecordedAt()
        );
    }
}

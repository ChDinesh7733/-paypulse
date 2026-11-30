package com.paypulse.notification.service;

import com.paypulse.common.events.TransactionEvent;
import com.paypulse.notification.dto.AuditLogResponse;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    void processPaymentEvent(TransactionEvent event);

    byte[] getReceiptPdf(UUID transactionId);

    List<AuditLogResponse> getAuditLogsForTransaction(UUID transactionId);
}

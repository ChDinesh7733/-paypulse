package com.paypulse.notification.controller;

import com.paypulse.common.dto.ApiResponse;
import com.paypulse.notification.dto.AuditLogResponse;
import com.paypulse.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Notification & Audit Controller", description = "Endpoints for downloading PDF receipts and querying transaction audit trails")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping(value = "/receipts/{transactionId}", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Download PDF Receipt", description = "Downloads official OpenPDF transaction receipt document")
    public ResponseEntity<byte[]> downloadReceipt(
            @Parameter(description = "Transaction UUID") @PathVariable UUID transactionId) {

        log.info("Request to download PDF receipt for transaction [{}]", transactionId);
        byte[] pdfBytes = notificationService.getReceiptPdf(transactionId);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"paypulse_receipt_" + transactionId + ".pdf\"")
                .body(pdfBytes);
    }

    @GetMapping("/audit/{transactionId}")
    @Operation(summary = "Get Audit Trail", description = "Fetches immutable chronological event audit log for a transaction")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getAuditTrail(
            @Parameter(description = "Transaction UUID") @PathVariable UUID transactionId) {

        List<AuditLogResponse> logs = notificationService.getAuditLogsForTransaction(transactionId);
        return ResponseEntity.ok(ApiResponse.success(logs, "Audit trail retrieved successfully"));
    }
}

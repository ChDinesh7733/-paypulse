package com.paypulse.payment.instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Direct Instant Payments Clearing Rail & Stand-In Processing (STIP) Engine.
 * Supports FedNow (US), UPI 2.0 (India), SEPA Inst (EU), and Pix (Brazil).
 * Provides automated cutover to STIP when bank core banking system latency exceeds 300ms SLA.
 */
@Service
public class InstantRailService {

    private static final Logger log = LoggerFactory.getLogger(InstantRailService.class);

    public static final int BANK_TIMEOUT_THRESHOLD_MS = 300;
    public static final BigDecimal STIP_SINGLE_TX_CAP = BigDecimal.valueOf(5000.00);
    public static final BigDecimal STIP_CUMULATIVE_CAP = BigDecimal.valueOf(100000.00);

    private final AtomicBoolean simulatedBankOutage = new AtomicBoolean(false);
    private final List<StipBufferedItem> stipBuffer = new CopyOnWriteArrayList<>();
    private final List<StipBufferedItem> historicalReconciled = new CopyOnWriteArrayList<>();

    public InstantRailService() {
        // Seed initial historical buffer item for realistic UI inspection
        seedInitialStipRecords();
    }

    private void seedInitialStipRecords() {
        Instant past = Instant.now().minusSeconds(120);
        String e2eId = "FEDNOW-" + UUID.randomUUID().toString();
        String proof = computeHash(e2eId + "1250.00" + past);
        stipBuffer.add(new StipBufferedItem(
            "STIP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            e2eId,
            InstantRailType.FEDNOW_US,
            new BigDecimal("1250.00"),
            "charlie.fin@jpmorgan.com",
            "treasury.pool@citadel.com",
            past,
            "QUEUED_FOR_RECONCILIATION",
            proof
        ));
    }

    /**
     * Dispatches an instant payment across the designated instant clearing rail.
     * Evaluates bank latency and automatically initiates STIP stand-in if bank latency > 300ms.
     */
    public InstantPaymentResponse dispatchPayment(InstantPaymentRequest request) {
        long startTime = System.currentTimeMillis();
        Instant settlementTime = Instant.now();
        String e2eId = request.railType().getRailCode() + "-E2E-" + UUID.randomUUID().toString();
        String msgId = "MSG-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);

        boolean isTimeout = simulatedBankOutage.get() || request.simulatedBankLatencyMs() > BANK_TIMEOUT_THRESHOLD_MS;

        // If core banking latency is degraded or under outage, engage STIP
        if (isTimeout) {
            log.warn("Instant Rail SLA Breached! Core Bank Latency: {}ms > {}ms threshold. Evaluating STIP Stand-In.",
                request.simulatedBankLatencyMs(), BANK_TIMEOUT_THRESHOLD_MS);

            // STIP Rule: Risk cap check
            if (request.amountUsd().compareTo(STIP_SINGLE_TX_CAP) > 0) {
                long duration = Math.min(request.simulatedBankLatencyMs(), 45L);
                String rejectRef = "REJ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                String pacs002 = generatePacs002Xml(msgId, settlementTime, e2eId, PaymentStatusCode.RJCT,
                    StipMode.STIP_STAND_IN_ACTIVE, rejectRef, request.railType(), request.amountUsd());

                return new InstantPaymentResponse(
                    msgId,
                    e2eId,
                    request.railType(),
                    PaymentStatusCode.RJCT,
                    StipMode.STIP_STAND_IN_ACTIVE,
                    duration,
                    request.amountUsd(),
                    request.payerVpa(),
                    request.payeeVpa(),
                    rejectRef,
                    settlementTime,
                    pacs002,
                    "Payment rejected: Amount $" + request.amountUsd() + " exceeds STIP single transaction ceiling of $" + STIP_SINGLE_TX_CAP
                );
            }

            // STIP Authorized: Buffer item for deferred reconciliation
            String stipItemId = "STIP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            String proof = computeHash(e2eId + request.amountUsd().toPlainString() + settlementTime);
            StipBufferedItem bufferedItem = new StipBufferedItem(
                stipItemId,
                e2eId,
                request.railType(),
                request.amountUsd(),
                request.payerVpa(),
                request.payeeVpa(),
                settlementTime,
                "QUEUED_FOR_RECONCILIATION",
                proof
            );
            stipBuffer.add(bufferedItem);

            String clrRef = request.railType().getRailCode() + "-STIP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            long executionMs = 28L + (long)(Math.random() * 22.0); // Switch executes fast stand-in in sub-50ms

            String pacs002 = generatePacs002Xml(msgId, settlementTime, e2eId, PaymentStatusCode.PDNG_STIP,
                StipMode.STIP_STAND_IN_ACTIVE, clrRef, request.railType(), request.amountUsd());

            return new InstantPaymentResponse(
                msgId,
                e2eId,
                request.railType(),
                PaymentStatusCode.PDNG_STIP,
                StipMode.STIP_STAND_IN_ACTIVE,
                executionMs,
                request.amountUsd(),
                request.payerVpa(),
                request.payeeVpa(),
                clrRef,
                settlementTime,
                pacs002,
                "Bank latency exceeded 300ms SLA (" + request.simulatedBankLatencyMs() + "ms). Central switch STIP stand-in authorized against liquidity reserve. Queued in buffer " + stipItemId
            );
        }

        // Direct Core Banking Authorization (Normal path, sub-300ms)
        long duration = Math.max(12L, request.simulatedBankLatencyMs());
        String clrRef = request.railType().getRailCode() + "-CLR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String pacs002 = generatePacs002Xml(msgId, settlementTime, e2eId, PaymentStatusCode.ACSC,
            StipMode.DIRECT_BANK_AUTHORIZATION, clrRef, request.railType(), request.amountUsd());

        return new InstantPaymentResponse(
            msgId,
            e2eId,
            request.railType(),
            PaymentStatusCode.ACSC,
            StipMode.DIRECT_BANK_AUTHORIZATION,
            duration,
            request.amountUsd(),
            request.payerVpa(),
            request.payeeVpa(),
            clrRef,
            settlementTime,
            pacs002,
            "Direct participant bank authorized and settled across " + request.railType().getDescription() + " in " + duration + "ms."
        );
    }

    /**
     * Flushes the deferred STIP reconciliation queue and posts camt.054 settlement entries.
     */
    public Map<String, Object> flushStipBuffer() {
        int count = stipBuffer.size();
        BigDecimal totalVolume = BigDecimal.ZERO;
        List<StipBufferedItem> flushed = new ArrayList<>();

        for (StipBufferedItem item : stipBuffer) {
            totalVolume = totalVolume.add(item.amountUsd());
            StipBufferedItem reconciled = new StipBufferedItem(
                item.stipItemId(),
                item.e2eId(),
                item.railType(),
                item.amountUsd(),
                item.payerVpa(),
                item.payeeVpa(),
                item.queuedTimestamp(),
                "RECONCILED_CAMT054",
                item.reconciliationProofHash()
            );
            flushed.add(reconciled);
            historicalReconciled.add(reconciled);
        }
        stipBuffer.clear();

        log.info("STIP Reconciliation Flush completed. Reconciled {} payments, Total Volume: ${}", count, totalVolume);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("status", "SUCCESS");
        summary.put("reconciledCount", count);
        summary.put("totalVolumeUsd", totalVolume);
        summary.put("reconciliationBatchId", "REC-CAMT054-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        summary.put("timestamp", Instant.now().toString());
        summary.put("flushedItems", flushed);
        return summary;
    }

    public void clearAllBuffers() {
        stipBuffer.clear();
        historicalReconciled.clear();
    }

    public List<StipBufferedItem> getStipBuffer() {
        return Collections.unmodifiableList(stipBuffer);
    }

    public List<StipBufferedItem> getHistoricalReconciled() {
        return Collections.unmodifiableList(historicalReconciled);
    }

    public boolean isSimulatedBankOutage() {
        return simulatedBankOutage.get();
    }

    public void setSimulatedBankOutage(boolean active) {
        simulatedBankOutage.set(active);
        log.info("Participant Bank CBS Outage state toggled to: {}", active);
    }

    /**
     * Generates canonical ISO 20022 pacs.002.001.10 XML Payment Status Report.
     */
    public String generatePacs002Xml(
        String msgId,
        Instant creDtTm,
        String orgnlEndToEndId,
        PaymentStatusCode status,
        StipMode stipMode,
        String clrSysRef,
        InstantRailType railType,
        BigDecimal amount
    ) {
        String formattedTime = DateTimeFormatter.ISO_INSTANT.format(creDtTm);
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.002.001.10">
              <FIToFIPmtStsRpt>
                <GrpHdr>
                  <MsgId>%s</MsgId>
                  <CreDtTm>%s</CreDtTm>
                </GrpHdr>
                <TxInfAndSts>
                  <OrgnlEndToEndId>%s</OrgnlEndToEndId>
                  <TxSts>%s</TxSts>
                  <ClrSysRef>%s</ClrSysRef>
                  <StipMode>%s</StipMode>
                  <InstdAmt Ccy="%s">%s</InstdAmt>
                  <DbtrAgt>
                    <FinInstnId><BICFI>%s-CORE-01</BICFI></FinInstnId>
                  </DbtrAgt>
                  <CdtrAgt>
                    <FinInstnId><BICFI>%s-SETTLE-99</BICFI></FinInstnId>
                  </CdtrAgt>
                </TxInfAndSts>
              </FIToFIPmtStsRpt>
            </Document>
            """.formatted(
                msgId,
                formattedTime,
                orgnlEndToEndId,
                status.name(),
                clrSysRef,
                stipMode.name(),
                railType.getDefaultCurrency(),
                amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(),
                railType.getRailCode(),
                railType.getRailCode()
            ).trim();
    }

    private String computeHash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : encoded) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "HASH-ERR-" + UUID.randomUUID();
        }
    }
}

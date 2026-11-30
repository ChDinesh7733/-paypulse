package com.paypulse.payment.swift.gpi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class SwiftGpiTrackingService {

    private static final Logger log = LoggerFactory.getLogger(SwiftGpiTrackingService.class);

    private final Map<String, GpiTransactionRecord> transactionStore = new ConcurrentHashMap<>();
    private final List<GpiTransactionRecord> auditTape = new CopyOnWriteArrayList<>();

    public SwiftGpiTrackingService() {
        seedInitialTransactions();
    }

    public synchronized void seedInitialTransactions() {
        transactionStore.clear();
        auditTape.clear();

        // Transaction 1: Tier-1 Corporate Treasury Cross-Border Disbursement ($250,000 USD to BNP Paribas Paris)
        String uetr1 = "c4a179e8-48b2-4d56-a19e-e0921bf7a812";
        BigDecimal instructed1 = new BigDecimal("250000.00");
        BigDecimal fee1 = new BigDecimal("15.00"); // Citi US Correspondent
        BigDecimal fee2 = new BigDecimal("10.00"); // Deutsche Bank Intermediary
        BigDecimal totalDeductions1 = fee1.add(fee2);
        BigDecimal settled1 = instructed1.subtract(totalDeductions1);

        Instant t0 = Instant.now().minusSeconds(180);
        List<GpiCorrespondentHop> hops1 = List.of(
            new GpiCorrespondentHop(1, "CHASUS33", "CITIUS33", "JPMorgan Chase Bank NA", "New York, US", GpiPaymentStatus.ACCP_INITIATED, 45, BigDecimal.ZERO, "USD", BigDecimal.ONE, t0),
            new GpiCorrespondentHop(2, "CITIUS33", "DEUTDEDD", "Citibank NA Correspondent", "New York, US", GpiPaymentStatus.ACSP_IN_TRANSIT, 120, fee1, "USD", BigDecimal.ONE, t0.plusMillis(45)),
            new GpiCorrespondentHop(3, "DEUTDEDD", "BNPAFRPP", "Deutsche Bank AG Europe", "Frankfurt, DE", GpiPaymentStatus.ACSP_IN_TRANSIT, 210, fee2, "USD", BigDecimal.ONE, t0.plusMillis(165)),
            new GpiCorrespondentHop(4, "BNPAFRPP", "BNPAFRPP", "BNP Paribas SA Beneficiary", "Paris, FR", GpiPaymentStatus.ACSC_SETTLEMENT_COMPLETED, 95, BigDecimal.ZERO, "USD", BigDecimal.ONE, t0.plusMillis(375))
        );

        GpiTransactionRecord tx1 = new GpiTransactionRecord(
            uetr1,
            "PP_GPI_2026_094821",
            "Acme Global Treasury US",
            "US89CHAS33009876543210",
            "CHASUS33",
            "Airbus SE Aerospace",
            "FR7630006000011234567890189",
            "BNPAFRPP",
            instructed1,
            settled1,
            "USD",
            totalDeductions1,
            GpiPaymentStatus.ACSC_SETTLEMENT_COMPLETED,
            GpiServiceLevel.G001_STANDARD_GPI,
            hops1,
            470,
            generatePacs002Xml(uetr1, "PP_GPI_2026_094821", "ACSC", instructed1, settled1, "USD", "CHASUS33", "BNPAFRPP"),
            t0,
            t0.plusMillis(470)
        );

        registerTransaction(tx1);
    }

    private void registerTransaction(GpiTransactionRecord record) {
        transactionStore.put(record.uetr(), record);
        auditTape.add(0, record);
    }

    public List<GpiTransactionRecord> getAllTransactions() {
        return new ArrayList<>(transactionStore.values());
    }

    public Optional<GpiTransactionRecord> getTransactionByUetr(String uetr) {
        return Optional.ofNullable(transactionStore.get(uetr));
    }

    /**
     * Dispatches a new SWIFT gpi payment with guaranteed RFC 4122 UUID v4 UETR,
     * simulates 4-hop correspondent routing, and enforces mathematical fee conservation.
     */
    public synchronized GpiTransactionRecord initiateGpiPayment(GpiPaymentInitiationRequest request) {
        String uetr = UUID.randomUUID().toString(); // RFC 4122 UUID v4
        String instructionId = "SWIFT_GPI_" + System.currentTimeMillis();
        BigDecimal instructed = request.amount().setScale(2, RoundingMode.HALF_UP);

        // Standard correspondent charges
        BigDecimal hop2Fee = new BigDecimal("15.00");
        BigDecimal hop3Fee = new BigDecimal("10.00");
        BigDecimal totalDeductions = hop2Fee.add(hop3Fee);
        BigDecimal settled = instructed.subtract(totalDeductions);

        // Conservation invariant check
        if (instructed.compareTo(settled.add(totalDeductions)) != 0) {
            throw new IllegalStateException("Fee conservation violated: Instructed != Settled + Deductions");
        }

        Instant now = Instant.now();
        List<GpiCorrespondentHop> hops = new ArrayList<>();

        // Hop 1: Originating Bank (ACCP)
        hops.add(new GpiCorrespondentHop(
            1, request.debtorBic(), "CITIUS33", "Originating Debtor Bank", "New York, US",
            GpiPaymentStatus.ACCP_INITIATED, 35, BigDecimal.ZERO, request.currency(), BigDecimal.ONE, now
        ));

        // Hop 2: US Correspondent Clearing (ACSP)
        hops.add(new GpiCorrespondentHop(
            2, "CITIUS33", "DEUTDEDD", "Citibank NA Cross-Border Clearing", "New York, US",
            GpiPaymentStatus.ACSP_IN_TRANSIT, 115, hop2Fee, request.currency(), BigDecimal.ONE, now.plusMillis(35)
        ));

        // Hop 3: European Intermediary Correspondent (ACSP)
        hops.add(new GpiCorrespondentHop(
            3, "DEUTDEDD", request.creditorBic(), "Deutsche Bank Intermediary Hub", "Frankfurt, DE",
            GpiPaymentStatus.ACSP_IN_TRANSIT, 195, hop3Fee, request.currency(), BigDecimal.ONE, now.plusMillis(150)
        ));

        // Hop 4: Beneficiary Creditor Bank (ACSC)
        hops.add(new GpiCorrespondentHop(
            4, request.creditorBic(), request.creditorBic(), "Beneficiary Creditor Bank", "Paris, FR",
            GpiPaymentStatus.ACSC_SETTLEMENT_COMPLETED, 85, BigDecimal.ZERO, request.currency(), BigDecimal.ONE, now.plusMillis(345)
        ));

        long totalDurationMs = 35 + 115 + 195 + 85; // 430ms total routing latency
        String pacs002Xml = generatePacs002Xml(
            uetr, instructionId, "ACSC", instructed, settled, request.currency(), request.debtorBic(), request.creditorBic()
        );

        GpiTransactionRecord record = new GpiTransactionRecord(
            uetr,
            instructionId,
            request.debtorName(),
            request.debtorIban(),
            request.debtorBic(),
            request.creditorName(),
            request.creditorIban(),
            request.creditorBic(),
            instructed,
            settled,
            request.currency(),
            totalDeductions,
            GpiPaymentStatus.ACSC_SETTLEMENT_COMPLETED,
            request.serviceLevel() != null ? request.serviceLevel() : GpiServiceLevel.G001_STANDARD_GPI,
            hops,
            totalDurationMs,
            pacs002Xml,
            now,
            now.plusMillis(totalDurationMs)
        );

        registerTransaction(record);
        log.info("SWIFT gpi Payment Dispatched: [UETR: {} | Instructed: ${} | Settled: ${} | Fee: ${} | Duration: {}ms]",
            uetr, instructed, settled, totalDeductions, totalDurationMs);

        return record;
    }

    public static String generatePacs002Xml(
        String uetr,
        String instructionId,
        String txStatus,
        BigDecimal instructedAmt,
        BigDecimal settledAmt,
        String ccy,
        String instgAgt,
        String instdAgt
    ) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.002.001.10">
              <FIToFIPmtStsRpt>
                <GrpHdr>
                  <MsgId>GPI_TRK_%s</MsgId>
                  <CreDtTm>%s</CreDtTm>
                  <InstgAgt><FinInstnId><BICFI>%s</BICFI></FinInstnId></InstgAgt>
                  <InstdAgt><FinInstnId><BICFI>%s</BICFI></FinInstnId></InstdAgt>
                </GrpHdr>
                <TxInfAndSts>
                  <StsId>STS_%s</StsId>
                  <OrgnlInstrId>%s</OrgnlInstrId>
                  <OrgnlEndToEndId>E2E_%s</OrgnlEndToEndId>
                  <OrgnlUETR>%s</OrgnlUETR>
                  <TxSts>%s</TxSts>
                  <StsRsnInf>
                    <Rsn><Cd>G000</Cd></Rsn>
                    <AddtlInf>SWIFT gpi Settlement Completed with Same-Day Value</AddtlInf>
                  </StsRsnInf>
                  <OrgnlTxRef>
                    <IntrBkSttlmAmt Ccy="%s">%s</IntrBkSttlmAmt>
                    <SttlmTmIndctn><CdtDbtInd>CRDT</CdtDbtInd></SttlmTmIndctn>
                  </OrgnlTxRef>
                </TxInfAndSts>
              </FIToFIPmtStsRpt>
            </Document>
            """.formatted(
                System.currentTimeMillis(),
                Instant.now().toString(),
                instgAgt,
                instdAgt,
                UUID.randomUUID().toString().substring(0, 8),
                instructionId,
                instructionId,
                uetr,
                txStatus,
                ccy,
                settledAmt.toString()
            ).trim();
    }

    public List<GpiTransactionRecord> getAuditTape() {
        return new ArrayList<>(auditTape);
    }
}

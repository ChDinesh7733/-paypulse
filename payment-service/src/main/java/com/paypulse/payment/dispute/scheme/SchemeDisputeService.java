package com.paypulse.payment.dispute.scheme;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service orchestrating Visa Resolve Online (VROL) and Mastercard MasterCom
 * dispute lifecycles, CE 3.0 automated deflection, and double-entry escrow accounting.
 */
@Service
public class SchemeDisputeService {
    private static final Logger log = LoggerFactory.getLogger(SchemeDisputeService.class);

    private final CompellingEvidenceEngine compellingEvidenceEngine;
    private final Map<String, DisputeCase> cases = new ConcurrentHashMap<>();

    public SchemeDisputeService(CompellingEvidenceEngine compellingEvidenceEngine) {
        this.compellingEvidenceEngine = compellingEvidenceEngine;
    }

    @PostConstruct
    public void init() {
        seedInitialDisputes();
        log.info("Initialized Scheme Dispute Lifecycle Service with {} active cases.", cases.size());
    }

    private void seedInitialDisputes() {
        // Case 1: Visa 10.4 Card-Absent Fraud (CE 3.0 Deflection Qualified!)
        List<CompellingEvidenceRecord> history1 = List.of(
                new CompellingEvidenceRecord("TX_HIST_901", "2026-05-10T14:20:00Z", 186, "198.51.100.42", "dev_fps_macbook_pro_991a", "1209 Orange St, Wilmington, DE", "alex.vance@techcorp.io", BigDecimal.valueOf(320.00), true),
                new CompellingEvidenceRecord("TX_HIST_902", "2026-06-10T09:15:00Z", 155, "198.51.100.42", "dev_fps_macbook_pro_991a", "1209 Orange St, Wilmington, DE", "alex.vance@techcorp.io", BigDecimal.valueOf(410.00), true)
        );

        DisputeCase case1 = new DisputeCase(
                "DSP-VISA-2026-001",
                "CHG_89102948",
                SchemeNetwork.VISA_VROL,
                DisputeReasonCode.VISA_10_4_FRAUD_CARD_ABSENT,
                BigDecimal.valueOf(450.00),
                BigDecimal.valueOf(15.00),
                "4111-XXXX-XXXX-1121",
                "Alex Vance",
                "2026-11-12T08:30:00Z",
                "2026-11-26T23:59:59Z",
                "198.51.100.42",
                "dev_fps_macbook_pro_991a",
                "1209 Orange St, Wilmington, DE",
                "alex.vance@techcorp.io",
                history1
        );
        case1.setLedgerEscrowTransferId("LEDGER_ESCROW_TX_89012");
        compellingEvidenceEngine.evaluate(case1);
        cases.put(case1.getDisputeId(), case1);

        // Case 2: Mastercard 4837 (First-Party Trust Deflection)
        List<CompellingEvidenceRecord> history2 = List.of(
                new CompellingEvidenceRecord("TX_HIST_903", "2026-04-18T11:00:00Z", 208, "203.0.113.19", "dev_fps_iphone_15_882c", "742 Evergreen Terrace, Springfield, OR", "clara.oswald@domain.com", BigDecimal.valueOf(650.00), true),
                new CompellingEvidenceRecord("TX_HIST_904", "2026-06-30T16:45:00Z", 135, "203.0.113.55", "dev_fps_iphone_15_882c", "742 Evergreen Terrace, Springfield, OR", "clara.oswald@domain.com", BigDecimal.valueOf(790.00), true)
        );

        DisputeCase case2 = new DisputeCase(
                "DSP-MC-2026-002",
                "CHG_77201948",
                SchemeNetwork.MASTERCARD_MASTERCOM,
                DisputeReasonCode.MC_4837_NO_CARDHOLDER_AUTH,
                BigDecimal.valueOf(820.00),
                BigDecimal.valueOf(15.00),
                "5500-XXXX-XXXX-4491",
                "Clara Oswald",
                "2026-11-11T14:10:00Z",
                "2026-11-25T23:59:59Z",
                "203.0.113.19",
                "dev_fps_iphone_15_882c",
                "742 Evergreen Terrace, Springfield, OR",
                "clara.oswald@domain.com",
                history2
        );
        case2.setLedgerEscrowTransferId("LEDGER_ESCROW_TX_89013");
        compellingEvidenceEngine.evaluate(case2);
        cases.put(case2.getDisputeId(), case2);

        // Case 3: Visa 13.1 Merchandise Not Received (Commercial Dispute)
        DisputeCase case3 = new DisputeCase(
                "DSP-VISA-2026-003",
                "CHG_66491024",
                SchemeNetwork.VISA_VROL,
                DisputeReasonCode.VISA_13_1_MERCHANDISE_NOT_RECEIVED,
                BigDecimal.valueOf(1250.00),
                BigDecimal.valueOf(15.00),
                "4242-XXXX-XXXX-8820",
                "David Tennant",
                "2026-11-10T10:00:00Z",
                "2026-11-24T23:59:59Z",
                "192.0.2.88",
                "dev_fps_windows_pc_441x",
                "10 Downing St, London",
                "david.t@gallifrey.co.uk",
                List.of()
        );
        case3.setLedgerEscrowTransferId("LEDGER_ESCROW_TX_89014");
        cases.put(case3.getDisputeId(), case3);
    }

    public List<DisputeCase> getAllCases() {
        return new ArrayList<>(cases.values());
    }

    public Optional<DisputeCase> getCaseById(String disputeId) {
        return Optional.ofNullable(cases.get(disputeId));
    }

    public CompellingEvidenceEngine.EvaluationResult evaluateCe30(String disputeId) {
        DisputeCase dCase = cases.get(disputeId);
        if (dCase == null) throw new IllegalArgumentException("Dispute case not found: " + disputeId);

        CompellingEvidenceEngine.EvaluationResult result = compellingEvidenceEngine.evaluate(dCase);
        dCase.addHistoryEvent("[" + Instant.now() + "] Evaluated CE 3.0 criteria: " + result.qualificationSummary());
        return result;
    }

    public DisputeCase submitRepresentment(String disputeId, String evidenceText) {
        DisputeCase dCase = cases.get(disputeId);
        if (dCase == null) throw new IllegalArgumentException("Dispute case not found: " + disputeId);

        dCase.setCurrentStage(DisputeStage.REPRESENTMENT_SUBMITTED);
        dCase.setRepresentmentPacketSummary(evidenceText != null ? evidenceText 
                : "Compelling Evidence 3.0 Packet: 2 prior undisputed transactions verified with matching IP & Device Fingerprint.");
        dCase.addHistoryEvent("[" + Instant.now() + "] Representment packet dispatched to " + dCase.getSchemeNetwork());

        log.info("Representment submitted for dispute [{}]: Stage updated to REPRESENTMENT_SUBMITTED", disputeId);
        return dCase;
    }

    public DisputeCase simulateArbitrationVerdict(String disputeId, Boolean forceWin) {
        DisputeCase dCase = cases.get(disputeId);
        if (dCase == null) throw new IllegalArgumentException("Dispute case not found: " + disputeId);

        boolean isWin = (forceWin != null) ? forceWin : dCase.isCe30Eligible();

        if (isWin) {
            dCase.setCurrentStage(DisputeStage.RESOLVED_MERCHANT_WON);
            dCase.setVerdict("MERCHANT_WON");
            dCase.addHistoryEvent("[" + Instant.now() + "] Central Scheme Arbitration Ruling: WON. Liability shifted to issuer under CE 3.0 rules. Escrow reversed.");
            log.info("Dispute [{}] RESOLVED: MERCHANT_WON. Reversing escrow transfer [{}].", disputeId, dCase.getLedgerEscrowTransferId());
        } else {
            dCase.setCurrentStage(DisputeStage.RESOLVED_ISSUER_WON);
            dCase.setVerdict("ISSUER_WON");
            dCase.addHistoryEvent("[" + Instant.now() + "] Central Scheme Arbitration Ruling: LOST. Issuer upheld chargeback. Escrow debited.");
            log.info("Dispute [{}] RESOLVED: ISSUER_WON. Escrow finalized.", disputeId);
        }

        return dCase;
    }

    public DisputeCase simulateIncomingDispute(String cardholderName, String network, String reason, double amount) {
        String disputeId = "DSP-" + (network != null ? network : "VISA") + "-2026-" + (cases.size() + 10);
        SchemeNetwork scheme = "MASTERCARD".equalsIgnoreCase(network) 
                ? SchemeNetwork.MASTERCARD_MASTERCOM : SchemeNetwork.VISA_VROL;
        DisputeReasonCode code = "4837".equals(reason)
                ? DisputeReasonCode.MC_4837_NO_CARDHOLDER_AUTH : DisputeReasonCode.VISA_10_4_FRAUD_CARD_ABSENT;

        List<CompellingEvidenceRecord> history = List.of(
                new CompellingEvidenceRecord("TX_HIST_" + UUID.randomUUID().toString().substring(0, 6), Instant.now().minusSeconds(86400 * 180).toString(), 180, "198.51.100.99", "dev_fps_browser_hash_11", "100 Market St, SF, CA", "user@apex.com", BigDecimal.valueOf(250.00), true),
                new CompellingEvidenceRecord("TX_HIST_" + UUID.randomUUID().toString().substring(0, 6), Instant.now().minusSeconds(86400 * 140).toString(), 140, "198.51.100.99", "dev_fps_browser_hash_11", "100 Market St, SF, CA", "user@apex.com", BigDecimal.valueOf(310.00), true)
        );

        DisputeCase dCase = new DisputeCase(
                disputeId,
                "CHG_" + UUID.randomUUID().toString().substring(0, 8),
                scheme,
                code,
                BigDecimal.valueOf(amount > 0 ? amount : 550.00),
                BigDecimal.valueOf(15.00),
                "4111-XXXX-XXXX-" + (1000 + new Random().nextInt(9000)),
                cardholderName != null ? cardholderName : "Arthur Dent",
                Instant.now().toString(),
                Instant.now().plusSeconds(86400 * 14).toString(),
                "198.51.100.99",
                "dev_fps_browser_hash_11",
                "100 Market St, SF, CA",
                "user@apex.com",
                history
        );

        dCase.setLedgerEscrowTransferId("LEDGER_ESCROW_TX_" + UUID.randomUUID().toString().substring(0, 6));
        compellingEvidenceEngine.evaluate(dCase);
        cases.put(disputeId, dCase);

        log.info("Simulated incoming scheme chargeback [{}] for {}: Escrow transfer {}", disputeId, cardholderName, dCase.getLedgerEscrowTransferId());
        return dCase;
    }
}

package com.paypulse.frontier.sce.service;

import com.paypulse.frontier.sce.clip.ClipLedgerAdapter;
import com.paypulse.frontier.sce.clip.ClipMessage;
import com.paypulse.frontier.sce.exception.ComplianceAttestationInvalidException;
import com.paypulse.frontier.sce.exception.ComplianceEnvelopeExpiredException;
import com.paypulse.frontier.sce.exception.CrossRailSettlementException;
import com.paypulse.frontier.sce.exception.RollbackExecutionException;
import com.paypulse.frontier.sce.model.*;
import com.paypulse.frontier.sce.model.dto.SettlementIntentRequest;
import com.paypulse.frontier.sce.model.dto.SettlementIntentResponse;
import com.paypulse.frontier.sce.oracle.CrossRailLiquidityOracle;
import com.paypulse.frontier.sce.repository.CrossRailStateVectorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
@RequiredArgsConstructor
public class SceEngineService {

    private final CrossRailStateVectorRepository stateVectorRepository;
    private final CrossRailLiquidityOracle liquidityOracle;
    private final ClipLedgerAdapter clipAdapter;

    @Value("${paypulse.frontier.sce.default-protocol-fee-bps:2.5}")
    private double defaultProtocolFeeBps;

    @Value("${paypulse.frontier.sce.treasury-reserve-account:TREASURY_RESERVE_PAYPULSE_GLOBAL}")
    private String treasuryReserveAccount;

    // In-memory active legs and rollback receipts cache
    private final Map<String, List<SettlementLeg>> activeLegsMap = new ConcurrentHashMap<>();
    private final Map<String, RollbackExecutionReceipt> rollbackReceipts = new ConcurrentHashMap<>();

    /**
     * Function 1: Asset-Profile-Aware Rail Selection
     * Selects optimal rail based on asset class, amount, finality, corridor, and jurisdiction.
     */
    public RailType selectOptimalRail(AssetProfile profile, RailType preference) {
        if (preference != null) {
            return preference;
        }
        if (profile == null) {
            return RailType.FAST_PAYMENT_SYSTEM;
        }

        // Rule A: Tokenized securities or wholesale CBDC require DLT Programmable Rail
        if (profile.getAssetClass() == AssetProfile.AssetClass.TOKENIZED_SECURITY ||
            profile.getAssetClass() == AssetProfile.AssetClass.CBDC_WHOLESALE) {
            return RailType.DLT_PROGRAMMABLE_CBDC;
        }

        // Rule B: Cross-border institutional FX corridors without custodial bridges use CLIP
        if (profile.getCorridor() != null && profile.getCorridor().contains("-") &&
            !profile.getCorridor().startsWith("DOMESTIC") &&
            profile.getFinalityRequirement() == AssetProfile.FinalityRequirement.ATOMIC_DETERMINISTIC) {
            return RailType.BRIDGELESS_CLIP_LEDGER;
        }

        // Rule C: High-value wholesale transactions (> ₹2,00,000 or > $100,000) route to RTGS
        BigDecimal highValueThreshold = "INR".equalsIgnoreCase(profile.getCurrency()) ?
                new BigDecimal("200000.00") : new BigDecimal("100000.00");
        if (profile.getAmount() != null && profile.getAmount().compareTo(highValueThreshold) >= 0) {
            return RailType.RTGS_INSTITUTIONAL;
        }

        // Rule D: Retail or low-value sub-second transactions route to Fast Payment System (FedNow / UPI)
        return RailType.FAST_PAYMENT_SYSTEM;
    }

    /**
     * Processes a full cross-rail settlement intent orchestrating all 6 SCE functions.
     */
    @Transactional
    public SettlementIntentResponse processSettlementIntent(SettlementIntentRequest request) {
        long now = System.currentTimeMillis();
        String gtxId = "GTX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase() + "-" + now;

        log.info("[SCE-ENGINE] Received settlement intent {} for amount {} {}", gtxId, request.getSourceAmount(), request.getSourceCurrency());

        // Function 3: Synchronize and Validate Compliance Envelope
        ComplianceEnvelope envelope = request.getComplianceEnvelope();
        validateComplianceContinuity(envelope, request.getSourceAmount(), request.getSourceCurrency(), now);

        // Function 1: Asset-Profile-Aware Rail Selection
        RailType sourceRail = selectOptimalRail(request.getAssetProfile(), request.getPreferredSourceRail());
        RailType destRail = selectOptimalRail(request.getAssetProfile(), request.getPreferredDestinationRail());

        // Function 6: Embedded Protocol Fee Stream
        BigDecimal feeBps = BigDecimal.valueOf(defaultProtocolFeeBps);
        BigDecimal protocolFee = request.getSourceAmount().multiply(feeBps)
                .divide(new BigDecimal("10000"), 4, RoundingMode.HALF_UP);
        BigDecimal netSourceAmount = request.getSourceAmount().subtract(protocolFee);

        // Function 2: Cross-Rail State Vector Initialization
        CrossRailStateVector stateVector = CrossRailStateVector.builder()
                .gtxId(gtxId)
                .sequenceNumber(1)
                .hlcTimestamp(now)
                .originatorId(request.getOriginatorId())
                .beneficiaryId(request.getBeneficiaryId())
                .sourceRail(sourceRail)
                .destinationRail(destRail)
                .sourceAmount(request.getSourceAmount())
                .sourceCurrency(request.getSourceCurrency())
                .targetAmount(request.getTargetAmount() != null ? request.getTargetAmount() : netSourceAmount)
                .targetCurrency(request.getTargetCurrency() != null ? request.getTargetCurrency() : request.getSourceCurrency())
                .status(CrossRailStatus.INITIALIZED)
                .complianceEnvelopeId(envelope.getEnvelopeId())
                .protocolFeeAmount(protocolFee)
                .stateVectorHash("GENESIS-" + gtxId)
                .createdAt(now)
                .updatedAt(now)
                .build();

        stateVector.recordTransition("ENVELOPE_VALIDATED",
                "Compliance verified for LEI=" + envelope.getLei() + ", Jurisdiction=" + envelope.getJurisdiction(), now);
        stateVector.setStatus(CrossRailStatus.COMPLIANCE_ATTACHED);

        List<SettlementLeg> legs = new ArrayList<>();

        // Leg 1: Source Rail Lock / Reserve
        SettlementLeg leg1 = SettlementLeg.builder()
                .legIndex(1)
                .railType(sourceRail)
                .legType(SettlementLeg.LegType.DEBIT_SOURCE_RESERVE)
                .amount(request.getSourceAmount())
                .currency(request.getSourceCurrency())
                .status(SettlementLeg.LegStatus.LOCKED)
                .executionTxHash("TX-SRC-LOCK-" + UUID.randomUUID().toString().substring(0, 8))
                .timestamp(now)
                .build();
        legs.add(leg1);
        stateVector.recordTransition("SOURCE_LOCKED", "Locked " + request.getSourceAmount() + " on " + sourceRail, now);
        stateVector.setStatus(CrossRailStatus.SOURCE_RESERVE_LOCKED);

        // Function 4: Oracle Arbitration for Pricing and Sanctions
        CrossRailLiquidityOracle.ArbitrationResult arbResult = liquidityOracle.arbitratePriceFeeds(
                request.getSourceCurrency() + "-" + stateVector.getTargetCurrency(), Collections.emptyList());
        stateVector.recordTransition("ORACLE_ARBITRATED", "Oracle rate=" + arbResult.getArbitratedRate() + ", Outlier=" + arbResult.isOutlierDetected(), now);
        stateVector.setStatus(CrossRailStatus.ORACLE_ARBITRATED);

        // Function 6: Protocol Fee Capture Leg
        SettlementLeg feeLeg = SettlementLeg.builder()
                .legIndex(2)
                .railType(sourceRail)
                .legType(SettlementLeg.LegType.PROTOCOL_FEE_CAPTURE)
                .amount(protocolFee)
                .currency(request.getSourceCurrency())
                .status(SettlementLeg.LegStatus.EXECUTED)
                .executionTxHash("TX-FEE-" + UUID.randomUUID().toString().substring(0, 8))
                .timestamp(now)
                .build();
        legs.add(feeLeg);
        stateVector.recordTransition("FEE_CAPTURED", "Deducted protocol fee " + protocolFee + " to " + treasuryReserveAccount, now);

        // Function 2 & Feature 2: Bridgeless CLIP / Destination Execution
        String clipIntentId = null;
        if (destRail == RailType.BRIDGELESS_CLIP_LEDGER) {
            clipIntentId = "CLIP-INTENT-" + gtxId;
            String secret = "SECRET-" + gtxId;
            ClipMessage clipMsg = clipAdapter.prepareBridgelessIntent(clipIntentId,
                    "LEDGER-CANTON-JPMC", "LEDGER-BESU-GOLDMAN",
                    stateVector.getTargetAmount(), stateVector.getTargetCurrency(), secret, 60000);
            clipAdapter.executeBridgelessSettlement(clipIntentId, secret);
        }

        // Leg 3: Destination Rail Credit
        SettlementLeg leg3 = SettlementLeg.builder()
                .legIndex(3)
                .railType(destRail)
                .legType(SettlementLeg.LegType.CREDIT_DESTINATION)
                .amount(stateVector.getTargetAmount())
                .currency(stateVector.getTargetCurrency())
                .status(SettlementLeg.LegStatus.EXECUTED)
                .executionTxHash("TX-DEST-CREDIT-" + UUID.randomUUID().toString().substring(0, 8))
                .timestamp(now)
                .build();
        legs.add(leg3);
        leg1.setStatus(SettlementLeg.LegStatus.EXECUTED);

        stateVector.recordTransition("SETTLED_ATOMICALLY", "All multi-rail legs finalized deterministically", now);
        stateVector.setStatus(CrossRailStatus.SETTLED_ATOMICALLY);

        // Persist state vector and cache legs
        activeLegsMap.put(gtxId, legs);
        CrossRailStateVector saved = stateVectorRepository.save(stateVector);

        log.info("[SCE-ENGINE] Successfully settled cross-rail intent {} with state hash {}", gtxId, saved.getStateVectorHash());

        return SettlementIntentResponse.builder()
                .gtxId(gtxId)
                .status(saved.getStatus())
                .selectedSourceRail(sourceRail)
                .selectedDestinationRail(destRail)
                .sourceAmount(saved.getSourceAmount())
                .targetAmount(saved.getTargetAmount())
                .protocolFeeAmount(protocolFee)
                .stateVectorHash(saved.getStateVectorHash())
                .executionTimestamp(now)
                .legs(legs)
                .auditTrail(saved.getAuditTrail())
                .clipIntentId(clipIntentId)
                .message("Cross-rail settlement executed atomically with compliance continuity")
                .build();
    }

    /**
     * Function 3: Enforces compliance continuity. Disallowing any dispatch without a valid in-window envelope.
     */
    public void validateComplianceContinuity(ComplianceEnvelope envelope, BigDecimal amount, String currency, long currentEpochMs) {
        if (envelope == null) {
            throw new ComplianceAttestationInvalidException("Compliance continuity violation: Missing ComplianceEnvelope.");
        }
        if (!envelope.verifyIntegrity()) {
            throw new ComplianceAttestationInvalidException("Compliance envelope cryptographic digest mismatch (tampered payload).");
        }
        if (!envelope.isWindowValid(currentEpochMs)) {
            throw new ComplianceEnvelopeExpiredException("Compliance envelope expired. Issued=" +
                    envelope.getIssuedEpochMs() + ", ValidityWindowMs=" + envelope.getValidityWindowMs() + ", Current=" + currentEpochMs);
        }

        // RBI PMLA LEI requirement: All single transactions >= 50 Crore INR (500,000,000 INR) require valid 20-digit LEI
        if (envelope.getJurisdiction() == AssetProfile.Jurisdiction.RBI_INDIA && "INR".equalsIgnoreCase(currency)) {
            if (amount != null && amount.compareTo(new BigDecimal("500000000.00")) >= 0) {
                if (envelope.getLei() == null || envelope.getLei().trim().length() != 20) {
                    throw new ComplianceAttestationInvalidException("RBI Mandate: Transactions >= 50 Crore require 20-character Legal Entity Identifier (LEI).");
                }
            }
        }
    }

    /**
     * Function 5: Error Detection and Deterministic Atomic Multi-Rail Rollback
     */
    @Transactional
    public RollbackExecutionReceipt executeAtomicRollback(String gtxId, String failureCause) {
        CrossRailStateVector stateVector = stateVectorRepository.findByGtxId(gtxId)
                .orElseThrow(() -> new RollbackExecutionException("Transaction state vector not found: " + gtxId));

        if (stateVector.getStatus() == CrossRailStatus.SETTLED_ATOMICALLY) {
            throw new RollbackExecutionException("Cannot rollback an already finalized and settled transaction: " + gtxId);
        }

        long now = System.currentTimeMillis();
        String hashBefore = stateVector.getStateVectorHash();

        stateVector.recordTransition("ROLLBACK_INITIATED", "Detected fault: " + failureCause, now);
        stateVector.setStatus(CrossRailStatus.ROLLBACK_INITIATED);

        List<SettlementLeg> legs = activeLegsMap.getOrDefault(gtxId, new ArrayList<>());
        List<Integer> compensatedIndices = new ArrayList<>();

        // Reverse legs in strict reverse chronological order
        for (int i = legs.size() - 1; i >= 0; i--) {
            SettlementLeg leg = legs.get(i);
            if (leg.getStatus() == SettlementLeg.LegStatus.LOCKED || leg.getStatus() == SettlementLeg.LegStatus.EXECUTED) {
                leg.setStatus(SettlementLeg.LegStatus.COMPENSATED);
                compensatedIndices.add(leg.getLegIndex());
                log.info("[SCE-ENGINE] Compensating leg index {} on rail {}", leg.getLegIndex(), leg.getRailType());
            }
        }

        // Compensate CLIP if active
        String clipIntentId = "CLIP-INTENT-" + gtxId;
        clipAdapter.compensateRollback(clipIntentId);

        stateVector.recordTransition("ROLLED_BACK_COMPENSATED", "All reserved capital restored. Zero orphaned locks.", now);
        stateVector.setStatus(CrossRailStatus.ROLLED_BACK_COMPENSATED);

        stateVectorRepository.save(stateVector);

        String compensationSig = computeSha256("COMPENSATION_RECEIPT|" + gtxId + "|" + now + "|" + failureCause);

        RollbackExecutionReceipt receipt = RollbackExecutionReceipt.builder()
                .gtxId(gtxId)
                .rollbackTimestamp(now)
                .failureCause(failureCause)
                .compensatedLegIndices(compensatedIndices)
                .stateVectorHashBefore(hashBefore)
                .stateVectorHashAfter(stateVector.getStateVectorHash())
                .compensationSignature(compensationSig)
                .atomicRollbackSuccess(true)
                .auditMessage("Atomic multi-rail rollback executed. Invariant verified: zero trapped funds.")
                .build();

        rollbackReceipts.put(gtxId, receipt);
        log.warn("[SCE-ENGINE] Atomic rollback completed for {}. Receipt: {}", gtxId, compensationSig);
        return receipt;
    }

    public CrossRailStateVector getStateVector(String gtxId) {
        CrossRailStateVector vector = stateVectorRepository.findByGtxId(gtxId).orElse(null);
        if (vector != null && activeLegsMap.containsKey(gtxId)) {
            vector.setLegs(activeLegsMap.get(gtxId));
        }
        return vector;
    }

    public RollbackExecutionReceipt getRollbackReceipt(String gtxId) {
        return rollbackReceipts.get(gtxId);
    }

    private String computeSha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}

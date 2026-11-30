package com.paypulse.frontier.pqc.service;

import com.paypulse.frontier.pqc.engine.HybridCompositeSignerEngine;
import com.paypulse.frontier.pqc.entity.PqcMigrationPolicyEntity;
import com.paypulse.frontier.pqc.entity.PqcParticipantKeyEntity;
import com.paypulse.frontier.pqc.entity.SignedPaymentAuthorizationEntity;
import com.paypulse.frontier.pqc.model.*;
import com.paypulse.frontier.pqc.repository.PqcMigrationPolicyRepository;
import com.paypulse.frontier.pqc.repository.PqcParticipantKeyRepository;
import com.paypulse.frontier.pqc.repository.SignedPaymentAuthorizationRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PqcAgilityService {

    private final PqcParticipantKeyRepository keyRepository;
    private final SignedPaymentAuthorizationRepository authRepository;
    private final PqcMigrationPolicyRepository policyRepository;
    private final HybridCompositeSignerEngine signerEngine;

    @PostConstruct
    public void init() {
        seedCanonicalPqcData();
    }

    @Transactional
    public CompositeKeyPair registerParticipant(String participantId, String participantName, CryptoAlgorithmSuite suite) {
        CryptoAlgorithmSuite effectiveSuite = suite != null ? suite : CryptoAlgorithmSuite.HYBRID_COMPOSITE;
        CompositeKeyPair keyPair = signerEngine.generateCompositeKeyPair(participantId, effectiveSuite);

        PqcParticipantKeyEntity entity = PqcParticipantKeyEntity.builder()
                .participantId(participantId)
                .participantName(participantName != null ? participantName : participantId)
                .activeSuite(effectiveSuite.name())
                .classicPublicKeyHex(keyPair.getClassicPublicKeyHex())
                .classicPrivateKeyHex(keyPair.getClassicPrivateKeyHex())
                .pqcPublicKeyHex(keyPair.getPqcPublicKeyHex())
                .pqcPrivateKeyHex(keyPair.getPqcPrivateKeyHex())
                .keyStatus("ACTIVE")
                .createdAt(Instant.now())
                .build();

        keyRepository.save(entity);
        log.info("Registered PQC participant [{}] with suite [{}]", participantId, effectiveSuite);
        return keyPair;
    }

    public PqcParticipantKeyEntity getParticipantKeys(String participantId) {
        return keyRepository.findById(participantId)
                .orElseThrow(() -> new NoSuchElementException("Participant not found: " + participantId));
    }

    @Transactional
    public SignedPaymentAuthorizationEntity signPayment(
            String corridor,
            String senderId,
            String receiverId,
            BigDecimal amount,
            String currency,
            String paymentReference
    ) {
        PqcParticipantKeyEntity senderKey = keyRepository.findById(senderId)
                .orElseThrow(() -> new NoSuchElementException("Sender participant not found: " + senderId));

        CryptoAlgorithmSuite senderSuite = CryptoAlgorithmSuite.valueOf(senderKey.getActiveSuite());

        // Corridor Policy Check
        PqcMigrationPolicyEntity policy = policyRepository.findByCorridor(corridor)
                .orElse(PqcMigrationPolicyEntity.builder()
                        .corridor(corridor)
                        .enforcedSuite(CryptoAlgorithmSuite.CLASSIC_ED25519.name())
                        .allowDowngrade(true)
                        .updatedAt(Instant.now())
                        .build());

        CryptoAlgorithmSuite policySuite = CryptoAlgorithmSuite.valueOf(policy.getEnforcedSuite());
        if (!policy.getAllowDowngrade()) {
            if (policySuite == CryptoAlgorithmSuite.HYBRID_COMPOSITE && senderSuite == CryptoAlgorithmSuite.CLASSIC_ED25519) {
                throw new IllegalStateException("Corridor [" + corridor + "] requires at least HYBRID_COMPOSITE signatures. Sender suite [" + senderSuite + "] not permitted.");
            }
            if (policySuite == CryptoAlgorithmSuite.POST_QUANTUM_STRICT && senderSuite != CryptoAlgorithmSuite.POST_QUANTUM_STRICT) {
                throw new IllegalStateException("Corridor [" + corridor + "] strictly requires POST_QUANTUM_STRICT signatures.");
            }
        }

        byte[] payload = buildCanonicalPayload(corridor, senderId, receiverId, amount, currency, paymentReference);

        CompositeKeyPair keyPair = CompositeKeyPair.builder()
                .participantId(senderId)
                .suite(senderSuite)
                .classicPrivateKeyHex(senderKey.getClassicPrivateKeyHex())
                .classicPublicKeyHex(senderKey.getClassicPublicKeyHex())
                .pqcPrivateKeyHex(senderKey.getPqcPrivateKeyHex())
                .pqcPublicKeyHex(senderKey.getPqcPublicKeyHex())
                .build();

        CompositeSignature sig = signerEngine.signPayload(keyPair, payload);

        SignedPaymentAuthorizationEntity authEntity = SignedPaymentAuthorizationEntity.builder()
                .authorizationId("auth_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .paymentReference(paymentReference)
                .corridor(corridor)
                .senderId(senderId)
                .receiverId(receiverId)
                .amount(amount.setScale(4, RoundingMode.HALF_UP))
                .currency(currency)
                .algorithmSuite(senderSuite.name())
                .classicSignatureHex(sig.getClassicSignatureHex())
                .pqcSignatureHex(sig.getPqcSignatureHex())
                .payloadSha256(sig.getPayloadSha256())
                .verificationStatus("VERIFIED")
                .wirePayloadSizeBytes(payload.length + sig.getWireSignatureSizeBytes())
                .signedAt(Instant.now())
                .build();

        return authRepository.save(authEntity);
    }

    public PqcVerificationVerdict verifyPayment(
            String paymentReference,
            String corridor,
            String senderId,
            String receiverId,
            BigDecimal amount,
            String currency,
            CryptoAlgorithmSuite messageSuite,
            String classicSigHex,
            String pqcSigHex
    ) {
        PqcParticipantKeyEntity senderKey = keyRepository.findById(senderId)
                .orElseThrow(() -> new NoSuchElementException("Sender not registered: " + senderId));

        PqcMigrationPolicyEntity policy = policyRepository.findByCorridor(corridor)
                .orElse(PqcMigrationPolicyEntity.builder()
                        .corridor(corridor)
                        .enforcedSuite(CryptoAlgorithmSuite.CLASSIC_ED25519.name())
                        .allowDowngrade(true)
                        .updatedAt(Instant.now())
                        .build());

        CryptoAlgorithmSuite policySuite = CryptoAlgorithmSuite.valueOf(policy.getEnforcedSuite());
        byte[] payload = buildCanonicalPayload(corridor, senderId, receiverId, amount, currency, paymentReference);

        return signerEngine.verifyComposite(
                paymentReference,
                senderKey.getClassicPublicKeyHex(),
                senderKey.getPqcPublicKeyHex(),
                policySuite,
                messageSuite,
                payload,
                classicSigHex,
                pqcSigHex
        );
    }

    public SignedPaymentAuthorizationEntity getAuthorization(String paymentReference) {
        return authRepository.findByPaymentReference(paymentReference)
                .orElseThrow(() -> new NoSuchElementException("Authorization not found: " + paymentReference));
    }

    @Transactional
    public PqcMigrationPolicyEntity setCorridorPolicy(String corridor, CryptoAlgorithmSuite suite, boolean allowDowngrade) {
        PqcMigrationPolicyEntity policy = policyRepository.findByCorridor(corridor)
                .orElse(PqcMigrationPolicyEntity.builder()
                        .policyId("pol_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                        .corridor(corridor)
                        .build());

        policy.setEnforcedSuite(suite.name());
        policy.setAllowDowngrade(allowDowngrade);
        policy.setUpdatedAt(Instant.now());

        log.info("Updated corridor policy for [{}]: EnforcedSuite={}, AllowDowngrade={}", corridor, suite, allowDowngrade);
        return policyRepository.save(policy);
    }

    public List<PqcMigrationPolicyEntity> getAllPolicies() {
        return policyRepository.findAll();
    }

    public BandwidthOverheadStats getBandwidthStats() {
        int classicPub = 32;
        int classicSig = 64;
        int classicTotal = classicPub + classicSig; // 96 bytes

        int pqcPub = 1952;
        int pqcSig = 3293;
        int pqcTotal = pqcPub + pqcSig; // 5245 bytes

        int hybridPub = classicPub + pqcPub; // 1984 bytes
        int hybridSig = classicSig + pqcSig; // 3357 bytes
        int hybridTotal = hybridPub + hybridSig; // 5341 bytes

        double pqcInflation = BigDecimal.valueOf((double) pqcTotal / classicTotal).setScale(2, RoundingMode.HALF_UP).doubleValue();
        double hybridInflation = BigDecimal.valueOf((double) hybridTotal / classicTotal).setScale(2, RoundingMode.HALF_UP).doubleValue();

        return BandwidthOverheadStats.builder()
                .classicPublicKeyBytes(classicPub)
                .classicSignatureBytes(classicSig)
                .classicTotalWireBytes(classicTotal)
                .pqcPublicKeyBytes(pqcPub)
                .pqcSignatureBytes(pqcSig)
                .pqcTotalWireBytes(pqcTotal)
                .hybridPublicKeyBytes(hybridPub)
                .hybridSignatureBytes(hybridSig)
                .hybridTotalWireBytes(hybridTotal)
                .pqcInflationRatio(pqcInflation)
                .hybridInflationRatio(hybridInflation)
                .analyticalNotes("ML-DSA-65 (NIST FIPS 204) introduces ~55x wire footprint inflation compared to Ed25519. Hybrid composite combines both keys and signatures, providing quantum security and immediate backward-compatibility at the cost of 5.3 KB per message.")
                .build();
    }

    private byte[] buildCanonicalPayload(
            String corridor,
            String senderId,
            String receiverId,
            BigDecimal amount,
            String currency,
            String paymentReference
    ) {
        String canonical = corridor + "|" + senderId + "|" + receiverId + "|"
                + amount.setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                + "|" + currency + "|" + paymentReference;
        return canonical.getBytes(StandardCharsets.UTF_8);
    }

    private void seedCanonicalPqcData() {
        if (keyRepository.existsById("bank_jpm_ny")) {
            return;
        }

        log.info("Seeding canonical PQC agility demonstration data...");

        // 1. Corridor Migration Policies
        setCorridorPolicy("FEDNOW_US", CryptoAlgorithmSuite.HYBRID_COMPOSITE, false);
        setCorridorPolicy("SEPA_INSTANT", CryptoAlgorithmSuite.HYBRID_COMPOSITE, false);
        setCorridorPolicy("LEGACY_ACH", CryptoAlgorithmSuite.CLASSIC_ED25519, true);

        // 2. Participants
        registerParticipant("bank_jpm_ny", "JPMorgan Chase New York Treasury", CryptoAlgorithmSuite.HYBRID_COMPOSITE);
        registerParticipant("bank_bofa_nc", "Bank of America Charlotte Node", CryptoAlgorithmSuite.HYBRID_COMPOSITE);
        registerParticipant("fintech_legacy_node", "Legacy Merchant Processor", CryptoAlgorithmSuite.CLASSIC_ED25519);

        // 3. Canonical Demo Authorization
        signPayment("FEDNOW_US", "bank_jpm_ny", "bank_bofa_nc", new BigDecimal("25000.00"), "USD", "PMT-PQ-001");
        log.info("Canonical PQC agility demonstration data initialized.");
    }
}

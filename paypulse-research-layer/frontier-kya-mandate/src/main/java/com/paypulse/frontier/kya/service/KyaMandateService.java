package com.paypulse.frontier.kya.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.kya.crypto.KyaCryptoSigner;
import com.paypulse.frontier.kya.entity.KyaExecutionAuditEntity;
import com.paypulse.frontier.kya.entity.KyaMandateEntity;
import com.paypulse.frontier.kya.entity.KyaRevocationEntity;
import com.paypulse.frontier.kya.model.*;
import com.paypulse.frontier.kya.registry.MandateRevocationRegistry;
import com.paypulse.frontier.kya.repository.KyaExecutionAuditRepository;
import com.paypulse.frontier.kya.repository.KyaMandateRepository;
import com.paypulse.frontier.kya.repository.KyaRevocationRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class KyaMandateService {

    private final KyaCryptoSigner cryptoSigner;
    private final MandateRevocationRegistry revocationRegistry;
    private final KyaMandateRepository mandateRepository;
    private final KyaRevocationRepository revocationRepository;
    private final KyaExecutionAuditRepository auditRepository;
    private final ObjectMapper objectMapper;

    @Value("${frontier.kya.max-delegation-depth:5}")
    private int maxDelegationDepth;

    @Transactional
    public KyaMandate issueRootMandate(
            String issuerId,
            String subjectAgentId,
            MandateScope scope,
            Instant expiresAt
    ) {
        String mandateId = "mandate_root_" + UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        if (expiresAt == null) {
            expiresAt = now.plus(24, ChronoUnit.HOURS);
        } else {
            expiresAt = expiresAt.truncatedTo(ChronoUnit.MILLIS);
        }

        KyaMandate mandate = KyaMandate.builder()
                .mandateId(mandateId)
                .parentMandateId(null)
                .issuerId(issuerId)
                .subjectAgentId(subjectAgentId)
                .scope(scope)
                .validFrom(now)
                .expiresAt(expiresAt)
                .depth(0)
                .build();

        String payload = mandate.computeCanonicalPayload();
        String digest = cryptoSigner.sha256(payload);
        String signature = cryptoSigner.sign(issuerId, payload);

        mandate.setCanonicalDigest(digest);
        mandate.setIssuerSignature(signature);

        saveEntity(mandate, "ACTIVE");
        log.info("Issued Root KYA Mandate [{}] from {} to {}", mandateId, issuerId, subjectAgentId);
        return mandate;
    }

    @Transactional
    public KyaMandate delegateSubMandate(
            String parentMandateId,
            String delegatingAgentId,
            String subjectAgentId,
            MandateScope childScope,
            Instant expiresAt
    ) {
        KyaMandateEntity parentEntity = mandateRepository.findById(parentMandateId)
                .orElseThrow(() -> new IllegalArgumentException("Parent mandate not found: " + parentMandateId));

        if (revocationRegistry.isRevoked(parentMandateId) || "REVOKED".equals(parentEntity.getStatus())) {
            throw new IllegalStateException("Cannot delegate from revoked parent mandate: " + parentMandateId);
        }

        if (Instant.now().isAfter(parentEntity.getExpiresAt())) {
            throw new IllegalStateException("Parent mandate has expired: " + parentMandateId);
        }

        if (parentEntity.getDepth() >= maxDelegationDepth) {
            throw new IllegalStateException("Maximum delegation depth exceeded: " + parentEntity.getDepth());
        }

        MandateScope parentScope = MandateScope.builder()
                .currency(parentEntity.getCurrency())
                .maxSingleAmount(parentEntity.getMaxSingleAmount())
                .cumulativeCap(parentEntity.getCumulativeCap())
                .allowedMccList(parentEntity.getAllowedMccList() != null ?
                        Arrays.asList(parentEntity.getAllowedMccList().split(",")) : Collections.emptyList())
                .build();

        // Enforce Monotonic Attenuation
        if (!childScope.isAttenuatedFrom(parentScope)) {
            throw new IllegalArgumentException("Privilege escalation rejected: Child scope exceeds parent bounds.");
        }

        String mandateId = "mandate_del_" + (parentEntity.getDepth() + 1) + "_" + UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Instant finalExpiry = (expiresAt != null && expiresAt.isBefore(parentEntity.getExpiresAt()) ?
                expiresAt : parentEntity.getExpiresAt()).truncatedTo(ChronoUnit.MILLIS);

        KyaMandate childMandate = KyaMandate.builder()
                .mandateId(mandateId)
                .parentMandateId(parentMandateId)
                .issuerId(delegatingAgentId)
                .subjectAgentId(subjectAgentId)
                .scope(childScope)
                .validFrom(now)
                .expiresAt(finalExpiry)
                .depth(parentEntity.getDepth() + 1)
                .build();

        String payload = childMandate.computeCanonicalPayload();
        String digest = cryptoSigner.sha256(payload);
        String signature = cryptoSigner.sign(delegatingAgentId, payload);

        childMandate.setCanonicalDigest(digest);
        childMandate.setIssuerSignature(signature);

        saveEntity(childMandate, "ACTIVE");
        log.info("Delegated KYA Mandate [{}] (depth {}) from {} to {}",
                mandateId, childMandate.getDepth(), delegatingAgentId, subjectAgentId);
        return childMandate;
    }

    @Transactional
    public void revokeMandate(String mandateId, String revokedBy, String reason) {
        revocationRegistry.revoke(mandateId);

        mandateRepository.findById(mandateId).ifPresent(entity -> {
            entity.setStatus("REVOKED");
            mandateRepository.save(entity);
        });

        if (!revocationRepository.existsByMandateId(mandateId)) {
            KyaRevocationEntity rev = KyaRevocationEntity.builder()
                    .revocationId(UUID.randomUUID().toString())
                    .mandateId(mandateId)
                    .revokedBy(revokedBy)
                    .reason(reason)
                    .revokedAt(Instant.now())
                    .build();
            revocationRepository.save(rev);
        }
        log.warn("Revoked mandate [{}]. Downstream sub-agents voided.", mandateId);
    }

    @Transactional
    public KyaVerificationVerdict verifyAndAuthorize(ExecutionRequest request) {
        long start = System.nanoTime();
        DelegationChain chain = request.getDelegationChain();

        if (chain == null || chain.getChain().isEmpty()) {
            return buildVerdict(request, VerificationStatus.REJECTED_SIGNATURE_INVALID, false, 0, start,
                    "Delegation chain is empty or null", null, null, null);
        }

        List<KyaMandate> links = chain.getChain();
        KyaMandate root = links.get(0);
        KyaMandate leaf = links.get(links.size() - 1);

        // 1. Root Mandate Check
        if (root.getParentMandateId() != null) {
            return buildVerdict(request, VerificationStatus.REJECTED_SIGNATURE_INVALID, false, 0, start,
                    "Root mandate must not have a parent pointer", root.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
        }

        // 2. Validate Entire Cryptographic Lineage & Monotonic Attenuation
        for (int i = 0; i < links.size(); i++) {
            KyaMandate current = links.get(i);

            // Check Revocation (O(1))
            if (revocationRegistry.isRevoked(current.getMandateId())) {
                return buildVerdict(request, VerificationStatus.REJECTED_REVOKED, false, i + 1, start,
                        "Mandate [" + current.getMandateId() + "] has been explicitly revoked",
                        current.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
            }

            // Check Expiration
            if (Instant.now().isAfter(current.getExpiresAt())) {
                return buildVerdict(request, VerificationStatus.REJECTED_EXPIRED, false, i + 1, start,
                        "Mandate [" + current.getMandateId() + "] has expired",
                        current.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
            }

            // Verify Ed25519 Issuer Signature
            String canonicalPayload = current.computeCanonicalPayload();
            boolean sigOk = cryptoSigner.verify(current.getIssuerId(), canonicalPayload, current.getIssuerSignature());
            if (!sigOk) {
                return buildVerdict(request, VerificationStatus.REJECTED_SIGNATURE_INVALID, false, i + 1, start,
                        "Cryptographic Ed25519 signature invalid on mandate [" + current.getMandateId() + "]",
                        current.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
            }

            // Verify Continuity & Monotonic Attenuation with parent
            if (i > 0) {
                KyaMandate parent = links.get(i - 1);
                if (!current.getParentMandateId().equals(parent.getMandateId())) {
                    return buildVerdict(request, VerificationStatus.REJECTED_SIGNATURE_INVALID, false, i + 1, start,
                            "Broken delegation chain link between " + parent.getMandateId() + " and " + current.getMandateId(),
                            current.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
                }
                if (!current.getIssuerId().equals(parent.getSubjectAgentId())) {
                    return buildVerdict(request, VerificationStatus.REJECTED_SIGNATURE_INVALID, false, i + 1, start,
                            "Issuer of child must match subject of parent (" + current.getIssuerId() + " != " + parent.getSubjectAgentId() + ")",
                            current.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
                }
                if (!current.getScope().isAttenuatedFrom(parent.getScope())) {
                    return buildVerdict(request, VerificationStatus.REJECTED_ATTENUATION_BREACH, false, i + 1, start,
                            "Monotonic attenuation breached at mandate [" + current.getMandateId() + "]: exceeds parent authority",
                            current.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
                }
            }
        }

        // 3. Leaf Mandate Parameter Conformance
        if (leaf.getScope().getMaxSingleAmount() != null && request.getAmount().compareTo(leaf.getScope().getMaxSingleAmount()) > 0) {
            return buildVerdict(request, VerificationStatus.REJECTED_AMOUNT_EXCEEDED, false, links.size(), start,
                    "Requested amount (" + request.getAmount() + ") exceeds leaf mandate limit (" + leaf.getScope().getMaxSingleAmount() + ")",
                    leaf.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
        }

        if (leaf.getScope().getAllowedMccList() != null && !leaf.getScope().getAllowedMccList().isEmpty()) {
            if (request.getMerchantCategoryCode() != null && !leaf.getScope().getAllowedMccList().contains(request.getMerchantCategoryCode())) {
                return buildVerdict(request, VerificationStatus.REJECTED_MCC_DISALLOWED, false, links.size(), start,
                        "MCC [" + request.getMerchantCategoryCode() + "] not permitted by leaf mandate",
                        leaf.getMandateId(), root.getIssuerId(), leaf.getSubjectAgentId());
            }
        }

        // All Checks Passed!
        return buildVerdict(request, VerificationStatus.AUTHORIZED, true, links.size(), start,
                null, null, root.getIssuerId(), leaf.getSubjectAgentId());
    }

    private KyaVerificationVerdict buildVerdict(
            ExecutionRequest request,
            VerificationStatus status,
            boolean authorized,
            int depth,
            long startNano,
            String failureReason,
            String offendingMandateId,
            String rootPrincipalId,
            String leafAgentId
    ) {
        double elapsedMs = (System.nanoTime() - startNano) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        KyaVerificationVerdict verdict = KyaVerificationVerdict.builder()
                .paymentId(request.getPaymentId())
                .status(status)
                .authorizedToExecute(authorized)
                .chainDepthVerified(depth)
                .verificationLatencyMs(elapsedMs)
                .failureReason(failureReason)
                .offendingMandateId(offendingMandateId)
                .rootPrincipalId(rootPrincipalId)
                .leafAgentId(leafAgentId)
                .evaluatedAt(Instant.now())
                .build();

        // Audit Log
        KyaExecutionAuditEntity entity = KyaExecutionAuditEntity.builder()
                .auditId(UUID.randomUUID().toString())
                .paymentId(request.getPaymentId())
                .leafMandateId(offendingMandateId != null ? offendingMandateId : (request.getDelegationChain().getLeaf() != null ? request.getDelegationChain().getLeaf().getMandateId() : "UNKNOWN"))
                .rootPrincipalId(rootPrincipalId != null ? rootPrincipalId : "UNKNOWN")
                .executingAgentId(leafAgentId != null ? leafAgentId : "UNKNOWN")
                .chainDepth(depth)
                .verdict(status.name())
                .authorized(authorized)
                .verificationLatencyMs(elapsedMs)
                .failureReason(failureReason)
                .evaluatedAt(Instant.now())
                .build();
        auditRepository.save(entity);

        return verdict;
    }

    private void saveEntity(KyaMandate mandate, String status) {
        String mccStr = mandate.getScope().getAllowedMccList() != null ?
                String.join(",", mandate.getScope().getAllowedMccList()) : null;

        KyaMandateEntity entity = KyaMandateEntity.builder()
                .mandateId(mandate.getMandateId())
                .parentMandateId(mandate.getParentMandateId())
                .issuerId(mandate.getIssuerId())
                .subjectAgentId(mandate.getSubjectAgentId())
                .currency(mandate.getScope().getCurrency())
                .maxSingleAmount(mandate.getScope().getMaxSingleAmount())
                .cumulativeCap(mandate.getScope().getCumulativeCap())
                .allowedMccList(mccStr)
                .validFrom(mandate.getValidFrom())
                .expiresAt(mandate.getExpiresAt())
                .depth(mandate.getDepth())
                .canonicalDigest(mandate.getCanonicalDigest())
                .issuerSignature(mandate.getIssuerSignature())
                .status(status)
                .createdAt(Instant.now())
                .build();

        mandateRepository.save(entity);
    }

    public List<KyaMandateEntity> getAllMandates() {
        return mandateRepository.findAll();
    }

    public Optional<KyaMandateEntity> getMandate(String mandateId) {
        return mandateRepository.findById(mandateId);
    }

    public List<KyaExecutionAuditEntity> getRecentAudits() {
        return auditRepository.findTop20ByOrderByEvaluatedAtDesc();
    }

    @PostConstruct
    public void seedCanonicalDelegationChain() {
        if (mandateRepository.count() > 0) return;
        log.info("Seeding canonical KYA Delegation Chain (Alice -> Treasury Bot -> Disbursement Bot)...");

        // Step 1: Principal Alice issues Root Mandate to Treasury Bot (₹100,000 max single, ₹500,000 cap)
        MandateScope rootScope = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("100000.00"))
                .cumulativeCap(new BigDecimal("500000.00"))
                .allowedMccList(Arrays.asList("6012", "7372", "4814"))
                .build();
        KyaMandate root = issueRootMandate("principal_alice", "agent_alpha_treasury", rootScope, null);

        // Step 2: Treasury Bot delegates attenuated sub-mandate to Disbursement Bot (₹25,000 max single, ₹100,000 cap)
        MandateScope childScope = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("25000.00"))
                .cumulativeCap(new BigDecimal("100000.00"))
                .allowedMccList(Arrays.asList("7372", "4814"))
                .build();
        delegateSubMandate(root.getMandateId(), "agent_alpha_treasury", "agent_beta_payout", childScope, null);

        log.info("Seeded canonical KYA Root and Delegated Mandates.");
    }
}

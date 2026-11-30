package com.paypulse.frontier.kya;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.frontier.kya.crypto.KyaCryptoSigner;
import com.paypulse.frontier.kya.model.*;
import com.paypulse.frontier.kya.registry.MandateRevocationRegistry;
import com.paypulse.frontier.kya.repository.KyaExecutionAuditRepository;
import com.paypulse.frontier.kya.repository.KyaMandateRepository;
import com.paypulse.frontier.kya.repository.KyaRevocationRepository;
import com.paypulse.frontier.kya.service.KyaMandateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DisplayName("KYA Mandate Provenance & Attenuation Unit Tests")
class KyaDelegationChainTest {

    private KyaMandateService service;
    private KyaCryptoSigner cryptoSigner;
    private MandateRevocationRegistry revocationRegistry;
    private KyaMandateRepository mandateRepository;
    private KyaRevocationRepository revocationRepository;
    private KyaExecutionAuditRepository auditRepository;

    @BeforeEach
    void setUp() {
        cryptoSigner = new KyaCryptoSigner();
        cryptoSigner.initCanonicalActors();
        revocationRegistry = new MandateRevocationRegistry();

        mandateRepository = Mockito.mock(KyaMandateRepository.class);
        revocationRepository = Mockito.mock(KyaRevocationRepository.class);
        auditRepository = Mockito.mock(KyaExecutionAuditRepository.class);

        when(mandateRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(revocationRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(auditRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service = new KyaMandateService(cryptoSigner, revocationRegistry, mandateRepository,
                revocationRepository, auditRepository, new ObjectMapper());
    }

    @Test
    @DisplayName("Should prove monotonic attenuation between parent and child scopes")
    void testMonotonicAttenuation() {
        MandateScope parent = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("50000.00"))
                .cumulativeCap(new BigDecimal("200000.00"))
                .allowedMccList(Arrays.asList("7372", "6012"))
                .build();

        MandateScope validChild = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("20000.00")) // Smaller
                .cumulativeCap(new BigDecimal("100000.00"))  // Smaller
                .allowedMccList(Collections.singletonList("7372")) // Subset
                .build();

        MandateScope escalatingChild = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("60000.00")) // Exceeds parent!
                .cumulativeCap(new BigDecimal("100000.00"))
                .allowedMccList(Collections.singletonList("7372"))
                .build();

        assertTrue(validChild.isAttenuatedFrom(parent), "Valid child should be accepted as attenuated");
        assertFalse(escalatingChild.isAttenuatedFrom(parent), "Escalating child must be rejected");
    }

    @Test
    @DisplayName("Should successfully verify legitimate 2-hop delegation chain")
    void testLegitimateDelegationChainVerification() {
        MandateScope rootScope = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("50000.00"))
                .cumulativeCap(new BigDecimal("200000.00"))
                .allowedMccList(Arrays.asList("7372", "6012"))
                .build();

        KyaMandate root = service.issueRootMandate("principal_alice", "agent_alpha_treasury", rootScope, null);

        MandateScope childScope = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("15000.00"))
                .cumulativeCap(new BigDecimal("50000.00"))
                .allowedMccList(Collections.singletonList("7372"))
                .build();

        KyaMandate child = KyaMandate.builder()
                .mandateId("mandate_child_01")
                .parentMandateId(root.getMandateId())
                .issuerId("agent_alpha_treasury")
                .subjectAgentId("agent_beta_payout")
                .scope(childScope)
                .validFrom(Instant.now())
                .expiresAt(Instant.now().plus(12, ChronoUnit.HOURS))
                .depth(1)
                .build();

        String payload = child.computeCanonicalPayload();
        child.setCanonicalDigest(cryptoSigner.sha256(payload));
        child.setIssuerSignature(cryptoSigner.sign("agent_alpha_treasury", payload));

        DelegationChain chain = DelegationChain.builder()
                .chain(Arrays.asList(root, child))
                .build();

        ExecutionRequest request = ExecutionRequest.builder()
                .paymentId("pay_kya_001")
                .senderAccountId("acc_alice_treasury")
                .receiverAccountId("acc_aws_cloud")
                .currency("INR")
                .amount(new BigDecimal("12000.00"))
                .merchantCategoryCode("7372")
                .delegationChain(chain)
                .build();

        KyaVerificationVerdict verdict = service.verifyAndAuthorize(request);

        assertTrue(verdict.isAuthorizedToExecute());
        assertEquals(VerificationStatus.AUTHORIZED, verdict.getStatus());
        assertEquals(2, verdict.getChainDepthVerified());
    }

    @Test
    @DisplayName("Should reject execution if amount exceeds leaf mandate limit")
    void testAmountExceededRejection() {
        MandateScope rootScope = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("50000.00"))
                .build();
        KyaMandate root = service.issueRootMandate("principal_alice", "agent_alpha_treasury", rootScope, null);

        DelegationChain chain = DelegationChain.builder()
                .chain(Collections.singletonList(root))
                .build();

        ExecutionRequest request = ExecutionRequest.builder()
                .paymentId("pay_kya_amount_breach")
                .senderAccountId("acc_alice")
                .receiverAccountId("acc_bob")
                .currency("INR")
                .amount(new BigDecimal("60000.00")) // Exceeds 50k
                .delegationChain(chain)
                .build();

        KyaVerificationVerdict verdict = service.verifyAndAuthorize(request);

        assertFalse(verdict.isAuthorizedToExecute());
        assertEquals(VerificationStatus.REJECTED_AMOUNT_EXCEEDED, verdict.getStatus());
    }

    @Test
    @DisplayName("Should reject execution when mandate is revoked in CRL")
    void testRevocationRejection() {
        MandateScope rootScope = MandateScope.builder()
                .currency("INR")
                .maxSingleAmount(new BigDecimal("50000.00"))
                .build();
        KyaMandate root = service.issueRootMandate("principal_alice", "agent_alpha_treasury", rootScope, null);

        revocationRegistry.revoke(root.getMandateId());

        DelegationChain chain = DelegationChain.builder()
                .chain(Collections.singletonList(root))
                .build();

        ExecutionRequest request = ExecutionRequest.builder()
                .paymentId("pay_kya_revocation_breach")
                .senderAccountId("acc_alice")
                .receiverAccountId("acc_bob")
                .currency("INR")
                .amount(new BigDecimal("1000.00"))
                .delegationChain(chain)
                .build();

        KyaVerificationVerdict verdict = service.verifyAndAuthorize(request);

        assertFalse(verdict.isAuthorizedToExecute());
        assertEquals(VerificationStatus.REJECTED_REVOKED, verdict.getStatus());
    }
}

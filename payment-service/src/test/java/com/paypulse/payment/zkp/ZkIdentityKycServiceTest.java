package com.paypulse.payment.zkp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 48: W3C DID & Zero-Knowledge Proof (zk-SNARK) Selective Disclosure KYC Engine Tests")
class ZkIdentityKycServiceTest {

    private ZkIdentityKycService zkpService;

    @BeforeEach
    void setUp() {
        zkpService = new ZkIdentityKycService();
    }

    @Test
    @DisplayName("1. Verify seeded institutional credentials, Merkle tree root, and zero PII breach state")
    void testInitialInstitutionalCredentialsAndMerkleRoot() {
        List<ZkVerifiableCredentialRecord> creds = zkpService.getAllCredentials();
        assertFalse(creds.isEmpty(), "Should contain pre-seeded institutional credentials");
        assertTrue(creds.size() >= 7, "Should have seeded at least 7 institutional credentials");

        ZkIdentityStats stats = zkpService.getStats();
        assertEquals(creds.size(), stats.totalCredentialsIssued());
        assertEquals(creds.size(), stats.activeCredentialsCount());
        assertEquals(0, stats.revokedCredentialsCount());
        assertEquals(0, stats.zeroPiiBreachesCount(), "Strictly zero PII breaches must be maintained");
        assertNotNull(stats.activeMerkleRoot());
        assertFalse(stats.activeMerkleRoot().isBlank());
    }

    @Test
    @DisplayName("2. Prover generates zk-SNARK proof and verifier evaluates with strictly zero PII disclosed")
    void testGenerateAndVerifyValidZkProofWithoutPii() {
        String didCitadel = "did:paypulse:inst:citadel-securities";
        String verifierDid = "did:paypulse:clearinghouse:dtcc-global";

        ZkProofRequest proof = zkpService.generateZkProof(
                didCitadel,
                verifierDid,
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                "NET_WORTH_GTE_50M"
        );

        assertNotNull(proof);
        assertNotNull(proof.proofPiA());
        assertNotNull(proof.proofPiB());
        assertNotNull(proof.proofPiC());
        assertEquals(didCitadel, proof.didSubject());

        // Verifier checks proof
        ZkProofVerificationResult result = zkpService.verifyZkProof(proof);

        assertTrue(result.isValid(), "Valid zk-SNARK proof must verify successfully");
        assertEquals(ZkProofVerificationStatus.VERIFIED, result.status());
        assertFalse(result.piiDisclosed(), "PII must NEVER be disclosed in ZKP verification");
        assertEquals("NET_WORTH_GTE_50M", result.verifiedPredicate());
        assertNotNull(result.verificationReceiptHash());
    }

    @Test
    @DisplayName("3. Verify OFAC Sanctions-Free Attestation with zero PII disclosure")
    void testSanctionsFreeZkAttestation() {
        String didJaneStreet = "did:paypulse:investor:jane-street";

        ZkProofRequest proof = zkpService.generateZkProof(
                didJaneStreet,
                "did:paypulse:broker:goldman-prime",
                ZkCredentialType.SANCTIONS_FREE_ATTESTATION,
                "OFAC_UN_EU_PEP_CLEARED_ZERO_MATCHES"
        );

        ZkProofVerificationResult result = zkpService.verifyZkProof(proof);

        assertTrue(result.isValid());
        assertEquals(ZkProofVerificationStatus.VERIFIED, result.status());
        assertFalse(result.piiDisclosed(), "No passport, tax ID, or officer names leaked");
    }

    @Test
    @DisplayName("4. Tampered zk-SNARK proof point (pi_A corrupted) is instantly rejected")
    void testTamperedProofRejection() {
        String didCitadel = "did:paypulse:inst:citadel-securities";

        ZkProofRequest validProof = zkpService.generateZkProof(
                didCitadel,
                "did:paypulse:clearinghouse:dtcc-global",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                "NET_WORTH_GTE_50M"
        );

        // Corrupt pi_A by flipping the last character
        String tamperedPiA = validProof.proofPiA().substring(0, validProof.proofPiA().length() - 1) + "f";
        ZkProofRequest tamperedProof = new ZkProofRequest(
                validProof.didSubject(),
                validProof.verifierDid(),
                validProof.credentialType(),
                validProof.claimedPredicate(),
                tamperedPiA,
                validProof.proofPiB(),
                validProof.proofPiC(),
                validProof.merkleRoot(),
                validProof.challengeNonce(),
                validProof.publicSignals()
        );

        ZkProofVerificationResult result = zkpService.verifyZkProof(tamperedProof);

        assertFalse(result.isValid(), "Tampered proof must fail verification");
        assertEquals(ZkProofVerificationStatus.REJECTED_TAMPERED_PROOF, result.status());
    }

    @Test
    @DisplayName("5. Revoked credential triggers immediate rejection and updates Merkle accumulator")
    void testRevokedCredentialRejection() {
        String satoshiCredId = "VC-SATOSHI-ACC-01";
        String satoshiDid = "did:paypulse:hnw:satoshi-nakamoto";

        // Generate proof before revocation
        ZkProofRequest proof = zkpService.generateZkProof(
                satoshiDid,
                "did:paypulse:broker:morgan-stanley",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                "NET_WORTH_GTE_1M"
        );

        // Revoke Satoshi's credential
        ZkVerifiableCredentialRecord revoked = zkpService.revokeCredential(
                satoshiCredId,
                "Source of funds under regulatory inquiry"
        );
        assertTrue(revoked.isRevoked());

        // Verify accumulator updated
        ZkIdentityStats stats = zkpService.getStats();
        assertEquals(1, stats.revokedCredentialsCount());
        assertFalse(stats.revocationAccumulatorHash().isBlank());

        // Verification must now fail with REJECTED_REVOKED
        ZkProofVerificationResult result = zkpService.verifyZkProof(proof);
        assertFalse(result.isValid());
        assertEquals(ZkProofVerificationStatus.REJECTED_REVOKED, result.status());
    }

    @Test
    @DisplayName("6. Anti-replay protection prevents reusing consumed challenge nonces")
    void testAntiReplayNonceRejection() {
        String didBWater = "did:paypulse:inst:bridgewater-macro";

        ZkProofRequest proof = zkpService.generateZkProof(
                didBWater,
                "did:paypulse:clearinghouse:euroclear",
                ZkCredentialType.AML_SOURCE_OF_FUNDS_SCORE,
                "AML_PROVENANCE_SCORE_GTE_90"
        );

        // First verification: success
        ZkProofVerificationResult result1 = zkpService.verifyZkProof(proof);
        assertTrue(result1.isValid());
        assertEquals(ZkProofVerificationStatus.VERIFIED, result1.status());

        // Second verification with identical nonce: replay attack detected!
        ZkProofVerificationResult result2 = zkpService.verifyZkProof(proof);
        assertFalse(result2.isValid());
        assertEquals(ZkProofVerificationStatus.REJECTED_REPLAY_DETECTED, result2.status());
    }

    @Test
    @DisplayName("7. Issuing a new credential updates active Merkle root deterministically")
    void testIssueNewCredentialAndRecomputeMerkleTree() {
        String initialRoot = zkpService.getStats().activeMerkleRoot();

        IssueCredentialRequest req = new IssueCredentialRequest(
                "did:paypulse:inst:goldman-sachs-ibd",
                "Goldman Sachs Investment Banking Division",
                "did:paypulse:issuer:sec-accreditation",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                365,
                "GOLDMAN_SECRET_SALT_IBD_77"
        );

        ZkVerifiableCredentialRecord record = zkpService.issueCredential(req);
        assertNotNull(record.credentialId());
        assertFalse(record.isRevoked());

        String newRoot = zkpService.getStats().activeMerkleRoot();
        assertNotEquals(initialRoot, newRoot, "Merkle root must update upon new credential leaf addition");

        // Prover can now generate proof for Goldman
        ZkProofRequest proof = zkpService.generateZkProof(
                "did:paypulse:inst:goldman-sachs-ibd",
                "did:paypulse:clearinghouse:cme-group",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                "INSTITUTIONAL_QUALIFIED_PURCHASER"
        );
        ZkProofVerificationResult result = zkpService.verifyZkProof(proof);
        assertTrue(result.isValid());
        assertEquals(ZkProofVerificationStatus.VERIFIED, result.status());
    }

    @Test
    @DisplayName("8. Unauthorized issuer DID is rejected upon issuance")
    void testUnauthorizedIssuerRejection() {
        IssueCredentialRequest invalidReq = new IssueCredentialRequest(
                "did:paypulse:inst:rogue-entity",
                "Rogue Fund Ltd",
                "did:paypulse:issuer:fake-authority",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                30,
                "SALT"
        );

        assertThrows(IllegalArgumentException.class, () -> zkpService.issueCredential(invalidReq),
                "Should reject issuance from untrusted issuer");
    }
}

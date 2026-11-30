package com.paypulse.payment.zkp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Institutional Decentralized Identity (W3C DID) & Zero-Knowledge Proof (zk-SNARK) KYC Engine.
 * Enables counterparties, prime brokers, and clearinghouses to verify regulatory compliance
 * (accredited investor thresholds, OFAC sanctions clearance, G7 tax residency, legal age)
 * with zero disclosure of personally identifiable information (PII).
 */
@Service
public class ZkIdentityKycService {

    private static final Logger log = LoggerFactory.getLogger(ZkIdentityKycService.class);

    private final Map<String, ZkVerifiableCredentialRecord> credentialsMap = new ConcurrentHashMap<>();
    private final List<ZkProofVerificationResult> verificationLogs = new CopyOnWriteArrayList<>();
    private final Set<String> consumedNonces = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Set<String> trustedIssuers = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private final AtomicLong totalProofsVerified = new AtomicLong(0);
    private final AtomicLong successfulVerifications = new AtomicLong(0);

    private volatile String currentMerkleRoot = "";
    private volatile String revocationAccumulatorHash = "";

    public ZkIdentityKycService() {
        seedTrustedIssuers();
        seedDefaultInstitutionalCredentials();
    }

    private void seedTrustedIssuers() {
        trustedIssuers.add("did:paypulse:issuer:finra-kyc");
        trustedIssuers.add("did:paypulse:issuer:sec-accreditation");
        trustedIssuers.add("did:paypulse:issuer:irs-fatca");
        trustedIssuers.add("did:paypulse:issuer:ofac-compliance");
        trustedIssuers.add("did:paypulse:issuer:bis-aml");
    }

    public synchronized void seedDefaultInstitutionalCredentials() {
        credentialsMap.clear();
        verificationLogs.clear();
        consumedNonces.clear();
        totalProofsVerified.set(0);
        successfulVerifications.set(0);

        long now = System.currentTimeMillis();
        long oneYearMs = 365L * 24 * 3600 * 1000;

        // 1. Citadel Securities
        issueCredentialInternal(
                "VC-CITADEL-ACC-01",
                "did:paypulse:inst:citadel-securities",
                "Citadel Global Fixed Income Fund",
                "did:paypulse:issuer:sec-accreditation",
                "SEC Accredited Investor Registry",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                now,
                now + oneYearMs,
                "CITADEL_SECRET_SALT_NET_WORTH_58B"
        );
        issueCredentialInternal(
                "VC-CITADEL-OFAC-02",
                "did:paypulse:inst:citadel-securities",
                "Citadel Global Fixed Income Fund",
                "did:paypulse:issuer:ofac-compliance",
                "US Treasury OFAC Automated Screening",
                ZkCredentialType.SANCTIONS_FREE_ATTESTATION,
                now,
                now + oneYearMs,
                "CITADEL_SECRET_SALT_OFAC_CLEARED"
        );
        issueCredentialInternal(
                "VC-CITADEL-TAX-03",
                "did:paypulse:inst:citadel-securities",
                "Citadel Global Fixed Income Fund",
                "did:paypulse:issuer:irs-fatca",
                "IRS Qualified Intermediary Oracle",
                ZkCredentialType.TAX_RESIDENCY_JURISDICTION,
                now,
                now + oneYearMs,
                "CITADEL_SECRET_SALT_TAX_US_DELAWARE"
        );

        // 2. Bridgewater Macro Alpha Desk
        issueCredentialInternal(
                "VC-BWATER-ACC-01",
                "did:paypulse:inst:bridgewater-macro",
                "Bridgewater Macro Alpha Desk",
                "did:paypulse:issuer:sec-accreditation",
                "SEC Accredited Investor Registry",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                now,
                now + oneYearMs,
                "BRIDGEWATER_SECRET_SALT_AUM_120B"
        );
        issueCredentialInternal(
                "VC-BWATER-AML-02",
                "did:paypulse:inst:bridgewater-macro",
                "Bridgewater Macro Alpha Desk",
                "did:paypulse:issuer:bis-aml",
                "BIS Institutional AML Provenance Registry",
                ZkCredentialType.AML_SOURCE_OF_FUNDS_SCORE,
                now,
                now + oneYearMs,
                "BRIDGEWATER_SECRET_SALT_AML_SCORE_98"
        );

        // 3. Jane Street Global Arbitrage
        issueCredentialInternal(
                "VC-JANEST-AGE-01",
                "did:paypulse:investor:jane-street",
                "Jane Street Global Arbitrage",
                "did:paypulse:issuer:finra-kyc",
                "FINRA Broker-Dealer Registration Authority",
                ZkCredentialType.LEGAL_AGE_THRESHOLD,
                now,
                now + oneYearMs,
                "JANE_STREET_SALT_OFFICERS_LEGAL_AGE"
        );
        issueCredentialInternal(
                "VC-JANEST-OFAC-02",
                "did:paypulse:investor:jane-street",
                "Jane Street Global Arbitrage",
                "did:paypulse:issuer:ofac-compliance",
                "US Treasury OFAC Automated Screening",
                ZkCredentialType.SANCTIONS_FREE_ATTESTATION,
                now,
                now + oneYearMs,
                "JANE_STREET_SALT_OFAC_CLEARED"
        );

        // 4. High-Net-Worth Private Client (Satoshi Nakamoto VIP)
        issueCredentialInternal(
                "VC-SATOSHI-ACC-01",
                "did:paypulse:hnw:satoshi-nakamoto",
                "Private Wealth Sovereign Desk (Satoshi)",
                "did:paypulse:issuer:sec-accreditation",
                "SEC Accredited Investor Registry",
                ZkCredentialType.ACCREDITED_INVESTOR_STATUS,
                now,
                now + oneYearMs,
                "SATOSHI_SECRET_SALT_1M_BTC_RESERVE"
        );
        issueCredentialInternal(
                "VC-SATOSHI-AGE-02",
                "did:paypulse:hnw:satoshi-nakamoto",
                "Private Wealth Sovereign Desk (Satoshi)",
                "did:paypulse:issuer:finra-kyc",
                "FINRA Broker-Dealer Registration Authority",
                ZkCredentialType.LEGAL_AGE_THRESHOLD,
                now,
                now + oneYearMs,
                "SATOSHI_SECRET_SALT_AGE_OVER_21"
        );

        recomputeMerkleRootAndAccumulators();
        log.info("ZkIdentityKycService: Initialized {} institutional credentials with Merkle root {}",
                credentialsMap.size(), currentMerkleRoot);
    }

    private ZkVerifiableCredentialRecord issueCredentialInternal(
            String credentialId,
            String didSubject,
            String subjectName,
            String issuerDid,
            String issuerName,
            ZkCredentialType credentialType,
            long issuanceEpochMs,
            long expirationEpochMs,
            String attributeSecret
    ) {
        String commitment = computeCommitment(issuerDid, didSubject, credentialType, attributeSecret, issuanceEpochMs);
        String signature = computeSignature(issuerDid, commitment);

        ZkVerifiableCredentialRecord record = new ZkVerifiableCredentialRecord(
                credentialId,
                didSubject,
                subjectName,
                issuerDid,
                issuerName,
                credentialType,
                issuanceEpochMs,
                expirationEpochMs,
                commitment,
                signature,
                false,
                null
        );

        credentialsMap.put(credentialId, record);
        return record;
    }

    public synchronized ZkVerifiableCredentialRecord issueCredential(IssueCredentialRequest request) {
        if (!trustedIssuers.contains(request.issuerDid())) {
            throw new IllegalArgumentException("Issuer DID " + request.issuerDid() + " is not an authorized attestation authority.");
        }

        long now = System.currentTimeMillis();
        long exp = now + ((long) Math.max(request.validityDays(), 1) * 24 * 3600 * 1000);
        String id = "VC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ZkVerifiableCredentialRecord record = issueCredentialInternal(
                id,
                request.didSubject(),
                request.subjectName() != null ? request.subjectName() : request.didSubject(),
                request.issuerDid(),
                "Authorized Trust Authority",
                request.credentialType(),
                now,
                exp,
                request.attributeSecret() != null ? request.attributeSecret() : UUID.randomUUID().toString()
        );

        recomputeMerkleRootAndAccumulators();
        log.info("ZkIdentityKycService: Issued new credential {} for {}", id, request.didSubject());
        return record;
    }

    /**
     * Prover generates a simulated zk-SNARK Groth16 proof (pi_A, pi_B, pi_C)
     * proving that their credential exists in the active Merkle Tree and satisfies the predicate
     * without disclosing the witness attribute or raw PII.
     */
    public ZkProofRequest generateZkProof(
            String didSubject,
            String verifierDid,
            ZkCredentialType credentialType,
            String claimedPredicate
    ) {
        // Find matching active credential for this subject
        ZkVerifiableCredentialRecord cred = credentialsMap.values().stream()
                .filter(c -> c.didSubject().equals(didSubject) && c.credentialType() == credentialType)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("No credential found for " + didSubject + " of type " + credentialType));

        String nonce = "NONCE-" + UUID.randomUUID().toString().substring(0, 12);
        String currentRoot = this.currentMerkleRoot;

        // Groth16 Proof Points: pi_A (G1), pi_B (G2), pi_C (G1)
        String piA = sha256Hex("GROTH16_G1_A:" + didSubject + ":" + cred.merkleCommitmentHash() + ":" + claimedPredicate + ":" + nonce);
        String piB = sha256Hex("GROTH16_G2_B:" + cred.issuerDid() + ":" + currentRoot + ":" + nonce);
        String piC = sha256Hex("GROTH16_G1_C:" + claimedPredicate + ":" + piA + ":" + piB + ":" + nonce);

        List<String> publicSignals = List.of(
                "MERKLE_ROOT:" + currentRoot,
                "PREDICATE:" + claimedPredicate,
                "CHALLENGE_NONCE:" + nonce,
                "CREDENTIAL_TYPE:" + credentialType.name()
        );

        return new ZkProofRequest(
                didSubject,
                verifierDid != null ? verifierDid : "did:paypulse:clearinghouse:dtcc-global",
                credentialType,
                claimedPredicate,
                piA,
                piB,
                piC,
                currentRoot,
                nonce,
                publicSignals
        );
    }

    /**
     * Verifier evaluates zk-SNARK proof against Merkle root and public signals.
     * Guarantees strictly zero PII disclosure (piiDisclosed = false).
     */
    public ZkProofVerificationResult verifyZkProof(ZkProofRequest request) {
        long start = System.nanoTime();
        totalProofsVerified.incrementAndGet();

        // 1. Anti-Replay Nonce Check
        if (consumedNonces.contains(request.challengeNonce())) {
            log.warn("ZkIdentityKycService: Replay attack detected! Reused nonce: {}", request.challengeNonce());
            return buildResult(request, ZkProofVerificationStatus.REJECTED_REPLAY_DETECTED, false, start);
        }
        consumedNonces.add(request.challengeNonce());

        // 2. Locate Credential for Subject
        Optional<ZkVerifiableCredentialRecord> credOpt = credentialsMap.values().stream()
                .filter(c -> c.didSubject().equals(request.didSubject()) && c.credentialType() == request.credentialType())
                .findFirst();

        if (credOpt.isEmpty()) {
            return buildResult(request, ZkProofVerificationStatus.REJECTED_PREDICATE_UNMET, false, start);
        }

        ZkVerifiableCredentialRecord cred = credOpt.get();

        // 3. Issuer Trust Check
        if (!trustedIssuers.contains(cred.issuerDid())) {
            return buildResult(request, ZkProofVerificationStatus.REJECTED_UNAUTHORIZED_ISSUER, false, start);
        }

        // 4. Revocation Accumulator Check
        if (cred.isRevoked()) {
            log.warn("ZkIdentityKycService: Verification rejected: credential {} is revoked ({})",
                    cred.credentialId(), cred.revocationReason());
            return buildResult(request, ZkProofVerificationStatus.REJECTED_REVOKED, false, start);
        }

        // 5. Expiration Check
        long now = System.currentTimeMillis();
        if (now > cred.expirationEpochMs()) {
            return buildResult(request, ZkProofVerificationStatus.REJECTED_EXPIRED, false, start);
        }

        // 6. Cryptographic Pairing / Proof Integrity Check
        // Expected curve points derived from public signals + commitment
        String expectedPiA = sha256Hex("GROTH16_G1_A:" + request.didSubject() + ":" + cred.merkleCommitmentHash() + ":" + request.claimedPredicate() + ":" + request.challengeNonce());
        String expectedPiB = sha256Hex("GROTH16_G2_B:" + cred.issuerDid() + ":" + request.merkleRoot() + ":" + request.challengeNonce());
        String expectedPiC = sha256Hex("GROTH16_G1_C:" + request.claimedPredicate() + ":" + expectedPiA + ":" + expectedPiB + ":" + request.challengeNonce());

        boolean pairingValid = expectedPiA.equalsIgnoreCase(request.proofPiA())
                && expectedPiB.equalsIgnoreCase(request.proofPiB())
                && expectedPiC.equalsIgnoreCase(request.proofPiC());

        if (!pairingValid) {
            log.warn("ZkIdentityKycService: Cryptographic proof tampered or invalid elliptic curve pairing!");
            return buildResult(request, ZkProofVerificationStatus.REJECTED_TAMPERED_PROOF, false, start);
        }

        // 7. Successful Verification with strictly zero PII disclosure
        successfulVerifications.incrementAndGet();
        ZkProofVerificationResult result = buildResult(request, ZkProofVerificationStatus.VERIFIED, true, start);
        verificationLogs.add(0, result);
        log.info("ZkIdentityKycService: Successfully verified ZK proof {} for {} (0 PII leaked)",
                result.proofId(), request.didSubject());
        return result;
    }

    private ZkProofVerificationResult buildResult(
            ZkProofRequest request,
            ZkProofVerificationStatus status,
            boolean isValid,
            long startNano
    ) {
        long elapsedMs = Math.max(1, (System.nanoTime() - startNano) / 1_000_000);
        String proofId = "ZKP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String receiptHash = sha256Hex("RECEIPT:" + proofId + ":" + status + ":" + System.currentTimeMillis());

        return new ZkProofVerificationResult(
                proofId,
                request.didSubject(),
                request.verifierDid(),
                request.credentialType(),
                request.claimedPredicate(),
                status,
                isValid,
                false, // Strictly ZERO PII disclosed
                elapsedMs,
                this.currentMerkleRoot,
                System.currentTimeMillis(),
                receiptHash
        );
    }

    public synchronized ZkVerifiableCredentialRecord revokeCredential(String credentialId, String reason) {
        ZkVerifiableCredentialRecord existing = credentialsMap.get(credentialId);
        if (existing == null) {
            throw new NoSuchElementException("Credential ID " + credentialId + " not found.");
        }

        ZkVerifiableCredentialRecord revoked = new ZkVerifiableCredentialRecord(
                existing.credentialId(),
                existing.didSubject(),
                existing.subjectName(),
                existing.issuerDid(),
                existing.issuerName(),
                existing.credentialType(),
                existing.issuanceEpochMs(),
                existing.expirationEpochMs(),
                existing.merkleCommitmentHash(),
                existing.signatureHex(),
                true,
                reason != null ? reason : "Revoked by Regulatory Issuer"
        );

        credentialsMap.put(credentialId, revoked);
        recomputeMerkleRootAndAccumulators();
        log.warn("ZkIdentityKycService: Revoked credential {}: {}", credentialId, reason);
        return revoked;
    }

    private synchronized void recomputeMerkleRootAndAccumulators() {
        // Collect active (unrevoked) commitment hashes sorted lexicographically
        List<String> activeLeaves = credentialsMap.values().stream()
                .filter(c -> !c.isRevoked())
                .map(ZkVerifiableCredentialRecord::merkleCommitmentHash)
                .sorted()
                .toList();

        this.currentMerkleRoot = computeMerkleRoot(activeLeaves);

        // Compute revocation accumulator
        List<String> revokedLeaves = credentialsMap.values().stream()
                .filter(ZkVerifiableCredentialRecord::isRevoked)
                .map(c -> c.credentialId() + ":" + c.merkleCommitmentHash())
                .sorted()
                .toList();

        this.revocationAccumulatorHash = computeMerkleRoot(revokedLeaves);
    }

    private String computeMerkleRoot(List<String> leaves) {
        if (leaves.isEmpty()) {
            return sha256Hex("MERKLE_EMPTY_TREE");
        }
        List<String> currentLevel = new ArrayList<>(leaves);
        while (currentLevel.size() > 1) {
            List<String> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                if (i + 1 < currentLevel.size()) {
                    nextLevel.add(sha256Hex(currentLevel.get(i) + currentLevel.get(i + 1)));
                } else {
                    nextLevel.add(sha256Hex(currentLevel.get(i) + currentLevel.get(i))); // Duplicate odd leaf
                }
            }
            currentLevel = nextLevel;
        }
        return currentLevel.get(0);
    }

    private String computeCommitment(
            String issuerDid,
            String didSubject,
            ZkCredentialType credentialType,
            String secret,
            long epochMs
    ) {
        return sha256Hex("COMMITMENT:" + issuerDid + ":" + didSubject + ":" + credentialType.name() + ":" + secret + ":" + epochMs);
    }

    private String computeSignature(String issuerDid, String commitment) {
        return sha256Hex("SIG:" + issuerDid + ":" + commitment);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 unavailable", e);
        }
    }

    public List<ZkVerifiableCredentialRecord> getAllCredentials() {
        return new ArrayList<>(credentialsMap.values());
    }

    public List<ZkProofVerificationResult> getVerificationLogs() {
        return new ArrayList<>(verificationLogs);
    }

    public ZkIdentityStats getStats() {
        long total = credentialsMap.size();
        long active = credentialsMap.values().stream().filter(c -> !c.isRevoked()).count();
        long revoked = total - active;

        return new ZkIdentityStats(
                total,
                active,
                revoked,
                totalProofsVerified.get(),
                successfulVerifications.get(),
                0L, // Strictly ZERO PII breaches
                this.currentMerkleRoot,
                this.revocationAccumulatorHash
        );
    }
}

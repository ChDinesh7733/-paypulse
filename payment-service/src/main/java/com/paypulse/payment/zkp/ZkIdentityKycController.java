package com.paypulse.payment.zkp;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API for W3C Decentralized Identity (DID) & Zero-Knowledge Proof (zk-SNARK) KYC Engine.
 */
@RestController
@RequestMapping("/api/v1/zkp")
@CrossOrigin(origins = "*")
public class ZkIdentityKycController {

    private final ZkIdentityKycService zkpService;

    public ZkIdentityKycController(ZkIdentityKycService zkpService) {
        this.zkpService = zkpService;
    }

    @GetMapping("/credentials")
    public ResponseEntity<List<ZkVerifiableCredentialRecord>> getCredentials() {
        return ResponseEntity.ok(zkpService.getAllCredentials());
    }

    @PostMapping("/issue")
    public ResponseEntity<ZkVerifiableCredentialRecord> issueCredential(@RequestBody IssueCredentialRequest request) {
        return ResponseEntity.ok(zkpService.issueCredential(request));
    }

    public record GenerateProofPayload(
            String didSubject,
            String verifierDid,
            ZkCredentialType credentialType,
            String claimedPredicate
    ) {}

    @PostMapping("/generate-proof")
    public ResponseEntity<ZkProofRequest> generateProof(@RequestBody GenerateProofPayload payload) {
        return ResponseEntity.ok(zkpService.generateZkProof(
                payload.didSubject(),
                payload.verifierDid(),
                payload.credentialType(),
                payload.claimedPredicate()
        ));
    }

    @PostMapping("/verify")
    public ResponseEntity<ZkProofVerificationResult> verifyProof(@RequestBody ZkProofRequest request) {
        return ResponseEntity.ok(zkpService.verifyZkProof(request));
    }

    public record RevokePayload(String credentialId, String reason) {}

    @PostMapping("/revoke")
    public ResponseEntity<ZkVerifiableCredentialRecord> revokeCredential(@RequestBody RevokePayload payload) {
        return ResponseEntity.ok(zkpService.revokeCredential(payload.credentialId(), payload.reason()));
    }

    @GetMapping("/logs")
    public ResponseEntity<List<ZkProofVerificationResult>> getLogs() {
        return ResponseEntity.ok(zkpService.getVerificationLogs());
    }

    @GetMapping("/stats")
    public ResponseEntity<ZkIdentityStats> getStats() {
        return ResponseEntity.ok(zkpService.getStats());
    }

    @PostMapping("/reset")
    public ResponseEntity<ZkIdentityStats> reset() {
        zkpService.seedDefaultInstitutionalCredentials();
        return ResponseEntity.ok(zkpService.getStats());
    }
}

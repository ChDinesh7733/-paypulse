package com.paypulse.frontier.pqc.controller;

import com.paypulse.frontier.pqc.entity.PqcMigrationPolicyEntity;
import com.paypulse.frontier.pqc.entity.PqcParticipantKeyEntity;
import com.paypulse.frontier.pqc.entity.SignedPaymentAuthorizationEntity;
import com.paypulse.frontier.pqc.model.*;
import com.paypulse.frontier.pqc.service.PqcAgilityService;
import com.paypulse.frontier.pqc.service.PqcBenchmarkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/pqc")
@RequiredArgsConstructor
@Tag(name = "Post-Quantum Crypto Agility", description = "Hybrid Classical (Ed25519) and Post-Quantum (ML-DSA-65) Dual-Signatures")
public class PqcAgilityController {

    private final PqcAgilityService pqcService;
    private final PqcBenchmarkService benchmarkService;

    public record RegisterParticipantRequest(
            String participantId,
            String participantName,
            CryptoAlgorithmSuite suite
    ) {}

    public record SignPaymentRequest(
            String corridor,
            String senderId,
            String receiverId,
            BigDecimal amount,
            String currency,
            String paymentReference
    ) {}

    public record VerifyPaymentRequest(
            String paymentReference,
            String corridor,
            String senderId,
            String receiverId,
            BigDecimal amount,
            String currency,
            CryptoAlgorithmSuite messageSuite,
            String classicSignatureHex,
            String pqcSignatureHex
    ) {}

    public record UpdateCorridorPolicyRequest(
            String corridor,
            CryptoAlgorithmSuite suite,
            Boolean allowDowngrade
    ) {}

    public record BenchmarkRequest(
            Integer iterations
    ) {}

    public record ParticipantPublicKeyResponse(
            String participantId,
            String participantName,
            String activeSuite,
            String classicPublicKeyHex,
            String pqcPublicKeyHex,
            String keyStatus
    ) {}

    @PostMapping("/participants/register")
    @Operation(summary = "Register participant and provision dual keypairs")
    public ResponseEntity<CompositeKeyPair> registerParticipant(@RequestBody RegisterParticipantRequest req) {
        CompositeKeyPair pair = pqcService.registerParticipant(req.participantId(), req.participantName(), req.suite());
        return ResponseEntity.ok(pair);
    }

    @GetMapping("/participants/{id}/keys")
    @Operation(summary = "Export participant public keys and crypto suite specification")
    public ResponseEntity<ParticipantPublicKeyResponse> getParticipantKeys(@PathVariable("id") String id) {
        PqcParticipantKeyEntity entity = pqcService.getParticipantKeys(id);
        return ResponseEntity.ok(new ParticipantPublicKeyResponse(
                entity.getParticipantId(),
                entity.getParticipantName(),
                entity.getActiveSuite(),
                entity.getClassicPublicKeyHex(),
                entity.getPqcPublicKeyHex(),
                entity.getKeyStatus()
        ));
    }

    @PostMapping("/sign")
    @Operation(summary = "Authorize and sign payment under active suite (Classic, Hybrid, or Strict PQC)")
    public ResponseEntity<SignedPaymentAuthorizationEntity> signPayment(@RequestBody SignPaymentRequest req) {
        SignedPaymentAuthorizationEntity entity = pqcService.signPayment(
                req.corridor(),
                req.senderId(),
                req.receiverId(),
                req.amount(),
                req.currency(),
                req.paymentReference()
        );
        return ResponseEntity.ok(entity);
    }

    @PostMapping("/verify")
    @Operation(summary = "Verify incoming payment signatures (dual-verification in hybrid mode)")
    public ResponseEntity<PqcVerificationVerdict> verifyPayment(@RequestBody VerifyPaymentRequest req) {
        PqcVerificationVerdict verdict = pqcService.verifyPayment(
                req.paymentReference(),
                req.corridor(),
                req.senderId(),
                req.receiverId(),
                req.amount(),
                req.currency(),
                req.messageSuite(),
                req.classicSignatureHex(),
                req.pqcSignatureHex()
        );
        return ResponseEntity.ok(verdict);
    }

    @GetMapping("/authorizations/{ref}")
    @Operation(summary = "Retrieve signed payment authorization details")
    public ResponseEntity<SignedPaymentAuthorizationEntity> getAuthorization(@PathVariable("ref") String ref) {
        return ResponseEntity.ok(pqcService.getAuthorization(ref));
    }

    @PostMapping("/policies/corridor")
    @Operation(summary = "Update corridor migration policy and anti-downgrade rules")
    public ResponseEntity<PqcMigrationPolicyEntity> updateCorridorPolicy(@RequestBody UpdateCorridorPolicyRequest req) {
        PqcMigrationPolicyEntity policy = pqcService.setCorridorPolicy(
                req.corridor(),
                req.suite(),
                req.allowDowngrade() != null && req.allowDowngrade()
        );
        return ResponseEntity.ok(policy);
    }

    @GetMapping("/policies")
    @Operation(summary = "List all corridor migration policies")
    public ResponseEntity<List<PqcMigrationPolicyEntity>> getAllPolicies() {
        return ResponseEntity.ok(pqcService.getAllPolicies());
    }

    @GetMapping("/telemetry/bandwidth")
    @Operation(summary = "Retrieve comparative wire overhead statistics")
    public ResponseEntity<BandwidthOverheadStats> getBandwidthStats() {
        return ResponseEntity.ok(pqcService.getBandwidthStats());
    }

    @PostMapping("/benchmark")
    @Operation(summary = "Execute honest empirical latency benchmarks comparing Classic, PQC, and Hybrid suites")
    public ResponseEntity<PqcBenchmarkReport> runBenchmark(@RequestBody(required = false) BenchmarkRequest req) {
        int iter = req != null && req.iterations() != null ? req.iterations() : 50;
        return ResponseEntity.ok(benchmarkService.runBenchmark(iter));
    }
}

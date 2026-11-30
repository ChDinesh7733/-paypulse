package com.paypulse.payment.carbon;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.Map;

/**
 * REST Controller for the Green FinTech Carbon Offset Clearinghouse & Scope 1-3 Settlement Engine.
 */
@RestController
@RequestMapping("/api/v1/carbon")
@CrossOrigin(origins = "*")
public class CarbonOffsetClearingController {

    private final CarbonOffsetClearingService carbonService;

    public CarbonOffsetClearingController(CarbonOffsetClearingService carbonService) {
        this.carbonService = carbonService;
    }

    @PostMapping("/estimate")
    public ResponseEntity<TransactionEmissionEstimate> estimateEmissions(@RequestBody EstimateEmissionsRequest request) {
        return ResponseEntity.ok(carbonService.estimateEmissions(request));
    }

    @PostMapping("/retire")
    public ResponseEntity<CarbonRetirementCertificate> retireCredits(@RequestBody RetireCreditsRequest request) {
        return ResponseEntity.ok(carbonService.retireCredits(request));
    }

    @GetMapping("/verify/{certificateId}")
    public ResponseEntity<CarbonVerificationResult> verifyCertificate(@PathVariable String certificateId) {
        return ResponseEntity.ok(carbonService.verifyCertificate(certificateId));
    }

    @GetMapping("/projects")
    public ResponseEntity<Collection<CarbonProjectBatch>> getProjects() {
        return ResponseEntity.ok(carbonService.getProjects());
    }

    @GetMapping("/certificates")
    public ResponseEntity<Collection<CarbonRetirementCertificate>> getCertificates() {
        return ResponseEntity.ok(carbonService.getCertificates());
    }

    @GetMapping("/certificates/{certificateId}")
    public ResponseEntity<CarbonRetirementCertificate> getCertificateById(@PathVariable String certificateId) {
        return carbonService.getCertificateById(certificateId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(carbonService.getClearinghouseStats());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        carbonService.reset();
        return ResponseEntity.ok(Map.of("message", "Carbon clearinghouse state reset to initial baseline successfully"));
    }
}

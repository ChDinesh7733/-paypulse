package com.paypulse.frontier.mesh.controller;

import com.paypulse.frontier.mesh.model.*;
import com.paypulse.frontier.mesh.service.GlobalRegulatorySandboxAdapter;
import com.paypulse.frontier.mesh.service.MpcThresholdCustodyEngine;
import com.paypulse.frontier.mesh.service.W3CDecentralizedIdentifierResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/mesh")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Institutional Identity, MPC Custody & Regulatory Mesh", description = "W3C DID Documents, Shamir-FROST 2-of-3 MPC Threshold Key Custody, and Global Regulatory Adapters")
@CrossOrigin(origins = "*")
public class InstitutionalMeshController {

    private final W3CDecentralizedIdentifierResolver didResolver;
    private final MpcThresholdCustodyEngine mpcEngine;
    private final GlobalRegulatorySandboxAdapter regulatoryAdapter;

    @GetMapping("/did/{did}")
    @Operation(summary = "Resolve institutional W3C DID document", description = "Resolves decentralized identifier document, verification keys, and service endpoints.")
    public ResponseEntity<W3CDidDocument> resolveDid(@PathVariable String did) {
        return didResolver.resolveDid(did)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/vc/{did}")
    @Operation(summary = "Query institutional Verifiable Credential", description = "Returns GLEIF-accredited institutional credential with LEI, banking license, and AML validity.")
    public ResponseEntity<InstitutionalVerifiableCredential> getCredential(@PathVariable String did) {
        return didResolver.getCredentialForDid(did)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/mpc/sign")
    @Operation(summary = "Execute 2-of-3 MPC threshold signing session", description = "Aggregates partial signatures from isolated vault nodes without ever assembling the master custody key.")
    public ResponseEntity<MpcThresholdSignature> executeMpcSign(
            @RequestParam String message,
            @RequestParam(defaultValue = "1,2") List<Integer> nodes) {
        MpcThresholdSignature sig = mpcEngine.executeThresholdSign(message, nodes);
        return ResponseEntity.ok(sig);
    }

    @GetMapping("/mpc/share/{index}")
    @Operation(summary = "Query MPC node metadata", description = "Returns participant metadata and verification commitment without revealing private polynomial share.")
    public ResponseEntity<MpcKeyShare> getShareMetadata(@PathVariable int index) {
        MpcKeyShare share = mpcEngine.getShareMetadata(index);
        if (share == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(share);
    }

    @PostMapping("/regulatory/envelope")
    @Operation(summary = "Generate jurisdiction compliance envelope", description = "Translates settlement intent into regulatory envelope for RBI, MAS, EU, or US frameworks.")
    public ResponseEntity<RegulatoryEnvelope> generateRegulatoryEnvelope(
            @RequestParam RegulatoryEnvelope.JurisdictionCode jurisdiction,
            @RequestParam String gtxId,
            @RequestParam(required = false) String originatorLei,
            @RequestParam(required = false) String beneficiaryLei,
            @RequestParam BigDecimal amount,
            @RequestParam String currency) {
        RegulatoryEnvelope env = regulatoryAdapter.generateJurisdictionEnvelope(
                jurisdiction, gtxId, originatorLei, beneficiaryLei, amount, currency);
        return ResponseEntity.ok(env);
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "frontier-institutional-mesh",
                "port", "8104",
                "custodyScheme", "Shamir-FROST 2-of-3 Threshold",
                "identityStandard", "W3C DID v1.0"
        ));
    }
}

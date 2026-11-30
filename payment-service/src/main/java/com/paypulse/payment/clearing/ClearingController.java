package com.paypulse.payment.clearing;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API for Multilateral Netting Clearinghouse & ISO 20022 Messaging Engine.
 */
@RestController
@RequestMapping("/api/v1/clearing")
@CrossOrigin(origins = "*")
@Tag(name = "Clearing & ISO 20022 Engine", description = "Multilateral Netting Clearinghouse, Gridlock Resolution, and ISO 20022 Financial Messaging")
public class ClearingController {

    private final ClearingHouseService clearingHouseService;

    public ClearingController(ClearingHouseService clearingHouseService) {
        this.clearingHouseService = clearingHouseService;
    }

    @GetMapping("/members")
    @Operation(summary = "Get all registered clearinghouse member financial institutions")
    public ResponseEntity<List<ClearingMember>> getMembers() {
        return ResponseEntity.ok(clearingHouseService.getRegisteredMembers());
    }

    @GetMapping("/obligations")
    @Operation(summary = "Get active gross interbank obligations pending netting cut-off")
    public ResponseEntity<List<InterbankObligation>> getObligations() {
        return ResponseEntity.ok(clearingHouseService.getDefaultSyntheticObligations());
    }

    @PostMapping("/netting-run")
    @Operation(summary = "Execute Multilateral Netting Clearing Cycle with Zero-Sum Invariant verification")
    public ResponseEntity<NettingBatchResult> runNetting(@RequestBody(required = false) List<InterbankObligation> obligations) {
        NettingBatchResult result = clearingHouseService.runMultilateralNetting(obligations);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/iso20022/generate")
    @Operation(summary = "Generate canonical ISO 20022 XML (pacs.008 or pacs.009) with RFC 4122 UETR")
    public ResponseEntity<Iso20022Message> generateIsoMessage(@RequestBody Map<String, Object> request) {
        String type = (String) request.getOrDefault("type", "pacs.008");
        String debtor = (String) request.getOrDefault("debtorBic", "CHASUS33");
        String creditor = (String) request.getOrDefault("creditorBic", "HBUKGB41");
        BigDecimal amount = new BigDecimal(request.getOrDefault("amount", "2500000.00").toString());
        String currency = (String) request.getOrDefault("currency", "USD");
        String purpose = (String) request.getOrDefault("purposeCode", "SALA");
        String batchId = (String) request.getOrDefault("batchId", "BATCH-NET-01");

        Iso20022Message msg;
        if ("pacs.009".equalsIgnoreCase(type)) {
            msg = clearingHouseService.generatePacs009(debtor, creditor, amount, currency, batchId);
        } else {
            msg = clearingHouseService.generatePacs008(debtor, creditor, amount, currency, purpose);
        }

        return ResponseEntity.ok(msg);
    }

    @PostMapping("/iso20022/validate")
    @Operation(summary = "Validate arbitrary ISO 20022 XML against XSD syntax and BIC/UETR rules")
    public ResponseEntity<Iso20022Message> validateIsoXml(@RequestBody Map<String, String> request) {
        String xml = request.getOrDefault("xml", "");
        Iso20022Message result = clearingHouseService.validateIso20022Xml(xml);
        return ResponseEntity.ok(result);
    }
}

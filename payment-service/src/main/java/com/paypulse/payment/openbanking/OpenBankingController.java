package com.paypulse.payment.openbanking;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * REST API Controller for Open Banking Account Aggregator & PSD2 / FDX Biometric Consent.
 */
@RestController
@RequestMapping("/api/v1/openbanking")
@CrossOrigin(origins = "*")
public class OpenBankingController {

    private final OpenBankingAggregatorService aggregatorService;

    public OpenBankingController(OpenBankingAggregatorService aggregatorService) {
        this.aggregatorService = aggregatorService;
    }

    @GetMapping("/institutions")
    public ResponseEntity<List<BankInstitution>> getInstitutions() {
        return ResponseEntity.ok(aggregatorService.listInstitutions());
    }

    @PostMapping("/consent/initiate")
    public ResponseEntity<OpenBankingConsent> initiateConsent(@RequestBody Map<String, Object> request) {
        String customerId = (String) request.getOrDefault("customerId", "cust_tier1_corp");
        String institutionId = (String) request.get("institutionId");
        String biometricMethod = (String) request.getOrDefault("biometricMethod", "FIDO2_PASSKEY");

        Set<ConsentScope> scopes = Set.of(ConsentScope.ACCOUNTS_READ, ConsentScope.BALANCES_READ, ConsentScope.TRANSACTIONS_ENRICHED);
        if (request.containsKey("scopes")) {
            @SuppressWarnings("unchecked")
            List<String> scopeList = (List<String>) request.get("scopes");
            scopes = scopeList.stream().map(ConsentScope::valueOf).collect(Collectors.toSet());
        }

        OpenBankingConsent consent = aggregatorService.initiateConsent(customerId, institutionId, scopes, biometricMethod);
        return ResponseEntity.ok(consent);
    }

    @PostMapping("/consent/{consentId}/revoke")
    public ResponseEntity<OpenBankingConsent> revokeConsent(@PathVariable String consentId) {
        OpenBankingConsent revoked = aggregatorService.revokeConsent(consentId);
        return ResponseEntity.ok(revoked);
    }

    @GetMapping("/consents")
    public ResponseEntity<List<OpenBankingConsent>> getConsents(@RequestParam(required = false) String customerId) {
        return ResponseEntity.ok(aggregatorService.listConsents(customerId));
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<LinkedAccount>> getAccounts(@RequestParam(required = false) String customerId) {
        return ResponseEntity.ok(aggregatorService.getLinkedAccounts(customerId));
    }

    @GetMapping("/transactions/enriched")
    public ResponseEntity<List<EnrichedTransaction>> getEnrichedTransactions() {
        return ResponseEntity.ok(aggregatorService.getTransactionStream());
    }

    @PostMapping("/enrich")
    public ResponseEntity<EnrichedTransaction> enrichCustomStatement(@RequestBody Map<String, Object> request) {
        String rawLine = (String) request.getOrDefault("rawStatementLine", "SQ *TEST MERCHANT");
        String accountId = (String) request.getOrDefault("accountId", "acc_jpm_chk_01");
        BigDecimal amount = request.containsKey("amount") ? new BigDecimal(request.get("amount").toString()) : new BigDecimal("-50.00");
        String currency = (String) request.getOrDefault("currency", "USD");

        EnrichedTransaction enriched = aggregatorService.enrichTransaction(rawLine, accountId, amount, currency);
        return ResponseEntity.ok(enriched);
    }
}

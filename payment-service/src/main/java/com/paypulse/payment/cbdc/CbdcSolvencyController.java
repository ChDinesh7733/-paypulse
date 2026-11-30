package com.paypulse.payment.cbdc;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * REST API for Programmable CBDC, Merkle-Sum Proof of Solvency, and Atomic DvP Escrow.
 */
@RestController
@RequestMapping("/api/v1/cbdc")
@CrossOrigin(origins = "*")
public class CbdcSolvencyController {

    private final CbdcSolvencyService cbdcService;

    public CbdcSolvencyController(CbdcSolvencyService cbdcService) {
        this.cbdcService = cbdcService;
    }

    @GetMapping("/solvency/attestation")
    public ResponseEntity<SolvencyAttestation> getAttestation() {
        return ResponseEntity.ok(cbdcService.generateSolvencyAttestation());
    }

    @GetMapping("/solvency/proof/{accountId}")
    public ResponseEntity<Map<String, Object>> getAccountProof(@PathVariable String accountId) {
        return ResponseEntity.ok(cbdcService.generateAccountInclusionProof(accountId));
    }

    @GetMapping("/solvency/accounts")
    public ResponseEntity<Map<String, BigDecimal>> getDepositAccounts() {
        return ResponseEntity.ok(cbdcService.getCustomerDepositAccounts());
    }

    @PostMapping("/pbm/mint")
    public ResponseEntity<PurposeBoundToken> mintToken(@RequestBody Map<String, Object> payload) {
        String issuer = payload.getOrDefault("issuerAuthority", "Central Bank Digital Currency Authority").toString();
        String beneficiary = payload.get("beneficiaryAccountId").toString();
        BigDecimal amount = new BigDecimal(payload.get("amountUsd").toString());
        @SuppressWarnings("unchecked")
        List<String> mccs = (List<String>) payload.getOrDefault("whitelistedMccs", List.of("5411"));
        long duration = Long.parseLong(payload.getOrDefault("durationSeconds", "604800").toString());

        return ResponseEntity.ok(cbdcService.mintPbmToken(issuer, beneficiary, amount, new HashSet<>(mccs), duration));
    }

    @PostMapping("/pbm/redeem")
    public ResponseEntity<Map<String, Object>> redeemToken(@RequestBody Map<String, Object> payload) {
        String tokenId = payload.get("tokenId").toString();
        String mcc = payload.get("merchantMcc").toString();
        BigDecimal amt = new BigDecimal(payload.get("purchaseAmountUsd").toString());
        return ResponseEntity.ok(cbdcService.redeemPbmToken(tokenId, mcc, amt));
    }

    @GetMapping("/pbm/tokens")
    public ResponseEntity<List<PurposeBoundToken>> getTokens() {
        return ResponseEntity.ok(cbdcService.getPbmTokens());
    }

    @PostMapping("/dvp/execute")
    public ResponseEntity<AtomicDvpEscrow> executeDvp(@RequestBody Map<String, Object> payload) {
        String buyer = payload.get("buyerAccountId").toString();
        String seller = payload.get("sellerAccountId").toString();
        BigDecimal amt = new BigDecimal(payload.get("cbdcAmountUsd").toString());
        String assetId = payload.get("assetIdentifier").toString();
        int qty = Integer.parseInt(payload.getOrDefault("assetQuantity", "1").toString());
        return ResponseEntity.ok(cbdcService.executeDvpSettlement(buyer, seller, amt, assetId, qty));
    }

    @GetMapping("/dvp/escrows")
    public ResponseEntity<List<AtomicDvpEscrow>> getEscrows() {
        return ResponseEntity.ok(cbdcService.getDvpEscrows());
    }
}

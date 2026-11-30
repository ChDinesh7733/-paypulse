package com.paypulse.payment.seclending;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for the Institutional Securities Lending & Collateral Optimization Engine.
 */
@RestController
@RequestMapping("/api/v1/seclending")
@CrossOrigin(origins = "*")
public class SecuritiesLendingController {

    private final SecuritiesLendingService lendingService;

    public SecuritiesLendingController(SecuritiesLendingService lendingService) {
        this.lendingService = lendingService;
    }

    @GetMapping("/loans")
    public ResponseEntity<Collection<SecuritiesLoanRecord>> getLoans() {
        return ResponseEntity.ok(lendingService.getLoans());
    }

    @GetMapping("/loans/{loanId}")
    public ResponseEntity<SecuritiesLoanRecord> getLoan(@PathVariable String loanId) {
        return ResponseEntity.ok(lendingService.getLoan(loanId));
    }

    @PostMapping("/book")
    public ResponseEntity<SecuritiesLoanRecord> bookLoan(@RequestBody BookSecuritiesLoanRequest request) {
        return ResponseEntity.ok(lendingService.bookLoan(request));
    }

    @PostMapping("/optimize-collateral")
    public ResponseEntity<CollateralOptimizationResult> optimizeCollateral(@RequestBody CollateralOptimizationRequest request) {
        return ResponseEntity.ok(lendingService.optimizeCollateral(request));
    }

    @PostMapping("/recall/{loanId}")
    public ResponseEntity<SecuritiesLoanRecord> recallLoan(@PathVariable String loanId) {
        return ResponseEntity.ok(lendingService.recallLoan(loanId));
    }

    @PostMapping("/return/{loanId}")
    public ResponseEntity<SecuritiesLoanRecord> returnSecurities(@PathVariable String loanId) {
        return ResponseEntity.ok(lendingService.returnSecurities(loanId));
    }

    @PostMapping("/price-shock")
    public ResponseEntity<List<SecuritiesLoanRecord>> applyPriceShock(@RequestBody Map<String, Object> body) {
        String isin = (String) body.get("isin");
        BigDecimal newPrice = new BigDecimal(body.get("newPrice").toString());
        return ResponseEntity.ok(lendingService.applyMarketPriceShock(isin, newPrice));
    }

    @PostMapping("/buy-in/{loanId}")
    public ResponseEntity<SecuritiesLoanRecord> executeBuyIn(@PathVariable String loanId) {
        return ResponseEntity.ok(lendingService.executeBuyIn(loanId));
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(lendingService.getDeskStats());
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        lendingService.reset();
        return ResponseEntity.ok(Map.of("message", "Securities lending state reset to initial baseline successfully"));
    }
}

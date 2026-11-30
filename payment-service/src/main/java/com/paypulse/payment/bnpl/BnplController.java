package com.paypulse.payment.bnpl;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/bnpl")
@CrossOrigin(origins = "*")
public class BnplController {

    private final BnplService bnplService;

    public BnplController(BnplService bnplService) {
        this.bnplService = bnplService;
    }

    @GetMapping("/loans")
    public ResponseEntity<List<BnplLoanRecord>> getLoans() {
        return ResponseEntity.ok(bnplService.getAllLoans());
    }

    @GetMapping("/loans/{loanId}")
    public ResponseEntity<BnplLoanRecord> getLoan(@PathVariable String loanId) {
        return bnplService.getLoanById(loanId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/underwrite")
    public ResponseEntity<BnplUnderwritingResult> underwrite(@RequestBody BnplUnderwritingRequest request) {
        return ResponseEntity.ok(bnplService.underwriteCustomer(request));
    }

    @PostMapping("/underwrite-and-create")
    public ResponseEntity<BnplLoanRecord> underwriteAndCreate(@RequestBody BnplUnderwritingRequest request) {
        return ResponseEntity.ok(bnplService.underwriteAndCreateLoan(request));
    }

    @PostMapping("/loans/{loanId}/tranches/{trancheNumber}/pay")
    public ResponseEntity<BnplLoanRecord> payTranche(
        @PathVariable String loanId,
        @PathVariable int trancheNumber
    ) {
        return ResponseEntity.ok(bnplService.payTranche(loanId, trancheNumber));
    }

    @PostMapping("/loans/{loanId}/dunning/trigger-cycle")
    public ResponseEntity<BnplLoanRecord> triggerDunningCycle(@PathVariable String loanId) {
        return ResponseEntity.ok(bnplService.triggerDunningCycle(loanId));
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetLoans() {
        bnplService.seedInitialLoans();
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "BNPL loan book reset to initial seeded contracts"));
    }
}

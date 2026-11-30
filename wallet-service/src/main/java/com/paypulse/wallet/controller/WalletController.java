package com.paypulse.wallet.controller;

import com.paypulse.common.dto.ApiResponse;
import com.paypulse.common.dto.WalletResponse;
import com.paypulse.common.dto.WalletTopUpRequest;
import com.paypulse.common.dto.WalletTransferRequest;
import com.paypulse.common.dto.WalletTransferResponse;
import com.paypulse.wallet.dto.CreateWalletRequest;
import com.paypulse.wallet.dto.LedgerEntryResponse;
import com.paypulse.wallet.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Wallet & Ledger Controller", description = "Endpoints for wallet lifecycle, top-up, double-entry transfers, and statements")
public class WalletController {

    private final WalletService walletService;

    @PostMapping
    @Operation(summary = "Create account wallet", description = "Provisions a new wallet for a user with initial balance and currency")
    public ResponseEntity<ApiResponse<WalletResponse>> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        WalletResponse response = walletService.createWallet(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(response, "Wallet created successfully"));
    }

    @GetMapping("/{walletId}")
    @Operation(summary = "Get wallet details", description = "Fetches current wallet status and real-time ledger balance")
    public ResponseEntity<ApiResponse<WalletResponse>> getWallet(
            @Parameter(description = "Wallet UUID") @PathVariable UUID walletId) {
        WalletResponse response = walletService.getWallet(walletId);
        return ResponseEntity.ok(ApiResponse.success(response, "Wallet retrieved successfully"));
    }

    @PostMapping("/{walletId}/top-up")
    @Operation(summary = "Top up wallet balance", description = "Funds an existing wallet with Redlock distributed locking and ledger credit entry")
    public ResponseEntity<ApiResponse<WalletResponse>> topUp(
            @Parameter(description = "Wallet UUID") @PathVariable UUID walletId,
            @Valid @RequestBody WalletTopUpRequest request) {
        if (!walletId.equals(request.walletId())) {
            throw new IllegalArgumentException("Path variable walletId does not match request body walletId");
        }
        WalletResponse response = walletService.topUp(request);
        return ResponseEntity.ok(ApiResponse.success(response, "Wallet topped up successfully"));
    }

    @PostMapping("/transfer")
    @Operation(summary = "P2P funds transfer", description = "Executes an atomic double-entry transfer with dual-resource Redlock deadlock-prevention")
    public ResponseEntity<ApiResponse<WalletTransferResponse>> transfer(@Valid @RequestBody WalletTransferRequest request) {
        WalletTransferResponse response = walletService.transfer(request);
        return ResponseEntity.ok(ApiResponse.success(response, "Transfer completed successfully"));
    }

    @GetMapping("/{walletId}/ledger")
    @Operation(summary = "Get ledger statement", description = "Fetches full chronological audit history of DEBIT and CREDIT ledger entries")
    public ResponseEntity<ApiResponse<List<LedgerEntryResponse>>> getLedger(
            @Parameter(description = "Wallet UUID") @PathVariable UUID walletId) {
        List<LedgerEntryResponse> entries = walletService.getLedgerEntries(walletId);
        return ResponseEntity.ok(ApiResponse.success(entries, "Ledger statement retrieved successfully"));
    }

    // =========================================================================
    // Internal Saga Orchestration Endpoints (Used by payment-service)
    // =========================================================================

    @PostMapping("/{walletId}/debit")
    @Operation(summary = "Debit wallet (Internal Saga Step)", description = "Debits wallet balance as step 1 in payment saga")
    public ResponseEntity<ApiResponse<WalletResponse>> debit(
            @PathVariable UUID walletId,
            @RequestParam BigDecimal amount,
            @RequestParam UUID transactionId,
            @RequestParam(required = false, defaultValue = "Payment Debit") String description,
            @RequestParam(required = false) String referenceId) {
        WalletResponse response = walletService.debit(walletId, amount, transactionId, description, referenceId);
        return ResponseEntity.ok(ApiResponse.success(response, "Wallet debited successfully"));
    }

    @PostMapping("/{walletId}/credit")
    @Operation(summary = "Credit wallet (Internal Saga Step / Compensation)", description = "Credits wallet balance as step 2 or rollback compensation")
    public ResponseEntity<ApiResponse<WalletResponse>> credit(
            @PathVariable UUID walletId,
            @RequestParam BigDecimal amount,
            @RequestParam UUID transactionId,
            @RequestParam(required = false, defaultValue = "Payment Credit") String description,
            @RequestParam(required = false) String referenceId) {
        WalletResponse response = walletService.credit(walletId, amount, transactionId, description, referenceId);
        return ResponseEntity.ok(ApiResponse.success(response, "Wallet credited successfully"));
    }
}

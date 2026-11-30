package com.paypulse.wallet.service;

import com.paypulse.common.dto.WalletResponse;
import com.paypulse.common.dto.WalletTopUpRequest;
import com.paypulse.common.dto.WalletTransferRequest;
import com.paypulse.common.dto.WalletTransferResponse;
import com.paypulse.wallet.dto.CreateWalletRequest;
import com.paypulse.wallet.dto.LedgerEntryResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Core wallet & double-entry ledger service interface.
 */
public interface WalletService {

    WalletResponse createWallet(CreateWalletRequest request);

    WalletResponse getWallet(UUID walletId);

    WalletResponse topUp(WalletTopUpRequest request);

    WalletTransferResponse transfer(WalletTransferRequest request);

    List<LedgerEntryResponse> getLedgerEntries(UUID walletId);

    WalletResponse debit(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId);

    WalletResponse credit(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId);
}

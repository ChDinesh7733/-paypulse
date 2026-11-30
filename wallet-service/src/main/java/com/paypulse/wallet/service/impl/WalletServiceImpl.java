package com.paypulse.wallet.service.impl;

import com.paypulse.common.dto.WalletResponse;
import com.paypulse.common.dto.WalletTopUpRequest;
import com.paypulse.common.dto.WalletTransferRequest;
import com.paypulse.common.dto.WalletTransferResponse;
import com.paypulse.common.enums.LedgerEntryType;
import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.enums.WalletStatus;
import com.paypulse.common.exception.PayPulseException;
import com.paypulse.common.exception.WalletNotFoundException;
import com.paypulse.wallet.dto.CreateWalletRequest;
import com.paypulse.wallet.dto.LedgerEntryResponse;
import com.paypulse.wallet.entity.LedgerEntry;
import com.paypulse.wallet.entity.Wallet;
import com.paypulse.wallet.repository.LedgerEntryRepository;
import com.paypulse.wallet.repository.WalletRepository;
import com.paypulse.wallet.service.DistributedLockService;
import com.paypulse.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Implementation of WalletService ensuring strict double-entry consistency,
 * atomic database commits within distributed Redlock boundaries, and full auditability.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final DistributedLockService distributedLockService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public WalletResponse createWallet(CreateWalletRequest request) {
        log.info("Creating new wallet for userId: {}, currency: {}", request.userId(), request.currency());

        BigDecimal initial = request.initialBalance() != null ? request.initialBalance() : BigDecimal.ZERO;

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        Wallet saved = txTemplate.execute(status -> {
            Wallet wallet = Wallet.builder()
                    .userId(request.userId())
                    .currency(request.currency())
                    .balance(initial)
                    .status(WalletStatus.ACTIVE)
                    .build();

            Wallet persisted = walletRepository.save(wallet);

            if (initial.compareTo(BigDecimal.ZERO) > 0) {
                LedgerEntry initialEntry = LedgerEntry.builder()
                        .transactionId(UUID.randomUUID())
                        .wallet(persisted)
                        .entryType(LedgerEntryType.CREDIT)
                        .amount(initial)
                        .balanceAfter(initial)
                        .description("Initial wallet balance funding")
                        .referenceId("INIT-" + UUID.randomUUID())
                        .build();
                ledgerEntryRepository.save(initialEntry);
            }

            return persisted;
        });

        return mapToResponse(saved);
    }

    @Override
    public WalletResponse getWallet(UUID walletId) {
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(walletId));
        return mapToResponse(wallet);
    }

    @Override
    public WalletResponse topUp(WalletTopUpRequest request) {
        String lockKey = DistributedLockService.WALLET_LOCK_PREFIX + request.walletId();

        // 1. Acquire Distributed Redlock FIRST
        return distributedLockService.executeWithLock(lockKey, () -> {
            // 2. Execute DB Transaction within the distributed lock
            TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
            return txTemplate.execute(status -> {
                Wallet wallet = walletRepository.findById(request.walletId())
                        .orElseThrow(() -> new WalletNotFoundException(request.walletId()));

                if (wallet.getStatus() != WalletStatus.ACTIVE) {
                    throw new PayPulseException("WALLET_INACTIVE", "Wallet [" + wallet.getId() + "] is not active");
                }

                if (wallet.getCurrency() != request.currency()) {
                    throw new PayPulseException("CURRENCY_MISMATCH",
                            String.format("Wallet currency is %s, but request currency is %s",
                                    wallet.getCurrency(), request.currency()));
                }

                wallet.credit(request.amount());
                Wallet updated = walletRepository.save(wallet);

                UUID txId = UUID.randomUUID();
                LedgerEntry entry = LedgerEntry.builder()
                        .transactionId(txId)
                        .wallet(updated)
                        .entryType(LedgerEntryType.CREDIT)
                        .amount(request.amount())
                        .balanceAfter(updated.getBalance())
                        .description("Wallet top-up")
                        .referenceId(request.referenceId() != null ? request.referenceId() : txId.toString())
                        .build();
                ledgerEntryRepository.save(entry);

                log.info("Wallet [{}] successfully credited with {}. New balance: {}",
                        wallet.getId(), request.amount(), updated.getBalance());

                return mapToResponse(updated);
            });
        });
    }

    @Override
    public WalletTransferResponse transfer(WalletTransferRequest request) {
        log.info("Processing transfer of {} {} from wallet [{}] to wallet [{}]",
                request.amount(), request.currency(), request.sourceWalletId(), request.targetWalletId());

        if (request.sourceWalletId().equals(request.targetWalletId())) {
            throw new PayPulseException("INVALID_TRANSFER", "Source and target wallet IDs must be distinct");
        }

        // 1. Acquire Dual Distributed Locks with lexicographical ordering to eliminate deadlocks
        return distributedLockService.executeWithDualWalletLocks(
                request.sourceWalletId(),
                request.targetWalletId(),
                () -> {
                    // 2. Execute Double-Entry DB Transaction within the held distributed locks
                    TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
                    return txTemplate.execute(status -> {
                        Wallet source = walletRepository.findById(request.sourceWalletId())
                                .orElseThrow(() -> new WalletNotFoundException(request.sourceWalletId()));

                        Wallet target = walletRepository.findById(request.targetWalletId())
                                .orElseThrow(() -> new WalletNotFoundException(request.targetWalletId()));

                        validateWalletActive(source);
                        validateWalletActive(target);

                        if (source.getCurrency() != request.currency() || target.getCurrency() != request.currency()) {
                            throw new PayPulseException("CURRENCY_MISMATCH", "Cross-currency transfers are not permitted");
                        }

                        // Apply Double-Entry Balance Mutations
                        source.debit(request.amount());
                        target.credit(request.amount());

                        Wallet updatedSource = walletRepository.save(source);
                        Wallet updatedTarget = walletRepository.save(target);

                        UUID transactionId = UUID.randomUUID();
                        String refId = request.referenceId() != null ? request.referenceId() : transactionId.toString();

                        // Balanced Double-Entry Ledgers: 1 DEBIT + 1 CREDIT
                        LedgerEntry debitEntry = LedgerEntry.builder()
                                .transactionId(transactionId)
                                .wallet(updatedSource)
                                .entryType(LedgerEntryType.DEBIT)
                                .amount(request.amount())
                                .balanceAfter(updatedSource.getBalance())
                                .description(request.description() != null ? request.description() : "P2P Transfer Out")
                                .referenceId(refId)
                                .build();

                        LedgerEntry creditEntry = LedgerEntry.builder()
                                .transactionId(transactionId)
                                .wallet(updatedTarget)
                                .entryType(LedgerEntryType.CREDIT)
                                .amount(request.amount())
                                .balanceAfter(updatedTarget.getBalance())
                                .description(request.description() != null ? request.description() : "P2P Transfer In")
                                .referenceId(refId)
                                .build();

                        ledgerEntryRepository.save(debitEntry);
                        ledgerEntryRepository.save(creditEntry);

                        log.info("Transfer successful! TxId: [{}]. Source balance: {}, Target balance: {}",
                                transactionId, updatedSource.getBalance(), updatedTarget.getBalance());

                        return new WalletTransferResponse(
                                transactionId,
                                updatedSource.getId(),
                                updatedTarget.getId(),
                                request.amount(),
                                request.currency(),
                                updatedSource.getBalance(),
                                updatedTarget.getBalance(),
                                PaymentStatus.COMPLETED,
                                refId,
                                Instant.now()
                        );
                    });
                }
        );
    }

    @Override
    public List<LedgerEntryResponse> getLedgerEntries(UUID walletId) {
        if (!walletRepository.existsById(walletId)) {
            throw new WalletNotFoundException(walletId);
        }

        return ledgerEntryRepository.findByWalletIdOrderByCreatedAtDesc(walletId)
                .stream()
                .map(this::mapToLedgerResponse)
                .toList();
    }

    @Override
    public WalletResponse debit(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId) {
        String lockKey = DistributedLockService.WALLET_LOCK_PREFIX + walletId;
        return distributedLockService.executeWithLock(lockKey, () -> {
            TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
            return txTemplate.execute(status -> {
                Wallet wallet = walletRepository.findById(walletId)
                        .orElseThrow(() -> new WalletNotFoundException(walletId));

                validateWalletActive(wallet);
                wallet.debit(amount);
                Wallet updated = walletRepository.save(wallet);

                LedgerEntry debitEntry = LedgerEntry.builder()
                        .transactionId(transactionId)
                        .wallet(updated)
                        .entryType(LedgerEntryType.DEBIT)
                        .amount(amount)
                        .balanceAfter(updated.getBalance())
                        .description(description)
                        .referenceId(referenceId)
                        .build();
                ledgerEntryRepository.save(debitEntry);

                return mapToResponse(updated);
            });
        });
    }

    @Override
    public WalletResponse credit(UUID walletId, BigDecimal amount, UUID transactionId, String description, String referenceId) {
        String lockKey = DistributedLockService.WALLET_LOCK_PREFIX + walletId;
        return distributedLockService.executeWithLock(lockKey, () -> {
            TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
            return txTemplate.execute(status -> {
                Wallet wallet = walletRepository.findById(walletId)
                        .orElseThrow(() -> new WalletNotFoundException(walletId));

                validateWalletActive(wallet);
                wallet.credit(amount);
                Wallet updated = walletRepository.save(wallet);

                LedgerEntry creditEntry = LedgerEntry.builder()
                        .transactionId(transactionId)
                        .wallet(updated)
                        .entryType(LedgerEntryType.CREDIT)
                        .amount(amount)
                        .balanceAfter(updated.getBalance())
                        .description(description)
                        .referenceId(referenceId)
                        .build();
                ledgerEntryRepository.save(creditEntry);

                return mapToResponse(updated);
            });
        });
    }

    private void validateWalletActive(Wallet wallet) {
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new PayPulseException("WALLET_INACTIVE", "Wallet [" + wallet.getId() + "] is in status " + wallet.getStatus());
        }
    }

    private WalletResponse mapToResponse(Wallet wallet) {
        return new WalletResponse(
                wallet.getId(),
                wallet.getUserId(),
                wallet.getBalance(),
                wallet.getCurrency(),
                wallet.getStatus(),
                wallet.getCreatedAt(),
                wallet.getUpdatedAt()
        );
    }

    private LedgerEntryResponse mapToLedgerResponse(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getTransactionId(),
                entry.getWallet().getId(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getDescription(),
                entry.getReferenceId(),
                entry.getCreatedAt()
        );
    }
}

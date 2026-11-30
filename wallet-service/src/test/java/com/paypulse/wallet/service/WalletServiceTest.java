package com.paypulse.wallet.service;

import com.paypulse.common.dto.WalletResponse;
import com.paypulse.common.dto.WalletTopUpRequest;
import com.paypulse.common.dto.WalletTransferRequest;
import com.paypulse.common.dto.WalletTransferResponse;
import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.enums.WalletStatus;
import com.paypulse.common.exception.InsufficientBalanceException;
import com.paypulse.wallet.dto.CreateWalletRequest;
import com.paypulse.wallet.entity.Wallet;
import com.paypulse.wallet.repository.LedgerEntryRepository;
import com.paypulse.wallet.repository.WalletRepository;
import com.paypulse.wallet.service.impl.WalletServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private DistributedLockService distributedLockService;

    @Mock
    private PlatformTransactionManager transactionManager;

    private WalletService walletService;

    @BeforeEach
    void setUp() {
        walletService = new WalletServiceImpl(walletRepository, ledgerEntryRepository, distributedLockService, transactionManager);
        
        // Mock PlatformTransactionManager to immediately execute callbacks
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        lenient().doNothing().when(transactionManager).commit(any(TransactionStatus.class));
    }

    @Test
    void testCreateWallet_Success() {
        UUID userId = UUID.randomUUID();
        CreateWalletRequest request = new CreateWalletRequest(userId, Currency.USD, new BigDecimal("100.00"));

        Wallet savedWallet = Wallet.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .balance(new BigDecimal("100.00"))
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        when(walletRepository.save(any(Wallet.class))).thenReturn(savedWallet);

        WalletResponse response = walletService.createWallet(request);

        assertThat(response).isNotNull();
        assertThat(response.balance()).isEqualByComparingTo("100.00");
        assertThat(response.currency()).isEqualTo(Currency.USD);
        verify(walletRepository).save(any(Wallet.class));
        verify(ledgerEntryRepository).save(any());
    }

    @Test
    void testTopUp_Success() {
        UUID walletId = UUID.randomUUID();
        WalletTopUpRequest request = new WalletTopUpRequest(walletId, new BigDecimal("50.00"), Currency.USD, "TOPUP-1");

        Wallet wallet = Wallet.builder()
                .id(walletId)
                .userId(UUID.randomUUID())
                .balance(new BigDecimal("100.00"))
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        when(distributedLockService.executeWithLock(eq(DistributedLockService.WALLET_LOCK_PREFIX + walletId), any()))
                .thenAnswer(invocation -> {
                    Supplier<?> task = invocation.getArgument(1);
                    return task.get();
                });

        when(walletRepository.findById(walletId)).thenReturn(Optional.of(wallet));
        when(walletRepository.save(any(Wallet.class))).thenReturn(wallet);

        WalletResponse response = walletService.topUp(request);

        assertThat(response.balance()).isEqualByComparingTo("150.00");
        verify(ledgerEntryRepository).save(any());
    }

    @Test
    void testTransfer_Success() {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        Wallet source = Wallet.builder()
                .id(sourceId)
                .userId(UUID.randomUUID())
                .balance(new BigDecimal("200.00"))
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .build();

        Wallet target = Wallet.builder()
                .id(targetId)
                .userId(UUID.randomUUID())
                .balance(new BigDecimal("50.00"))
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .build();

        when(distributedLockService.executeWithDualWalletLocks(eq(sourceId), eq(targetId), any()))
                .thenAnswer(invocation -> {
                    Supplier<?> task = invocation.getArgument(2);
                    return task.get();
                });

        when(walletRepository.findById(sourceId)).thenReturn(Optional.of(source));
        when(walletRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(walletRepository.save(source)).thenReturn(source);
        when(walletRepository.save(target)).thenReturn(target);

        WalletTransferRequest request = new WalletTransferRequest(
                sourceId, targetId, new BigDecimal("75.00"), Currency.USD, "Payment", "REF-100"
        );

        WalletTransferResponse response = walletService.transfer(request);

        assertThat(response.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(response.sourceBalanceAfter()).isEqualByComparingTo("125.00");
        assertThat(response.targetBalanceAfter()).isEqualByComparingTo("125.00");
        // Verify balanced double-entry: 2 ledger records created (1 debit, 1 credit)
        verify(ledgerEntryRepository, times(2)).save(any());
    }

    @Test
    void testTransfer_InsufficientBalance_ThrowsException() {
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        Wallet source = Wallet.builder()
                .id(sourceId)
                .userId(UUID.randomUUID())
                .balance(new BigDecimal("20.00"))
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .build();

        Wallet target = Wallet.builder()
                .id(targetId)
                .userId(UUID.randomUUID())
                .balance(new BigDecimal("50.00"))
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .build();

        when(distributedLockService.executeWithDualWalletLocks(eq(sourceId), eq(targetId), any()))
                .thenAnswer(invocation -> {
                    Supplier<?> task = invocation.getArgument(2);
                    return task.get();
                });

        when(walletRepository.findById(sourceId)).thenReturn(Optional.of(source));
        when(walletRepository.findById(targetId)).thenReturn(Optional.of(target));

        WalletTransferRequest request = new WalletTransferRequest(
                sourceId, targetId, new BigDecimal("50.00"), Currency.USD, "Payment", "REF-101"
        );

        assertThatThrownBy(() -> walletService.transfer(request))
                .isInstanceOf(InsufficientBalanceException.class);

        verify(ledgerEntryRepository, never()).save(any());
    }
}

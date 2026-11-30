package com.paypulse.wallet.service;

import com.paypulse.common.dto.WalletTransferRequest;
import com.paypulse.common.dto.WalletTransferResponse;
import com.paypulse.common.enums.Currency;
import com.paypulse.common.enums.PaymentStatus;
import com.paypulse.common.enums.WalletStatus;
import com.paypulse.common.exception.InsufficientBalanceException;
import com.paypulse.wallet.entity.Wallet;
import com.paypulse.wallet.repository.LedgerEntryRepository;
import com.paypulse.wallet.repository.WalletRepository;
import com.paypulse.wallet.service.impl.WalletServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * High-concurrency stress test verifying that concurrent multi-threaded transfer attempts
 * against the same wallet balance produce ZERO race conditions, ZERO lost updates,
 * and ZERO negative balances (Double-Spending Prevention).
 */
@ExtendWith(MockitoExtension.class)
class WalletConcurrencyStressTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private DistributedLockService distributedLockService;

    @Mock
    private PlatformTransactionManager transactionManager;

    private WalletService walletService;

    // Concurrent lock registry simulating Redisson distributed locks in a local thread pool
    private final ConcurrentMap<String, ReentrantLock> simulatedLockRegistry = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        walletService = new WalletServiceImpl(walletRepository, ledgerEntryRepository, distributedLockService, transactionManager);

        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        lenient().doNothing().when(transactionManager).commit(any());

        // Simulate exact Redlock mutual exclusion with lexicographical ordering
        lenient().when(distributedLockService.executeWithDualWalletLocks(any(UUID.class), any(UUID.class), any()))
                .thenAnswer(invocation -> {
                    UUID idA = invocation.getArgument(0);
                    UUID idB = invocation.getArgument(1);
                    Supplier<?> task = invocation.getArgument(2);

                    String keyA = "lock:wallet:" + idA;
                    String keyB = "lock:wallet:" + idB;

                    boolean aFirst = keyA.compareTo(keyB) < 0;
                    String firstKey = aFirst ? keyA : keyB;
                    String secondKey = aFirst ? keyB : keyA;

                    ReentrantLock lock1 = simulatedLockRegistry.computeIfAbsent(firstKey, k -> new ReentrantLock(true));
                    ReentrantLock lock2 = simulatedLockRegistry.computeIfAbsent(secondKey, k -> new ReentrantLock(true));

                    lock1.lock();
                    try {
                        lock2.lock();
                        try {
                            return task.get();
                        } finally {
                            lock2.unlock();
                        }
                    } finally {
                        lock1.unlock();
                    }
                });
    }

    @Test
    @DisplayName("20 Concurrent Threads: Over-spending attack results in exact balance and zero double-spending")
    void test20ConcurrentThreadsOverSpendingAttack() throws Exception {
        UUID sourceWalletId = UUID.randomUUID();
        UUID targetWalletId = UUID.randomUUID();

        // Source Wallet starts with exactly $100.00
        BigDecimal initialBalance = new BigDecimal("100.00");
        Wallet sourceWallet = Wallet.builder()
                .id(sourceWalletId)
                .userId(UUID.randomUUID())
                .balance(initialBalance)
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .build();

        // Target Wallet starts with $0.00
        Wallet targetWallet = Wallet.builder()
                .id(targetWalletId)
                .userId(UUID.randomUUID())
                .balance(BigDecimal.ZERO)
                .currency(Currency.USD)
                .status(WalletStatus.ACTIVE)
                .build();

        when(walletRepository.findById(sourceWalletId)).thenReturn(Optional.of(sourceWallet));
        when(walletRepository.findById(targetWalletId)).thenReturn(Optional.of(targetWallet));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(i -> i.getArgument(0));

        int numberOfThreads = 20;
        BigDecimal transferAmountPerThread = new BigDecimal("10.00");
        // Total attempted spend across 20 threads = $200.00, but only $100.00 is available!

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch readyLatch = new CountDownLatch(numberOfThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numberOfThreads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        List<Exception> observedExceptions = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < numberOfThreads; i++) {
            final int index = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    // All 20 threads wait here until startLatch is released, then fire concurrently!
                    startLatch.await();

                    WalletTransferRequest request = new WalletTransferRequest(
                            sourceWalletId,
                            targetWalletId,
                            transferAmountPerThread,
                            Currency.USD,
                            "Concurrent Thread Transfer #" + index,
                            "STRESS-" + index
                    );

                    WalletTransferResponse response = walletService.transfer(request);
                    if (response.status() == PaymentStatus.COMPLETED) {
                        successCount.incrementAndGet();
                    }
                } catch (InsufficientBalanceException e) {
                    failureCount.incrementAndGet();
                } catch (Exception e) {
                    observedExceptions.add(e);
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // Wait until all 20 threads are primed and ready
        readyLatch.await(5, TimeUnit.SECONDS);
        // Release the trigger — all 20 threads hit simultaneously!
        startLatch.countDown();

        // Await completion of all threads
        boolean finished = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(finished).isTrue();
        assertThat(observedExceptions).isEmpty();

        // Mathematical FinTech invariants verification:
        // 1. Exactly 10 transfers must succeed ($10 * 10 = $100)
        assertThat(successCount.get()).isEqualTo(10);
        // 2. Exactly 10 transfers must be cleanly rejected due to insufficient funds
        assertThat(failureCount.get()).isEqualTo(10);
        // 3. Source wallet balance must be EXACTLY $0.00 (Never negative!)
        assertThat(sourceWallet.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        // 4. Target wallet balance must be EXACTLY $100.00
        assertThat(targetWallet.getBalance()).isEqualByComparingTo(new BigDecimal("100.00"));
        // 5. Total double-entry ledger entries created = 10 debits + 10 credits = 20 entries
        verify(ledgerEntryRepository, times(20)).save(any());
    }

    @Test
    @DisplayName("Bidirectional Concurrent Transfers: Zero Deadlocks with Lexicographical Lock Ordering")
    void testBidirectionalConcurrentTransfers_ZeroDeadlocks() throws Exception {
        UUID walletA = UUID.randomUUID();
        UUID walletB = UUID.randomUUID();

        Wallet a = Wallet.builder().id(walletA).userId(UUID.randomUUID()).balance(new BigDecimal("500.00")).currency(Currency.USD).status(WalletStatus.ACTIVE).build();
        Wallet b = Wallet.builder().id(walletB).userId(UUID.randomUUID()).balance(new BigDecimal("500.00")).currency(Currency.USD).status(WalletStatus.ACTIVE).build();

        when(walletRepository.findById(walletA)).thenReturn(Optional.of(a));
        when(walletRepository.findById(walletB)).thenReturn(Optional.of(b));
        when(walletRepository.save(any(Wallet.class))).thenAnswer(i -> i.getArgument(0));

        int threads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);
        AtomicInteger completedCount = new AtomicInteger(0);

        for (int i = 0; i < threads; i++) {
            final boolean forward = (i % 2 == 0); // 10 threads A -> B, 10 threads B -> A
            executor.submit(() -> {
                try {
                    startLatch.await();
                    WalletTransferRequest req = forward
                            ? new WalletTransferRequest(walletA, walletB, BigDecimal.ONE, Currency.USD, "A to B", "BI-" + UUID.randomUUID())
                            : new WalletTransferRequest(walletB, walletA, BigDecimal.ONE, Currency.USD, "B to A", "BI-" + UUID.randomUUID());

                    walletService.transfer(req);
                    completedCount.incrementAndGet();
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        // All 20 bidirectional transfers must complete with ZERO deadlocks
        assertThat(completedCount.get()).isEqualTo(20);
        // Total balance between A and B remains conserved at $1000.00
        assertThat(a.getBalance().add(b.getBalance())).isEqualByComparingTo(new BigDecimal("1000.00"));
    }
}

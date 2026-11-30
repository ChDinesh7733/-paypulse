package com.paypulse.wallet.service;

import com.paypulse.common.exception.DistributedLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Enterprise distributed lock coordinator using Redisson.
 * Implements strict lexicographical lock ordering to prevent distributed deadlocks
 * during concurrent multi-wallet settlement transactions.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DistributedLockService {

    private final RedissonClient redissonClient;

    @Value("${paypulse.lock.wait-time-seconds:3}")
    private long defaultWaitTimeSeconds;

    @Value("${paypulse.lock.lease-time-seconds:10}")
    private long defaultLeaseTimeSeconds;

    public static final String WALLET_LOCK_PREFIX = "wallet:lock:";

    /**
     * Executes an operation protected by a single distributed Fair Lock (FIFO queued).
     */
    public <T> T executeWithLock(String lockKey, Supplier<T> task) {
        RLock lock = redissonClient.getFairLock(lockKey);
        boolean acquired = false;
        try {
            log.debug("Attempting to acquire distributed fair lock for key [{}]", lockKey);
            acquired = lock.tryLock(defaultWaitTimeSeconds, defaultLeaseTimeSeconds, TimeUnit.SECONDS);
            if (!acquired) {
                log.warn("Failed to acquire distributed fair lock for key [{}] within {}s", lockKey, defaultWaitTimeSeconds);
                throw new DistributedLockException(lockKey);
            }
            log.debug("Acquired distributed fair lock for key [{}]", lockKey);
            return task.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DistributedLockException(lockKey, e);
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
                log.debug("Released distributed fair lock for key [{}]", lockKey);
            }
        }
    }

    /**
     * Executes an operation protected by two distributed fair wallet locks with
     * strict lexicographical lock ordering to avoid distributed AB-BA deadlocks.
     */
    public <T> T executeWithDualWalletLocks(UUID walletIdA, UUID walletIdB, Supplier<T> task) {
        if (walletIdA.equals(walletIdB)) {
            return executeWithLock(WALLET_LOCK_PREFIX + walletIdA, task);
        }

        String keyA = WALLET_LOCK_PREFIX + walletIdA;
        String keyB = WALLET_LOCK_PREFIX + walletIdB;

        // Lexicographical ordering: guarantees identical acquisition order across all threads
        boolean aIsFirst = keyA.compareTo(keyB) < 0;
        String firstKey = aIsFirst ? keyA : keyB;
        String secondKey = aIsFirst ? keyB : keyA;

        RLock firstLock = redissonClient.getFairLock(firstKey);
        RLock secondLock = redissonClient.getFairLock(secondKey);

        boolean firstAcquired = false;
        boolean secondAcquired = false;

        try {
            log.debug("Acquiring dual locks in order: [{}] then [{}]", firstKey, secondKey);
            firstAcquired = firstLock.tryLock(defaultWaitTimeSeconds, defaultLeaseTimeSeconds, TimeUnit.SECONDS);
            if (!firstAcquired) {
                throw new DistributedLockException(firstKey);
            }

            secondAcquired = secondLock.tryLock(defaultWaitTimeSeconds, defaultLeaseTimeSeconds, TimeUnit.SECONDS);
            if (!secondAcquired) {
                throw new DistributedLockException(secondKey);
            }

            log.debug("Successfully acquired both locks [{}] and [{}]", firstKey, secondKey);
            return task.get();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DistributedLockException(firstKey + " / " + secondKey, e);
        } finally {
            // Release in reverse acquisition order
            if (secondAcquired && secondLock.isHeldByCurrentThread()) {
                secondLock.unlock();
                log.debug("Released lock [{}]", secondKey);
            }
            if (firstAcquired && firstLock.isHeldByCurrentThread()) {
                firstLock.unlock();
                log.debug("Released lock [{}]", firstKey);
            }
        }
    }
}

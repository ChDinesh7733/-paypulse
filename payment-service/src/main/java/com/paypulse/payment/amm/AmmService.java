package com.paypulse.payment.amm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class AmmService {

    private static final Logger log = LoggerFactory.getLogger(AmmService.class);

    private final Map<String, AmmLiquidityPoolRecord> poolStore = new ConcurrentHashMap<>();
    private final List<AmmSwapResult> swapHistory = new CopyOnWriteArrayList<>();

    public AmmService() {
        seedInitialPools();
    }

    public synchronized void seedInitialPools() {
        poolStore.clear();
        swapHistory.clear();
        Instant now = Instant.now();

        // Pool 1: USD / EUR Institutional Liquidity Pool
        // Reserve X: $10,000,000.00 USD, Reserve Y: €9,200,000.00 EUR (Spot ~0.920000 EUR/USD)
        BigDecimal usd1 = new BigDecimal("10000000.00");
        BigDecimal eur1 = new BigDecimal("9200000.00");
        BigDecimal k1 = usd1.multiply(eur1);
        BigDecimal lp1 = sqrt(k1);

        AmmLiquidityPoolRecord p1 = new AmmLiquidityPoolRecord(
            AmmPoolType.USD_EUR.getPoolId(), "USD", "EUR",
            usd1, eur1, k1, lp1,
            new BigDecimal("0.0030"), new BigDecimal("0.0030"),
            new BigDecimal("4580000.00"), new BigDecimal("13740.00"),
            now.minusSeconds(86400), now
        );
        poolStore.put(p1.poolId(), p1);

        // Pool 2: USD / INR Cross-Border Corridor
        // Reserve X: $2,000,000.00 USD, Reserve Y: ₹174,000,000.00 INR (Spot ~87.000000 INR/USD)
        BigDecimal usd2 = new BigDecimal("2000000.00");
        BigDecimal inr2 = new BigDecimal("174000000.00");
        BigDecimal k2 = usd2.multiply(inr2);
        BigDecimal lp2 = sqrt(k2);

        AmmLiquidityPoolRecord p2 = new AmmLiquidityPoolRecord(
            AmmPoolType.USD_INR.getPoolId(), "USD", "INR",
            usd2, inr2, k2, lp2,
            new BigDecimal("0.0030"), new BigDecimal("0.0030"),
            new BigDecimal("8920000.00"), new BigDecimal("26760.00"),
            now.minusSeconds(86400), now
        );
        poolStore.put(p2.poolId(), p2);

        // Pool 3: USD / USDC 1:1 Stableswap Peg Pool
        // Reserve X: $5,000,000.00 USD, Reserve Y: $5,000,000.00 USDC (Spot 1.000000)
        BigDecimal usd3 = new BigDecimal("5000000.00");
        BigDecimal usdc3 = new BigDecimal("5000000.00");
        BigDecimal k3 = usd3.multiply(usdc3);
        BigDecimal lp3 = sqrt(k3);

        AmmLiquidityPoolRecord p3 = new AmmLiquidityPoolRecord(
            AmmPoolType.USD_USDC.getPoolId(), "USD", "USDC",
            usd3, usdc3, k3, lp3,
            new BigDecimal("0.0005"), new BigDecimal("0.0005"), // 5 bps stableswap
            new BigDecimal("12450000.00"), new BigDecimal("6225.00"),
            now.minusSeconds(86400), now
        );
        poolStore.put(p3.poolId(), p3);

        log.info("Seeded 3 baseline AMM liquidity pools (USD/EUR, USD/INR, USD/USDC)");
    }

    public List<AmmLiquidityPoolRecord> getAllPools() {
        return new ArrayList<>(poolStore.values());
    }

    public Optional<AmmLiquidityPoolRecord> getPoolById(String poolId) {
        return Optional.ofNullable(poolStore.get(poolId));
    }

    public List<AmmSwapResult> getSwapHistory() {
        return new ArrayList<>(swapHistory);
    }

    /**
     * Executes an atomic constant product AMM token swap under (x + dx)*(y - dy) = k.
     * Enforces MEV deadline expiration checks and dynamic slippage tolerance.
     */
    public synchronized AmmSwapResult executeSwap(AmmSwapRequest request) {
        // 1. MEV Protection: Deadline Timestamp Verification
        long nowMs = System.currentTimeMillis();
        if (request.deadlineEpochMs() > 0 && nowMs > request.deadlineEpochMs()) {
            throw new IllegalStateException("MEV Protection: Transaction expired before execution deadline (" + (nowMs - request.deadlineEpochMs()) + "ms stale)");
        }

        AmmLiquidityPoolRecord pool = poolStore.get(request.poolId());
        if (pool == null) {
            throw new NoSuchElementException("Liquidity pool not found: " + request.poolId());
        }

        boolean isXtoY = request.inputCurrency().equalsIgnoreCase(pool.tokenX());
        BigDecimal reserveIn = isXtoY ? pool.reserveX() : pool.reserveY();
        BigDecimal reserveOut = isXtoY ? pool.reserveY() : pool.reserveX();

        BigDecimal amountIn = request.amountIn().setScale(6, RoundingMode.HALF_UP);
        if (amountIn.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Swap input amount must be positive");
        }

        // Spot price before swap
        BigDecimal spotPriceBefore = reserveOut.divide(reserveIn, 8, RoundingMode.HALF_UP);

        // 2. Dynamic Fee Calculation (Base fee + volatility / size markup)
        BigDecimal inputRatio = amountIn.divide(reserveIn, 6, RoundingMode.HALF_UP);
        BigDecimal dynamicFeeRate = pool.baseFeeRate().add(inputRatio.multiply(new BigDecimal("0.05")));
        if (dynamicFeeRate.compareTo(new BigDecimal("0.0100")) > 0) {
            dynamicFeeRate = new BigDecimal("0.0100"); // Cap at 1.00%
        }

        BigDecimal feePaid = amountIn.multiply(dynamicFeeRate).setScale(6, RoundingMode.HALF_UP);
        BigDecimal effectiveIn = amountIn.subtract(feePaid);

        // 3. Constant Product Output Formula:
        // dy = (reserveOut * effectiveIn) / (reserveIn + effectiveIn)
        BigDecimal numerator = reserveOut.multiply(effectiveIn);
        BigDecimal denominator = reserveIn.add(effectiveIn);
        BigDecimal amountOut = numerator.divide(denominator, 6, RoundingMode.HALF_DOWN);

        // 4. Slippage Tolerance Verification
        if (request.minAmountOut() != null && amountOut.compareTo(request.minAmountOut()) < 0) {
            throw new IllegalStateException("Slippage limit exceeded: Expected minimum " + request.minAmountOut() + " but execution yielded " + amountOut);
        }

        // 5. Execution Metrics
        BigDecimal executionPrice = amountOut.divide(amountIn, 8, RoundingMode.HALF_UP);
        BigDecimal priceImpactPct = spotPriceBefore.subtract(executionPrice)
            .abs()
            .divide(spotPriceBefore, 6, RoundingMode.HALF_UP)
            .multiply(new BigDecimal("100"))
            .setScale(4, RoundingMode.HALF_UP);

        BigDecimal slippagePct = BigDecimal.ZERO;
        if (request.minAmountOut() != null && request.minAmountOut().compareTo(BigDecimal.ZERO) > 0) {
            slippagePct = amountOut.subtract(request.minAmountOut())
                .divide(request.minAmountOut(), 6, RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"))
                .setScale(4, RoundingMode.HALF_UP);
        }

        // 6. Update Pool Reserves (Fee remains in the pool, increasing k)
        BigDecimal newReserveIn = reserveIn.add(amountIn);
        BigDecimal newReserveOut = reserveOut.subtract(amountOut);
        BigDecimal newReserveX = isXtoY ? newReserveIn : newReserveOut;
        BigDecimal newReserveY = isXtoY ? newReserveOut : newReserveIn;
        BigDecimal newK = newReserveX.multiply(newReserveY);

        AmmLiquidityPoolRecord updatedPool = new AmmLiquidityPoolRecord(
            pool.poolId(), pool.tokenX(), pool.tokenY(),
            newReserveX, newReserveY, newK, pool.totalLpTokens(),
            pool.baseFeeRate(), dynamicFeeRate,
            pool.totalVolume24h().add(amountIn),
            pool.totalFeesCollected24h().add(feePaid),
            pool.createdAt(), Instant.now()
        );
        poolStore.put(pool.poolId(), updatedPool);

        String swapId = "SWAP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        AmmSwapResult result = new AmmSwapResult(
            swapId, pool.poolId(), request.inputCurrency(), request.outputCurrency(),
            amountIn, amountOut, feePaid, executionPrice, priceImpactPct, slippagePct,
            pool.reserveX(), pool.reserveY(), newReserveX, newReserveY, newK, Instant.now()
        );

        swapHistory.add(0, result);
        log.info("AMM Swap Executed: [Swap: {} | Pool: {} | In: {} {} | Out: {} {} | Impact: {}% | Price: {}]",
            swapId, pool.poolId(), amountIn, request.inputCurrency(), amountOut, request.outputCurrency(), priceImpactPct, executionPrice);

        return result;
    }

    /**
     * Adds liquidity to pool and mints pro-rata LP shares under Uniswap v2 invariant.
     */
    public synchronized AmmAddLiquidityResult addLiquidity(AmmAddLiquidityRequest request) {
        AmmLiquidityPoolRecord pool = poolStore.get(request.poolId());
        if (pool == null) {
            throw new NoSuchElementException("Liquidity pool not found: " + request.poolId());
        }

        BigDecimal amtX = request.amountX().setScale(6, RoundingMode.HALF_UP);
        BigDecimal amtY = request.amountY().setScale(6, RoundingMode.HALF_UP);

        BigDecimal currentLp = pool.totalLpTokens();
        BigDecimal lpMinted;

        if (currentLp.compareTo(BigDecimal.ZERO) == 0) {
            lpMinted = sqrt(amtX.multiply(amtY));
        } else {
            // Pro-rata: lpMinted = min( (amtX * currentLp) / reserveX, (amtY * currentLp) / reserveY )
            BigDecimal lpFromX = amtX.multiply(currentLp).divide(pool.reserveX(), 6, RoundingMode.HALF_DOWN);
            BigDecimal lpFromY = amtY.multiply(currentLp).divide(pool.reserveY(), 6, RoundingMode.HALF_DOWN);
            lpMinted = lpFromX.min(lpFromY);
        }

        BigDecimal newReserveX = pool.reserveX().add(amtX);
        BigDecimal newReserveY = pool.reserveY().add(amtY);
        BigDecimal newTotalLp = currentLp.add(lpMinted);
        BigDecimal newK = newReserveX.multiply(newReserveY);

        BigDecimal sharePct = lpMinted.divide(newTotalLp, 6, RoundingMode.HALF_UP).multiply(new BigDecimal("100")).setScale(4, RoundingMode.HALF_UP);

        AmmLiquidityPoolRecord updatedPool = new AmmLiquidityPoolRecord(
            pool.poolId(), pool.tokenX(), pool.tokenY(),
            newReserveX, newReserveY, newK, newTotalLp,
            pool.baseFeeRate(), pool.dynamicFeeRate(),
            pool.totalVolume24h(), pool.totalFeesCollected24h(),
            pool.createdAt(), Instant.now()
        );
        poolStore.put(pool.poolId(), updatedPool);

        log.info("Liquidity Deposited: [Pool: {} | +X: {} | +Y: {} | Minted LP: {} | Share: {}%]",
            pool.poolId(), amtX, amtY, lpMinted, sharePct);

        return new AmmAddLiquidityResult(pool.poolId(), amtX, amtY, lpMinted, newTotalLp, sharePct);
    }

    /**
     * Burns LP tokens and withdraws pro-rata reserves from pool.
     */
    public synchronized AmmRemoveLiquidityResult removeLiquidity(AmmRemoveLiquidityRequest request) {
        AmmLiquidityPoolRecord pool = poolStore.get(request.poolId());
        if (pool == null) {
            throw new NoSuchElementException("Liquidity pool not found: " + request.poolId());
        }

        BigDecimal lpBurn = request.lpTokensToBurn().setScale(6, RoundingMode.HALF_UP);
        if (lpBurn.compareTo(pool.totalLpTokens()) > 0) {
            throw new IllegalArgumentException("Cannot burn more LP tokens than total supply");
        }

        // amtX = (lpBurn * reserveX) / totalLp
        // amtY = (lpBurn * reserveY) / totalLp
        BigDecimal amtX = lpBurn.multiply(pool.reserveX()).divide(pool.totalLpTokens(), 6, RoundingMode.HALF_DOWN);
        BigDecimal amtY = lpBurn.multiply(pool.reserveY()).divide(pool.totalLpTokens(), 6, RoundingMode.HALF_DOWN);

        BigDecimal newReserveX = pool.reserveX().subtract(amtX);
        BigDecimal newReserveY = pool.reserveY().subtract(amtY);
        BigDecimal newTotalLp = pool.totalLpTokens().subtract(lpBurn);
        BigDecimal newK = newReserveX.multiply(newReserveY);

        AmmLiquidityPoolRecord updatedPool = new AmmLiquidityPoolRecord(
            pool.poolId(), pool.tokenX(), pool.tokenY(),
            newReserveX, newReserveY, newK, newTotalLp,
            pool.baseFeeRate(), pool.dynamicFeeRate(),
            pool.totalVolume24h(), pool.totalFeesCollected24h(),
            pool.createdAt(), Instant.now()
        );
        poolStore.put(pool.poolId(), updatedPool);

        log.info("Liquidity Withdrawn: [Pool: {} | -X: {} | -Y: {} | Burned LP: {}]",
            pool.poolId(), amtX, amtY, lpBurn);

        return new AmmRemoveLiquidityResult(pool.poolId(), amtX, amtY, lpBurn, newTotalLp);
    }

    /**
     * Calculates Impermanent Loss percentage given price change ratio r = P_new / P_initial:
     * IL = 2 * sqrt(r) / (1 + r) - 1
     */
    public BigDecimal calculateImpermanentLossPct(BigDecimal priceRatio) {
        if (priceRatio.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
        double r = priceRatio.doubleValue();
        double il = (2.0 * Math.sqrt(r)) / (1.0 + r) - 1.0;
        return BigDecimal.valueOf(il * 100.0).setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal sqrt(BigDecimal value) {
        return BigDecimal.valueOf(Math.sqrt(value.doubleValue())).setScale(6, RoundingMode.HALF_UP);
    }
}

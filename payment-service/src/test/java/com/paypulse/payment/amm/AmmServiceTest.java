package com.paypulse.payment.amm;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AmmServiceTest {

    private AmmService ammService;

    @BeforeEach
    void setUp() {
        ammService = new AmmService();
    }

    @Test
    @DisplayName("Test 1: Constant Product (x * y = k) Swap Execution and Fee Invariant")
    void testConstantProductSwapOutputAndInvariant() {
        AmmLiquidityPoolRecord poolBefore = ammService.getPoolById(AmmPoolType.USD_EUR.getPoolId()).orElseThrow();
        BigDecimal kBefore = poolBefore.constantProductK();

        long futureDeadline = System.currentTimeMillis() + 60000;
        AmmSwapRequest request = new AmmSwapRequest(
            poolBefore.poolId(), "USD", "EUR",
            new BigDecimal("100000.00"), // Swap $100k USD for EUR
            new BigDecimal("90000.00"),   // Slippage limit
            futureDeadline, "TRADER-001"
        );

        AmmSwapResult result = ammService.executeSwap(request);

        assertNotNull(result);
        assertEquals(new BigDecimal("100000.000000"), result.amountIn());
        assertTrue(result.amountOut().compareTo(new BigDecimal("90000.00")) >= 0);
        assertTrue(result.feePaid().compareTo(BigDecimal.ZERO) > 0);

        // Constant Product Invariant: Because fee stays in the pool, new K must be >= old K
        assertTrue(result.constantProductK().compareTo(kBefore) >= 0,
            "Constant product K must weakly increase due to trading fee retention in pool");

        // Reserve changes must equal input and output
        assertEquals(poolBefore.reserveX().add(result.amountIn()), result.poolReserveXAfter());
        assertEquals(poolBefore.reserveY().subtract(result.amountOut()), result.poolReserveYAfter());
    }

    @Test
    @DisplayName("Test 2: Slippage Tolerance Enforcement Success within Limit")
    void testSlippageProtectionSuccess() {
        long futureDeadline = System.currentTimeMillis() + 60000;
        AmmSwapRequest request = new AmmSwapRequest(
            AmmPoolType.USD_USDC.getPoolId(), "USD", "USDC",
            new BigDecimal("50000.00"),
            new BigDecimal("49000.00"), // 2% slippage tolerance
            futureDeadline, "TRADER-002"
        );

        AmmSwapResult result = ammService.executeSwap(request);
        assertNotNull(result);
        assertTrue(result.amountOut().compareTo(new BigDecimal("49000.00")) >= 0);
    }

    @Test
    @DisplayName("Test 3: Slippage Protection Breach Rejection (Reverts Trade)")
    void testSlippageProtectionBreachRejection() {
        long futureDeadline = System.currentTimeMillis() + 60000;
        AmmSwapRequest request = new AmmSwapRequest(
            AmmPoolType.USD_EUR.getPoolId(), "USD", "EUR",
            new BigDecimal("100000.00"),
            new BigDecimal("99000.00"), // Impossible high minimum output (market rate is ~0.92)
            futureDeadline, "TRADER-003"
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> ammService.executeSwap(request));
        assertTrue(ex.getMessage().contains("Slippage limit exceeded"));
    }

    @Test
    @DisplayName("Test 4: MEV Sandwich Attack Defense (Rejects Expired Block Deadline)")
    void testMevDeadlineExpirationRejection() {
        long expiredDeadline = System.currentTimeMillis() - 5000; // 5 seconds in the past
        AmmSwapRequest request = new AmmSwapRequest(
            AmmPoolType.USD_EUR.getPoolId(), "USD", "EUR",
            new BigDecimal("10000.00"),
            new BigDecimal("9000.00"),
            expiredDeadline, "TRADER-MEV-ATTACKER"
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> ammService.executeSwap(request));
        assertTrue(ex.getMessage().contains("MEV Protection: Transaction expired"));
    }

    @Test
    @DisplayName("Test 5: Pro-Rata Liquidity Minting (LP Tokens)")
    void testLiquidityMintingProRata() {
        AmmLiquidityPoolRecord pool = ammService.getPoolById(AmmPoolType.USD_EUR.getPoolId()).orElseThrow();
        BigDecimal lpBefore = pool.totalLpTokens();

        AmmAddLiquidityRequest request = new AmmAddLiquidityRequest(
            pool.poolId(),
            new BigDecimal("1000000.00"), // 10% of USD reserve
            new BigDecimal("920000.00"),   // 10% of EUR reserve
            "LP-PROVIDER-01"
        );

        AmmAddLiquidityResult result = ammService.addLiquidity(request);

        assertNotNull(result);
        assertTrue(result.lpTokensMinted().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(result.newTotalLpTokens().compareTo(lpBefore) > 0);
        assertTrue(result.shareOfPoolPct().compareTo(new BigDecimal("8.00")) >= 0);
    }

    @Test
    @DisplayName("Test 6: Pro-Rata Liquidity Burning and Withdrawal")
    void testLiquidityBurningProRata() {
        AmmLiquidityPoolRecord pool = ammService.getPoolById(AmmPoolType.USD_EUR.getPoolId()).orElseThrow();
        BigDecimal burnAmount = new BigDecimal("500000.00");

        AmmRemoveLiquidityRequest request = new AmmRemoveLiquidityRequest(
            pool.poolId(), burnAmount, "LP-PROVIDER-01"
        );

        AmmRemoveLiquidityResult result = ammService.removeLiquidity(request);

        assertNotNull(result);
        assertTrue(result.amountXReturned().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(result.amountYReturned().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(pool.totalLpTokens().subtract(burnAmount), result.remainingLpTokens());
    }

    @Test
    @DisplayName("Test 7: Impermanent Loss Mathematical Formula Verification")
    void testImpermanentLossCalculation() {
        // Price ratio 1.50x (+50% price change)
        BigDecimal il50 = ammService.calculateImpermanentLossPct(new BigDecimal("1.50"));
        // Analytical IL for 1.50 is approx -2.02%
        assertTrue(il50.compareTo(new BigDecimal("-2.50")) > 0 && il50.compareTo(new BigDecimal("-1.50")) < 0,
            "IL for 1.50 price ratio must be approx -2.02%");

        // Price ratio 2.00x (+100% price change)
        BigDecimal il100 = ammService.calculateImpermanentLossPct(new BigDecimal("2.00"));
        // Analytical IL for 2.00 is approx -5.72%
        assertTrue(il100.compareTo(new BigDecimal("-6.50")) > 0 && il100.compareTo(new BigDecimal("-5.00")) < 0,
            "IL for 2.00 price ratio must be approx -5.72%");

        // Price ratio 1.00x (no price change)
        BigDecimal il0 = ammService.calculateImpermanentLossPct(BigDecimal.ONE);
        assertTrue(il0.compareTo(BigDecimal.ZERO) == 0, "IL for 1.00 ratio must be exactly 0.00%");
    }
}

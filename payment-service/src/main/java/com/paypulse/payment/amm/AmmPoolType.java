package com.paypulse.payment.amm;

public enum AmmPoolType {
    USD_EUR("POOL-USD-EUR", "USD", "EUR", "US Dollar / Euro Institutional Liquidity Pool"),
    USD_INR("POOL-USD-INR", "USD", "INR", "US Dollar / Indian Rupee Cross-Border Corridor"),
    USD_USDC("POOL-USD-USDC", "USD", "USDC", "US Dollar / USD Coin 1:1 Peg Stableswap Pool"),
    EUR_GBP("POOL-EUR-GBP", "EUR", "GBP", "Euro / British Pound European Forex Corridor");

    private final String poolId;
    private final String tokenX;
    private final String tokenY;
    private final String description;

    AmmPoolType(String poolId, String tokenX, String tokenY, String description) {
        this.poolId = poolId;
        this.tokenX = tokenX;
        this.tokenY = tokenY;
        this.description = description;
    }

    public String getPoolId() {
        return poolId;
    }

    public String getTokenX() {
        return tokenX;
    }

    public String getTokenY() {
        return tokenY;
    }

    public String getDescription() {
        return description;
    }
}

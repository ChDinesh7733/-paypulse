package com.paypulse.payment.treasury.sweep;

public enum YieldInstrument {
    FED_ON_RRP(
        "Federal Reserve Overnight Reverse Repo (ON RRP)",
        "T+0 Overnight",
        530, // 5.30% annualized (basis points)
        "AAA Sovereign (100% US Treasury Collateralized)",
        true
    ),
    US_TBILL_4WEEK(
        "4-Week US Treasury Bills (Direct Treasury/Primary Dealer)",
        "4-Week Maturity",
        538, // 5.38% annualized
        "AAA Sovereign (Full Faith & Credit of US Govt)",
        false
    ),
    GOVT_MMF_TRIPARTY(
        "Institutional Govt Money Market Fund (Tri-Party Repo)",
        "Same-Day Instant Redemption",
        525, // 5.25% annualized
        "AAAm Standard & Poor's / Aaa-mf Moody's",
        true
    );

    private final String description;
    private final String liquidityTerm;
    private final int annualizedYieldBps;
    private final String creditRating;
    private final boolean instantRecallSupported;

    YieldInstrument(String description, String liquidityTerm, int annualizedYieldBps, String creditRating, boolean instantRecallSupported) {
        this.description = description;
        this.liquidityTerm = liquidityTerm;
        this.annualizedYieldBps = annualizedYieldBps;
        this.creditRating = creditRating;
        this.instantRecallSupported = instantRecallSupported;
    }

    public String getDescription() {
        return description;
    }

    public String getLiquidityTerm() {
        return liquidityTerm;
    }

    public int getAnnualizedYieldBps() {
        return annualizedYieldBps;
    }

    public String getCreditRating() {
        return creditRating;
    }

    public boolean isInstantRecallSupported() {
        return instantRecallSupported;
    }
}

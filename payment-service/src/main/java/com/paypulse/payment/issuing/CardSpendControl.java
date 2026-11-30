package com.paypulse.payment.issuing;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Granular multi-dimensional spend control rules applied during JIT authorization.
 */
public record CardSpendControl(
    BigDecimal maxTransactionAmount,
    BigDecimal monthlyVelocityLimit,
    Set<String> allowedMccCategories,
    Set<String> blockedMccCategories,
    Set<String> allowedCountries
) {
    public static CardSpendControl defaultCorporatePolicy() {
        return new CardSpendControl(
            new BigDecimal("5000.00"),
            new BigDecimal("25000.00"),
            Set.of("5734", "7372", "3000", "4722", "5943", "5812"), // Software SaaS, Computer Services, Airlines, Travel, Office Supplies, Restaurants
            Set.of("7995", "6051", "6011", "5921"),                 // Gambling, Crypto, ATM Cash Advance, Liquor Stores
            Set.of("US", "GB", "IN", "DE", "SG")
        );
    }
}

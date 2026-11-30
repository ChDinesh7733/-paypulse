package com.paypulse.payment.openbanking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 30: Open Banking Account Aggregator & PSD2 / FDX Consent Tests")
class OpenBankingAggregatorServiceTest {

    private OpenBankingAggregatorService aggregatorService;

    @BeforeEach
    void setUp() {
        aggregatorService = new OpenBankingAggregatorService();
    }

    @Test
    @DisplayName("Should initiate 90-day PSD2 consent grant with PKCE challenge and FIDO2 biometric authentication")
    void testInitiateConsentWithPkceAnd90DayTtl() {
        Set<ConsentScope> scopes = Set.of(ConsentScope.ACCOUNTS_READ, ConsentScope.BALANCES_READ);
        OpenBankingConsent consent = aggregatorService.initiateConsent("cust_tier1_corp", "bank_bofa_us", scopes, "FIDO2_PASSKEY");

        assertNotNull(consent);
        assertTrue(consent.consentId().startsWith("cns_"));
        assertEquals("cust_tier1_corp", consent.customerId());
        assertEquals("bank_bofa_us", consent.institutionId());
        assertEquals(ConsentStatus.AUTHORIZED, consent.status());
        assertEquals("FIDO2_PASSKEY", consent.biometricMethod());
        assertNotNull(consent.pkceChallenge());
        assertTrue(consent.pkceChallenge().startsWith("pkce_"));
        assertNotNull(consent.accessTokenHash());

        // PSD2 90-day TTL check: expiresAt should be ~89-90 days in the future
        long daysUntilExpiry = (consent.expiresAt().getEpochSecond() - Instant.now().getEpochSecond()) / 86400;
        assertTrue(daysUntilExpiry >= 89 && daysUntilExpiry <= 90, "Consent TTL must be ~90 days under PSD2");
    }

    @Test
    @DisplayName("Should aggregate multi-bank multi-currency accounts across active institution consents")
    void testMultiBankAccountAggregation() {
        List<LinkedAccount> accounts = aggregatorService.getLinkedAccounts("cust_tier1_corp");

        assertNotNull(accounts);
        assertTrue(accounts.size() >= 3, "Should aggregate accounts from both JPMorgan Chase and Barclays");

        boolean hasJpmUsd = accounts.stream().anyMatch(a -> a.institutionId().equals("bank_jpm_us") && a.currency().equals("USD"));
        boolean hasBarcGbp = accounts.stream().anyMatch(a -> a.institutionId().equals("bank_barclays_uk") && a.currency().equals("GBP"));

        assertTrue(hasJpmUsd, "Must aggregate JPMorgan Chase USD accounts");
        assertTrue(hasBarcGbp, "Must aggregate Barclays UK GBP accounts");
    }

    @Test
    @DisplayName("Should revoke customer consent immediately, invalidating tokens and detaching bank accounts")
    void testConsentRevocation() {
        // Revoke Barclays consent
        OpenBankingConsent revoked = aggregatorService.revokeConsent("cns_barc_1920");

        assertNotNull(revoked);
        assertEquals(ConsentStatus.REVOKED, revoked.status());
        assertNull(revoked.accessTokenHash(), "Cryptographic access token must be invalidated on revocation");

        // Accounts list should no longer include Barclays
        List<LinkedAccount> activeAccounts = aggregatorService.getLinkedAccounts("cust_tier1_corp");
        boolean hasBarclays = activeAccounts.stream().anyMatch(a -> a.institutionId().equals("bank_barclays_uk"));
        assertFalse(hasBarclays, "Revoked institution accounts must not be accessible");
    }

    @Test
    @DisplayName("Should accurately enrich and normalize cryptic bank statement lines with high confidence")
    void testAiStatementEnrichment() {
        EnrichedTransaction txCoffee = aggregatorService.enrichTransaction(
            "SQ *BLUE BOTTLE COFFEE 415-555 SAN FRANCISCO CA", "acc_jpm_chk_01", new BigDecimal("-12.50"), "USD"
        );
        assertEquals("Blue Bottle Coffee", txCoffee.cleanMerchantName());
        assertEquals("Dining & Coffee", txCoffee.merchantCategory());
        assertEquals("5812", txCoffee.mcc());
        assertTrue(txCoffee.enrichmentConfidence() >= 0.95);

        EnrichedTransaction txAws = aggregatorService.enrichTransaction(
            "AWS EMEA*CLOUD SERVICES LUXEMBOURG", "acc_jpm_chk_01", new BigDecimal("-5400.00"), "USD"
        );
        assertEquals("Amazon Web Services (AWS)", txAws.cleanMerchantName());
        assertEquals("Cloud & Software Infrastructure", txAws.merchantCategory());
        assertEquals("5734", txAws.mcc());
        assertTrue(txAws.enrichmentConfidence() >= 0.95);

        EnrichedTransaction txDelta = aggregatorService.enrichTransaction(
            "DLTA AIR 0062491 ATLANTA GA", "acc_jpm_chk_01", new BigDecimal("-650.00"), "USD"
        );
        assertEquals("Delta Air Lines", txDelta.cleanMerchantName());
        assertEquals("Airlines & Aviation", txDelta.merchantCategory());
        assertEquals("3000", txDelta.mcc());
        assertTrue(txDelta.enrichmentConfidence() >= 0.95);
    }
}

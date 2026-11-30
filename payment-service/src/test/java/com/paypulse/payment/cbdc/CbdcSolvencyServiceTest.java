package com.paypulse.payment.cbdc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CbdcSolvencyServiceTest {

    private CbdcSolvencyService cbdcService;

    @BeforeEach
    void setUp() {
        cbdcService = new CbdcSolvencyService();
    }

    @Test
    @DisplayName("Merkle Sum Tree correctly aggregates total customer deposit liabilities and confirms solvency")
    void testMerkleSumTreeSolvency() {
        SolvencyAttestation attestation = cbdcService.generateSolvencyAttestation();

        assertThat(attestation).isNotNull();
        assertThat(attestation.isSolvent()).isTrue();
        // $105M reserves / $100M liabilities = 105.00%
        assertThat(attestation.totalLiabilitiesUsd()).isEqualByComparingTo("100000000.00");
        assertThat(attestation.totalReserveAssetsUsd()).isEqualByComparingTo("105000000.00");
        assertThat(attestation.solvencyRatioPercent()).isEqualByComparingTo("105.00");
        assertThat(attestation.rootHash()).hasSize(64); // SHA-256
        assertThat(attestation.leafCount()).isEqualTo(8);
    }

    @Test
    @DisplayName("Account cryptographic inclusion proof generates valid verification path")
    void testAccountInclusionProof() {
        String accountId = "acct_citadel_securities";
        Map<String, Object> proof = cbdcService.generateAccountInclusionProof(accountId);

        assertThat(proof).isNotNull();
        assertThat(proof.get("accountId")).isEqualTo(accountId);
        assertThat(proof.get("accountBalanceUsd")).isEqualTo(new BigDecimal("35000000.00"));
        assertThat(proof.get("isVerifiedValid")).isEqualTo(true);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> steps = (List<Map<String, Object>>) proof.get("proofSteps");
        assertThat(steps).isNotEmpty();

        // Non-existent account throws IllegalArgumentException
        assertThatThrownBy(() -> cbdcService.generateAccountInclusionProof("acct_non_existent"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Purpose-Bound Money (PBM) permits whitelisted MCC spend and strictly rejects unauthorized categories")
    void testPurposeBoundMoneyMccWhitelisting() {
        PurposeBoundToken token = cbdcService.mintPbmToken(
            "FEMA Treasury Emergency Relief",
            "acct_retail_beneficiary_99",
            new BigDecimal("150.00"),
            Set.of("5411", "5499"), // Groceries whitelisted
            86400
        );

        assertThat(token).isNotNull();
        assertThat(token.status()).isEqualTo("ACTIVE_ELIGIBLE");

        // Attempt redemption at unauthorized MCC: 7995 (Gambling) -> MUST BE REJECTED
        assertThatThrownBy(() -> cbdcService.redeemPbmToken(token.tokenId(), "7995", new BigDecimal("150.00")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("not authorized");

        // Valid redemption at authorized MCC: 5411 (Groceries) -> SUCCEEDS
        Map<String, Object> result = cbdcService.redeemPbmToken(token.tokenId(), "5411", new BigDecimal("150.00"));
        assertThat(result.get("status")).isEqualTo("SUCCESS");
        assertThat(result.get("settlementRef").toString()).startsWith("CBDC-PBM-RED-");

        // Re-redemption attempt throws IllegalStateException
        assertThatThrownBy(() -> cbdcService.redeemPbmToken(token.tokenId(), "5411", new BigDecimal("150.00")))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("already been redeemed");
    }

    @Test
    @DisplayName("Atomic Delivery versus Payment (DvP) swap executes simultaneously with zero Herstatt risk")
    void testAtomicDvpExecution() {
        AtomicDvpEscrow escrow = cbdcService.executeDvpSettlement(
            "acct_citadel_securities",
            "acct_jane_street_liquidity",
            new BigDecimal("5000000.00"),
            "US-10Y-TREASURY-NOTE-CUSIP-912828",
            50
        );

        assertThat(escrow).isNotNull();
        assertThat(escrow.status()).isEqualTo("SETTLED_FINAL");
        assertThat(escrow.settlementProofHash()).hasSize(64); // SHA-256
        assertThat(escrow.cbdcAmountUsd()).isEqualByComparingTo("5000000.00");
        assertThat(escrow.assetQuantity()).isEqualTo(50);
        assertThat(cbdcService.getDvpEscrows()).isNotEmpty();
    }
}

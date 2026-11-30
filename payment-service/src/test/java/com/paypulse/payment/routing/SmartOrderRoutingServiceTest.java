package com.paypulse.payment.routing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SmartOrderRoutingServiceTest {

    private SmartOrderRoutingService routingService;

    @BeforeEach
    void setUp() {
        routingService = new SmartOrderRoutingService();
    }

    @Test
    @DisplayName("Smart Order Router evaluates candidate corridors and recommends optimal venue")
    void testEvaluateRoutesReturnsRankedPaths() {
        List<SmartOrderRoute> routes = routingService.evaluateRoutes("USD", "INR", new BigDecimal("100000.00"));

        assertThat(routes).hasSize(3);
        SmartOrderRoute bestRoute = routes.stream().filter(SmartOrderRoute::isRecommended).findFirst().orElse(null);
        assertThat(bestRoute).isNotNull();
        assertThat(bestRoute.getPrimaryVenue()).isEqualTo("INTERNAL_TREASURY_LEDGER");
        assertThat(bestRoute.getSlippageBps()).isLessThan(1.0);
        assertThat(bestRoute.getExecutionLatencyMs()).isLessThan(10);
    }

    @Test
    @DisplayName("All 5 global Nostro correspondent accounts are initialized with valid BICs")
    void testNostroAccountsInitialization() {
        List<NostroAccount> accounts = routingService.getNostroAccounts();

        assertThat(accounts).hasSize(5);
        assertThat(accounts).extracting(NostroAccount::getCity)
                .containsExactlyInAnyOrder("New York", "London", "Frankfurt", "Tokyo", "Mumbai");
        assertThat(accounts).extracting(NostroAccount::getCorrespondentBic)
                .contains("FEDWUS33", "BOFSGB22", "MARKDEFF", "BOJJPJT", "RBIXINBB");
    }

    @Test
    @DisplayName("Atomic Nostro rebalance transfers interbank liquidity across borders")
    void testRebalanceNostroTransfersLiquidity() {
        List<NostroAccount> before = routingService.getNostroAccounts();
        NostroAccount lonBefore = before.stream().filter(a -> a.getCity().equals("London")).findFirst().orElseThrow();
        BigDecimal initialLonGbp = lonBefore.getCurrentBalance();

        // Rebalance 10,000,000 USD from NYC to London (adds 7,900,000 GBP, restoring target buffer)
        NostroAccount lonAfter = routingService.rebalanceNostro("NYC", "LON", new BigDecimal("10000000.00"));

        assertThat(lonAfter.getCurrentBalance()).isGreaterThan(initialLonGbp);
        assertThat(lonAfter.getStatus()).isEqualTo("OPTIMAL");
    }
}

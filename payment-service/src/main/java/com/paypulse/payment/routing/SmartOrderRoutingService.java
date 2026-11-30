package com.paypulse.payment.routing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Smart Order Routing (SOR) & Nostro-Vostro Multi-Leg Liquidity Rebalancing Service.
 */
@Service
public class SmartOrderRoutingService {

    private static final Logger log = LoggerFactory.getLogger(SmartOrderRoutingService.class);

    private final Map<String, NostroAccount> nostroAccounts = new LinkedHashMap<>();

    public SmartOrderRoutingService() {
        initializeNostroAccounts();
    }

    private void initializeNostroAccounts() {
        nostroAccounts.put("NYC", new NostroAccount("NOSTRO-USD-NYC", "New York", "FEDWUS33", "JPMorgan Chase N.A.",
                "USD", new BigDecimal("42500000.00"), new BigDecimal("50000000.00"), new BigDecimal("15000000.00")));
        nostroAccounts.put("LON", new NostroAccount("NOSTRO-GBP-LON", "London", "BOFSGB22", "Barclays Bank UK",
                "GBP", new BigDecimal("14200000.00"), new BigDecimal("25000000.00"), new BigDecimal("10000000.00")));
        nostroAccounts.put("FRA", new NostroAccount("NOSTRO-EUR-FRA", "Frankfurt", "MARKDEFF", "Deutsche Bank AG",
                "EUR", new BigDecimal("36800000.00"), new BigDecimal("40000000.00"), new BigDecimal("12000000.00")));
        nostroAccounts.put("TYO", new NostroAccount("NOSTRO-JPY-TYO", "Tokyo", "BOJJPJT", "MUFG Bank",
                "JPY", new BigDecimal("4200000000.00"), new BigDecimal("5000000000.00"), new BigDecimal("1500000000.00")));
        nostroAccounts.put("BOM", new NostroAccount("NOSTRO-INR-BOM", "Mumbai", "RBIXINBB", "ICICI Bank Limited",
                "INR", new BigDecimal("2850000000.00"), new BigDecimal("3000000000.00"), new BigDecimal("800000000.00")));
    }

    public List<NostroAccount> getNostroAccounts() {
        return new ArrayList<>(nostroAccounts.values());
    }

    /**
     * Evaluates candidate execution routes for a given cross-border trade.
     */
    public List<SmartOrderRoute> evaluateRoutes(String sourceCcy, String targetCcy, BigDecimal inputAmount) {
        if (inputAmount == null || inputAmount.compareTo(BigDecimal.ZERO) <= 0) {
            inputAmount = new BigDecimal("50000.00");
        }

        BigDecimal baseRate = getBaseMidMarketRate(sourceCcy, targetCcy);
        List<SmartOrderRoute> routes = new ArrayList<>();

        // Route 1: Internal Nostro Liquidity Pool (Zero spread, sub-millisecond)
        SmartOrderRoute r1 = new SmartOrderRoute();
        r1.setRouteId("ROUTE-NOSTRO-INTERNAL");
        r1.setRouteName("PayPulse Internal Nostro Pool");
        r1.setSourceCurrency(sourceCcy);
        r1.setTargetCurrency(targetCcy);
        r1.setCorridorPath(List.of(sourceCcy, targetCcy));
        r1.setPrimaryVenue("INTERNAL_TREASURY_LEDGER");
        r1.setEffectiveExchangeRate(baseRate);
        r1.setEstimatedOutputAmount(inputAmount.multiply(baseRate).setScale(2, RoundingMode.HALF_UP));
        r1.setSlippageBps(0.2);
        r1.setExecutionLatencyMs(4);
        r1.setTotalFee(new BigDecimal("0.00"));
        r1.setRecommended(true);
        r1.setRoutingRationale("Deepest immediate liquidity buffer with zero counterparty broker fees.");
        routes.add(r1);

        // Route 2: Interbank ECN Direct (EBS / FXall)
        BigDecimal ecnRate = baseRate.multiply(new BigDecimal("0.9995"));
        SmartOrderRoute r2 = new SmartOrderRoute();
        r2.setRouteId("ROUTE-ECN-DIRECT");
        r2.setRouteName("Interbank ECN Direct (EBS / FXall)");
        r2.setSourceCurrency(sourceCcy);
        r2.setTargetCurrency(targetCcy);
        r2.setCorridorPath(List.of(sourceCcy, targetCcy));
        r2.setPrimaryVenue("EBS_MARKET");
        r2.setEffectiveExchangeRate(ecnRate.setScale(4, RoundingMode.HALF_UP));
        r2.setEstimatedOutputAmount(inputAmount.multiply(ecnRate).setScale(2, RoundingMode.HALF_UP));
        r2.setSlippageBps(1.8);
        r2.setExecutionLatencyMs(28);
        r2.setTotalFee(new BigDecimal("12.50"));
        r2.setRecommended(false);
        r2.setRoutingRationale("Institutional wholesale interbank match with 1.8 bps spread.");
        routes.add(r2);

        // Route 3: Triangulated Synthetic Corridor (via EUR or GBP)
        String hopCcy = "USD".equalsIgnoreCase(sourceCcy) ? "EUR" : "USD";
        BigDecimal triangulatedRate = baseRate.multiply(new BigDecimal("0.9988"));
        SmartOrderRoute r3 = new SmartOrderRoute();
        r3.setRouteId("ROUTE-TRIANGULATED");
        r3.setRouteName("Triangulated Synthetic Corridor (" + sourceCcy + " -> " + hopCcy + " -> " + targetCcy + ")");
        r3.setSourceCurrency(sourceCcy);
        r3.setTargetCurrency(targetCcy);
        r3.setCorridorPath(List.of(sourceCcy, hopCcy, targetCcy));
        r3.setPrimaryVenue("REUTERS_FXALL");
        r3.setEffectiveExchangeRate(triangulatedRate.setScale(4, RoundingMode.HALF_UP));
        r3.setEstimatedOutputAmount(inputAmount.multiply(triangulatedRate).setScale(2, RoundingMode.HALF_UP));
        r3.setSlippageBps(3.4);
        r3.setExecutionLatencyMs(54);
        r3.setTotalFee(new BigDecimal("24.00"));
        r3.setRecommended(false);
        r3.setRoutingRationale("Synthetic 2-hop route leveraging high Frankfurt/London order-book depth.");
        routes.add(r3);

        return routes;
    }

    /**
     * Rebalances liquidity between two global Nostro accounts.
     */
    public NostroAccount rebalanceNostro(String sourceCity, String targetCity, BigDecimal sourceAmount) {
        NostroAccount source = nostroAccounts.get(sourceCity);
        NostroAccount target = nostroAccounts.get(targetCity);

        if (source == null || target == null) {
            throw new IllegalArgumentException("Invalid Nostro city code: " + sourceCity + " -> " + targetCity);
        }

        BigDecimal rate = getBaseMidMarketRate(source.getCurrency(), target.getCurrency());
        BigDecimal targetCredited = sourceAmount.multiply(rate);

        source.setCurrentBalance(source.getCurrentBalance().subtract(sourceAmount));
        target.setCurrentBalance(target.getCurrentBalance().add(targetCredited));
        target.setLastRebalancedAt(Instant.now());

        log.info("Nostro Rebalance Executed: Deducted {} {} from {}, Credited {} {} to {}",
                sourceAmount, source.getCurrency(), source.getCity(),
                targetCredited.setScale(2, RoundingMode.HALF_UP), target.getCurrency(), target.getCity());

        return target;
    }

    private BigDecimal getBaseMidMarketRate(String source, String target) {
        if (source.equalsIgnoreCase(target)) return BigDecimal.ONE;

        if ("USD".equalsIgnoreCase(source)) {
            switch (target.toUpperCase()) {
                case "INR": return new BigDecimal("83.45");
                case "EUR": return new BigDecimal("0.92");
                case "GBP": return new BigDecimal("0.79");
                case "JPY": return new BigDecimal("154.20");
            }
        } else if ("EUR".equalsIgnoreCase(source)) {
            switch (target.toUpperCase()) {
                case "USD": return new BigDecimal("1.087");
                case "INR": return new BigDecimal("90.70");
                case "GBP": return new BigDecimal("0.858");
            }
        }
        return new BigDecimal("1.250");
    }
}

package com.paypulse.payment.pricing;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * REST API for Interchange++ (IC++) Dynamic Pricing & Marketplace Split Settlement.
 */
@RestController
@RequestMapping("/api/v1/pricing/interchange")
@CrossOrigin(origins = "*")
public class InterchangePricingController {

    private final InterchangePricingService pricingService;

    public InterchangePricingController(InterchangePricingService pricingService) {
        this.pricingService = pricingService;
    }

    @PostMapping("/quote")
    public ResponseEntity<InterchangePricingQuote> getQuote(@RequestBody Map<String, Object> payload) {
        BigDecimal gross = new BigDecimal(payload.get("grossAmountUsd").toString());
        CardTier tier = CardTier.valueOf(payload.getOrDefault("cardTier", "US_CONSUMER_CREDIT").toString());
        return ResponseEntity.ok(pricingService.calculateQuote(gross, tier));
    }

    @PostMapping("/split-settlement")
    public ResponseEntity<MarketplaceSplitSettlement> executeSplit(@RequestBody MarketplaceSplitRequest request) {
        return ResponseEntity.ok(pricingService.executeMarketplaceSplit(request));
    }

    @GetMapping("/history")
    public ResponseEntity<List<MarketplaceSplitSettlement>> getHistory() {
        return ResponseEntity.ok(pricingService.getHistoricalSettlements());
    }

    @GetMapping("/tiers")
    public ResponseEntity<List<Map<String, Object>>> getTiers() {
        List<Map<String, Object>> tiers = new ArrayList<>();
        for (CardTier tier : CardTier.values()) {
            Map<String, Object> t = new LinkedHashMap<>();
            t.put("tier", tier.name());
            t.put("displayName", tier.getDisplayName());
            t.put("description", tier.getDescription());
            t.put("isDurbinRegulated", tier.isDurbinRegulated());
            t.put("interchangeVariableRate", tier.getInterchangeVariableRate());
            t.put("interchangeFixedFee", tier.getInterchangeFixedFee());
            t.put("schemeAssessmentRate", tier.getSchemeAssessmentRate());
            t.put("processorMarkupRate", tier.getProcessorMarkupRate());
            t.put("processorFixedFee", tier.getProcessorFixedFee());
            tiers.add(t);
        }
        return ResponseEntity.ok(tiers);
    }
}

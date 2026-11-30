package com.paypulse.payment.routing;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST API for Smart Order Routing (SOR) & Nostro-Vostro Treasury Desk.
 */
@RestController
@RequestMapping("/api/v1/treasury/routing")
@CrossOrigin(origins = "*")
@Tag(name = "Smart Order Routing & Nostro Desk", description = "Algorithmic cross-border payment routing, triangular arbitrage evaluation, and multi-currency Nostro liquidity rebalancing")
public class RoutingController {

    private final SmartOrderRoutingService routingService;

    public RoutingController(SmartOrderRoutingService routingService) {
        this.routingService = routingService;
    }

    @GetMapping("/nostro-accounts")
    @Operation(summary = "Get all global Nostro correspondent bank liquidity accounts")
    public ResponseEntity<List<NostroAccount>> getNostroAccounts() {
        return ResponseEntity.ok(routingService.getNostroAccounts());
    }

    @PostMapping("/evaluate-routes")
    @Operation(summary = "Evaluate best cross-border execution corridors and venues (SOR)")
    public ResponseEntity<List<SmartOrderRoute>> evaluateRoutes(@RequestBody Map<String, Object> request) {
        String sourceCcy = (String) request.getOrDefault("sourceCurrency", "USD");
        String targetCcy = (String) request.getOrDefault("targetCurrency", "INR");
        BigDecimal amount = new BigDecimal(request.getOrDefault("amount", "50000.00").toString());

        List<SmartOrderRoute> routes = routingService.evaluateRoutes(sourceCcy, targetCcy, amount);
        return ResponseEntity.ok(routes);
    }

    @PostMapping("/rebalance")
    @Operation(summary = "Execute atomic Nostro-to-Nostro interbank liquidity rebalance")
    public ResponseEntity<NostroAccount> rebalance(@RequestBody Map<String, Object> request) {
        String source = (String) request.getOrDefault("sourceCity", "NYC");
        String target = (String) request.getOrDefault("targetCity", "LON");
        BigDecimal amount = new BigDecimal(request.getOrDefault("amount", "5000000.00").toString());

        NostroAccount updatedTarget = routingService.rebalanceNostro(source, target, amount);
        return ResponseEntity.ok(updatedTarget);
    }
}

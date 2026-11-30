package com.paypulse.payment.matching;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST API for Central Limit Order Book (CLOB) and High-Frequency Matching Engine.
 */
@RestController
@RequestMapping("/api/v1/matching")
@CrossOrigin(origins = "*")
public class MatchingEngineController {

    private final MatchingEngineService matchingEngineService;

    public MatchingEngineController(MatchingEngineService matchingEngineService) {
        this.matchingEngineService = matchingEngineService;
    }

    @GetMapping("/depth")
    public ResponseEntity<OrderBookDepth> getDepth(
            @RequestParam(defaultValue = "USD/INR") String symbol) {
        return ResponseEntity.ok(matchingEngineService.getDepth(symbol));
    }

    @GetMapping("/trades")
    public ResponseEntity<List<TradeExecution>> getRecentTrades(
            @RequestParam(defaultValue = "USD/INR") String symbol,
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(matchingEngineService.getRecentTrades(symbol, limit));
    }

    public record OrderSubmissionRequest(
            String symbol,
            OrderSide side,
            OrderType type,
            BigDecimal price,
            BigDecimal quantity,
            String traderId
    ) {}

    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> submitOrder(
            @RequestBody OrderSubmissionRequest request) {
        String symbol = request.symbol() != null ? request.symbol() : "USD/INR";
        String orderId = "ord_" + UUID.randomUUID().toString().substring(0, 8);

        LimitOrder order = new LimitOrder(
                orderId,
                request.traderId() != null ? request.traderId() : "MERCHANT_TREASURY",
                symbol,
                request.side(),
                request.type(),
                request.price(),
                request.quantity(),
                System.nanoTime()
        );

        List<TradeExecution> trades = matchingEngineService.submitOrder(symbol, order);

        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "status", order.getStatus(),
                "filledQuantity", order.getFilledQuantity(),
                "remainingQuantity", order.getRemainingQuantity(),
                "tradesExecuted", trades.size(),
                "trades", trades
        ));
    }

    @DeleteMapping("/orders/{orderId}")
    public ResponseEntity<Map<String, Object>> cancelOrder(
            @PathVariable String orderId,
            @RequestParam(defaultValue = "USD/INR") String symbol) {
        boolean cancelled = matchingEngineService.cancelOrder(symbol, orderId);
        return ResponseEntity.ok(Map.of(
                "orderId", orderId,
                "cancelled", cancelled,
                "symbol", symbol
        ));
    }

    @PostMapping("/simulate-burst")
    public ResponseEntity<Map<String, Object>> simulateBurst(
            @RequestParam(defaultValue = "USD/INR") String symbol,
            @RequestParam(defaultValue = "50") int count) {
        return ResponseEntity.ok(matchingEngineService.simulateBurst(symbol, count));
    }
}

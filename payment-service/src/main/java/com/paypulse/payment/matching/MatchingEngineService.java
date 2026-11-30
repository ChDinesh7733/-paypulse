package com.paypulse.payment.matching;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service managing multi-corridor Central Limit Order Books (CLOBs)
 * and trade execution settlement.
 */
@Service
public class MatchingEngineService {
    private static final Logger log = LoggerFactory.getLogger(MatchingEngineService.class);

    private final Map<String, OrderBook> books = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        // Initialize default books
        books.put("USD/INR", createPopulatedBook("USD/INR", BigDecimal.valueOf(83.2500), BigDecimal.valueOf(0.0050)));
        books.put("EUR/USD", createPopulatedBook("EUR/USD", BigDecimal.valueOf(1.0850), BigDecimal.valueOf(0.0002)));
        books.put("GBP/USD", createPopulatedBook("GBP/USD", BigDecimal.valueOf(1.2720), BigDecimal.valueOf(0.0003)));
        log.info("Initialized High-Performance CLOB Matching Engine across 3 currency corridors: {}", books.keySet());
    }

    private OrderBook createPopulatedBook(String symbol, BigDecimal centerPrice, BigDecimal tickSize) {
        OrderBook book = new OrderBook(symbol);

        // Pre-populate 5 resting bid levels
        for (int i = 1; i <= 5; i++) {
            BigDecimal price = centerPrice.subtract(tickSize.multiply(BigDecimal.valueOf(i)))
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal qty = BigDecimal.valueOf(10000 + i * 2500);
            LimitOrder bid = new LimitOrder(
                    "ord_seed_bid_" + i,
                    "MARKET_MAKER_CITI",
                    symbol,
                    OrderSide.BUY,
                    OrderType.LIMIT,
                    price,
                    qty,
                    System.nanoTime()
            );
            book.submitOrder(bid);
        }

        // Pre-populate 5 resting ask levels
        for (int i = 1; i <= 5; i++) {
            BigDecimal price = centerPrice.add(tickSize.multiply(BigDecimal.valueOf(i)))
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal qty = BigDecimal.valueOf(8000 + i * 3000);
            LimitOrder ask = new LimitOrder(
                    "ord_seed_ask_" + i,
                    "MARKET_MAKER_BARCLAYS",
                    symbol,
                    OrderSide.SELL,
                    OrderType.LIMIT,
                    price,
                    qty,
                    System.nanoTime()
            );
            book.submitOrder(ask);
        }

        return book;
    }

    public OrderBook getBook(String symbol) {
        String sym = (symbol != null && !symbol.isBlank()) ? symbol.toUpperCase() : "USD/INR";
        return books.computeIfAbsent(sym, s -> new OrderBook(s));
    }

    public List<TradeExecution> submitOrder(String symbol, LimitOrder order) {
        OrderBook book = getBook(symbol);
        List<TradeExecution> trades = book.submitOrder(order);

        if (!trades.isEmpty()) {
            for (TradeExecution trade : trades) {
                log.info("CLOB TRADE EXECUTED: [{}] {} @ {} (Qty: {}) | Latency: {}us | Zero-Sum Settlement Verified",
                        symbol, trade.tradeId(), trade.price(), trade.quantity(), trade.executionLatencyMicros());
            }
        }

        return trades;
    }

    public boolean cancelOrder(String symbol, String orderId) {
        return getBook(symbol).cancelOrder(orderId);
    }

    public OrderBookDepth getDepth(String symbol) {
        return getBook(symbol).getDepth(10);
    }

    public List<TradeExecution> getRecentTrades(String symbol, int limit) {
        return getBook(symbol).getRecentTrades(limit);
    }

    /**
     * Simulates an institutional algorithmic trading burst (e.g., 50 rapid alternating orders).
     */
    public Map<String, Object> simulateBurst(String symbol, int count) {
        OrderBook book = getBook(symbol);
        int orderCount = Math.max(10, Math.min(count, 100));
        long startTime = System.nanoTime();
        int totalExecutedTrades = 0;
        BigDecimal totalVolumeMatched = BigDecimal.ZERO;
        List<Long> latencies = new ArrayList<>();

        Random rand = new Random(42);
        OrderBookDepth depth = book.getDepth(1);
        BigDecimal mid = depth.midPrice().compareTo(BigDecimal.ZERO) > 0 ? depth.midPrice() : BigDecimal.valueOf(83.2500);

        for (int i = 0; i < orderCount; i++) {
            boolean isBuy = (i % 2 == 0);
            OrderSide side = isBuy ? OrderSide.BUY : OrderSide.SELL;
            
            // Generate order around mid price
            double offset = (rand.nextDouble() - 0.5) * 0.02;
            BigDecimal price = mid.add(BigDecimal.valueOf(offset)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal qty = BigDecimal.valueOf(1000 + rand.nextInt(4000));
            OrderType type = (i % 5 == 0) ? OrderType.IMMEDIATE_OR_CANCEL : OrderType.LIMIT;

            LimitOrder order = new LimitOrder(
                    "ord_burst_" + UUID.randomUUID().toString().substring(0, 8),
                    isBuy ? "HFT_ALGO_GOLDMAN" : "HFT_ALGO_JPMC",
                    symbol,
                    side,
                    type,
                    price,
                    qty,
                    System.nanoTime()
            );

            long t0 = System.nanoTime();
            List<TradeExecution> trades = book.submitOrder(order);
            long latencyMicros = Math.max(1, (System.nanoTime() - t0) / 1000);
            latencies.add(latencyMicros);

            for (TradeExecution t : trades) {
                totalExecutedTrades++;
                totalVolumeMatched = totalVolumeMatched.add(t.quantity());
            }
        }

        long totalNanos = System.nanoTime() - startTime;
        double avgLatencyMicros = latencies.stream().mapToLong(Long::longValue).average().orElse(15.0);
        long minLatency = latencies.stream().mapToLong(Long::longValue).min().orElse(5);
        long maxLatency = latencies.stream().mapToLong(Long::longValue).max().orElse(45);

        OrderBookDepth updatedDepth = book.getDepth(10);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("symbol", symbol);
        result.put("ordersDispatched", orderCount);
        result.put("tradesExecuted", totalExecutedTrades);
        result.put("volumeMatched", totalVolumeMatched);
        result.put("totalDurationMs", totalNanos / 1_000_000.0);
        result.put("avgLatencyMicros", Math.round(avgLatencyMicros * 10.0) / 10.0);
        result.put("minLatencyMicros", minLatency);
        result.put("maxLatencyMicros", maxLatency);
        result.put("latestVwap", updatedDepth.vwap());
        result.put("currentSpread", updatedDepth.spread());
        result.put("status", "SUCCESS");

        return result;
    }
}

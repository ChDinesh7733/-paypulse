package com.paypulse.payment.matching;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MatchingEngineServiceTest {

    private MatchingEngineService matchingEngineService;

    @BeforeEach
    void setUp() {
        matchingEngineService = new MatchingEngineService();
        matchingEngineService.init();
    }

    @Test
    @DisplayName("Verify Price-Time Priority (FIFO): Earlier and better price resting orders match first")
    void testPriceTimePriorityMatching() {
        OrderBook book = new OrderBook("TEST/USD");

        // Ask 1: Price 100.00, Qty 1000 (Arrives at t=100)
        LimitOrder ask1 = new LimitOrder("ask_1", "TRADER_A", "TEST/USD", OrderSide.SELL, OrderType.LIMIT,
                BigDecimal.valueOf(100.00), BigDecimal.valueOf(1000), 100);
        book.submitOrder(ask1);

        // Ask 2: Price 100.00, Qty 2000 (Arrives at t=200, same price, later time)
        LimitOrder ask2 = new LimitOrder("ask_2", "TRADER_B", "TEST/USD", OrderSide.SELL, OrderType.LIMIT,
                BigDecimal.valueOf(100.00), BigDecimal.valueOf(2000), 200);
        book.submitOrder(ask2);

        // Ask 3: Price 101.00, Qty 5000 (Higher price)
        LimitOrder ask3 = new LimitOrder("ask_3", "TRADER_C", "TEST/USD", OrderSide.SELL, OrderType.LIMIT,
                BigDecimal.valueOf(101.00), BigDecimal.valueOf(5000), 300);
        book.submitOrder(ask3);

        // Aggressive Buy: Qty 1500 @ 100.50
        LimitOrder buy = new LimitOrder("buy_agg", "TRADER_BUYER", "TEST/USD", OrderSide.BUY, OrderType.LIMIT,
                BigDecimal.valueOf(100.50), BigDecimal.valueOf(1500), 400);

        List<TradeExecution> trades = book.submitOrder(buy);

        assertEquals(2, trades.size(), "Should match across 2 resting orders at price 100.00");
        assertTrue(buy.isFilled(), "Aggressive buy order should be completely filled");
        assertEquals(OrderStatus.FILLED, buy.getStatus());

        // First trade must be with ask1 (1000 filled)
        TradeExecution trade1 = trades.get(0);
        assertEquals("ask_1", trade1.sellOrderId());
        assertEquals(0, BigDecimal.valueOf(1000).compareTo(trade1.quantity()));
        assertEquals(0, BigDecimal.valueOf(100.00).compareTo(trade1.price()));
        assertTrue(ask1.isFilled());

        // Second trade must be with ask2 (500 filled, 1500 remaining)
        TradeExecution trade2 = trades.get(1);
        assertEquals("ask_2", trade2.sellOrderId());
        assertEquals(0, BigDecimal.valueOf(500).compareTo(trade2.quantity()));
        assertEquals(0, BigDecimal.valueOf(1500).compareTo(ask2.getRemainingQuantity()));
        assertEquals(OrderStatus.PARTIALLY_FILLED, ask2.getStatus());

        // Ask 3 should remain completely untouched
        assertEquals(0, BigDecimal.valueOf(5000).compareTo(ask3.getRemainingQuantity()));
    }

    @Test
    @DisplayName("Verify Immediate-Or-Cancel (IOC): Fills available and cancels unfilled residual with zero resting")
    void testImmediateOrCancelPartialFill() {
        OrderBook book = new OrderBook("TEST/USD");

        // Resting Ask: Qty 400 @ 50.00
        LimitOrder ask = new LimitOrder("ask_rest", "TRADER_A", "TEST/USD", OrderSide.SELL, OrderType.LIMIT,
                BigDecimal.valueOf(50.00), BigDecimal.valueOf(400), 100);
        book.submitOrder(ask);

        // IOC Buy: Qty 1000 @ 50.00
        LimitOrder iocBuy = new LimitOrder("ioc_buy", "TRADER_IOC", "TEST/USD", OrderSide.BUY, OrderType.IMMEDIATE_OR_CANCEL,
                BigDecimal.valueOf(50.00), BigDecimal.valueOf(1000), 200);

        List<TradeExecution> trades = book.submitOrder(iocBuy);

        assertEquals(1, trades.size(), "Should execute 1 partial trade");
        assertEquals(0, BigDecimal.valueOf(400).compareTo(trades.get(0).quantity()));
        assertEquals(OrderStatus.PARTIALLY_FILLED, iocBuy.getStatus());
        assertEquals(0, BigDecimal.valueOf(0).compareTo(iocBuy.getRemainingQuantity()), "Residual remainder must be cancelled");

        // Verify bids book is empty (IOC must NOT rest)
        OrderBookDepth depth = book.getDepth(5);
        assertTrue(depth.bids().isEmpty(), "IOC order must never rest in bids ladder");
    }

    @Test
    @DisplayName("Verify Fill-Or-Kill (FOK): Rejects entire order if depth is insufficient")
    void testFillOrKillRejectionOnInsufficientDepth() {
        OrderBook book = new OrderBook("TEST/USD");

        // Resting Ask: Qty 500 @ 80.00
        LimitOrder ask = new LimitOrder("ask_shallow", "TRADER_A", "TEST/USD", OrderSide.SELL, OrderType.LIMIT,
                BigDecimal.valueOf(80.00), BigDecimal.valueOf(500), 100);
        book.submitOrder(ask);

        // FOK Buy: Qty 1000 @ 80.00 (exceeds available 500)
        LimitOrder fokBuy = new LimitOrder("fok_buy", "TRADER_FOK", "TEST/USD", OrderSide.BUY, OrderType.FILL_OR_KILL,
                BigDecimal.valueOf(80.00), BigDecimal.valueOf(1000), 200);

        List<TradeExecution> trades = book.submitOrder(fokBuy);

        assertTrue(trades.isEmpty(), "FOK must produce zero trades on partial liquidity");
        assertEquals(OrderStatus.REJECTED, fokBuy.getStatus());
        assertEquals(0, BigDecimal.valueOf(500).compareTo(ask.getRemainingQuantity()), "Resting ask must be completely untouched");
    }

    @Test
    @DisplayName("Verify L2 Order Book Depth, Spread, and Algorithmic Burst Simulation")
    void testL2DepthAndBurstSimulation() {
        OrderBookDepth depth = matchingEngineService.getDepth("USD/INR");

        assertNotNull(depth);
        assertEquals("USD/INR", depth.symbol());
        assertFalse(depth.bids().isEmpty(), "Bids ladder should have resting liquidity");
        assertFalse(depth.asks().isEmpty(), "Asks ladder should have resting liquidity");
        assertTrue(depth.spread().compareTo(BigDecimal.ZERO) > 0, "Spread should be positive");
        assertTrue(depth.midPrice().compareTo(BigDecimal.ZERO) > 0, "Mid price should be computed");

        // Run 20-order algorithmic burst
        Map<String, Object> burst = matchingEngineService.simulateBurst("USD/INR", 20);
        assertEquals("SUCCESS", burst.get("status"));
        assertEquals(20, burst.get("ordersDispatched"));
        assertTrue(((Number) burst.get("tradesExecuted")).intValue() > 0, "Trades should be executed during burst");
        assertTrue(((Number) burst.get("avgLatencyMicros")).doubleValue() < 2000.0, "Latency should be sub-2ms on cold JIT start");
    }
}

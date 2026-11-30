package com.paypulse.payment.matching;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-Safe High-Performance Central Limit Order Book (CLOB).
 * Implements Price-Time Priority (FIFO) matching semantics.
 */
public class OrderBook {
    private final String symbol;
    private final NavigableMap<BigDecimal, Deque<LimitOrder>> bids;
    private final NavigableMap<BigDecimal, Deque<LimitOrder>> asks;
    private final Map<String, LimitOrder> orderLookup;
    private final List<TradeExecution> tradeHistory;
    private final ReentrantReadWriteLock rwLock;

    private BigDecimal lastTradedPrice;
    private long totalTradesCount;
    private long totalOrdersSubmitted;
    private long cumulativeMatchingLatencyMicros;

    public OrderBook(String symbol) {
        this.symbol = symbol;
        // Bids sorted descending (highest bid first)
        this.bids = new TreeMap<>(Comparator.reverseOrder());
        // Asks sorted ascending (lowest ask first)
        this.asks = new TreeMap<>(Comparator.naturalOrder());
        this.orderLookup = new ConcurrentHashMap<>();
        this.tradeHistory = Collections.synchronizedList(new ArrayList<>());
        this.rwLock = new ReentrantReadWriteLock();
        this.lastTradedPrice = BigDecimal.ZERO;
        this.totalTradesCount = 0;
        this.totalOrdersSubmitted = 0;
        this.cumulativeMatchingLatencyMicros = 0;
    }

    public String getSymbol() {
        return symbol;
    }

    /**
     * Submits an order into the order book and performs continuous double auction matching.
     */
    public List<TradeExecution> submitOrder(LimitOrder order) {
        rwLock.writeLock().lock();
        long startTime = System.nanoTime();
        try {
            totalOrdersSubmitted++;
            orderLookup.put(order.getOrderId(), order);

            // Handle Fill-Or-Kill (FOK) pre-check: must fill completely or reject
            if (order.getType() == OrderType.FILL_OR_KILL) {
                if (!canCompletelyFill(order)) {
                    order.setStatus(OrderStatus.REJECTED);
                    return Collections.emptyList();
                }
            }

            List<TradeExecution> executions = new ArrayList<>();

            if (order.getSide() == OrderSide.BUY) {
                matchBuyOrder(order, executions);
            } else {
                matchSellOrder(order, executions);
            }

            long elapsedMicros = Math.max(1, (System.nanoTime() - startTime) / 1000);
            cumulativeMatchingLatencyMicros += elapsedMicros;

            return executions;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    private void matchBuyOrder(LimitOrder buyOrder, List<TradeExecution> executions) {
        Iterator<Map.Entry<BigDecimal, Deque<LimitOrder>>> askIterator = asks.entrySet().iterator();

        while (askIterator.hasNext() && !buyOrder.isFilled()) {
            Map.Entry<BigDecimal, Deque<LimitOrder>> levelEntry = askIterator.next();
            BigDecimal restingPrice = levelEntry.getKey();

            // Price limit check: For LIMIT/IOC/FOK orders, cannot match if resting price > buy limit price
            if (buyOrder.getPrice() != null && restingPrice.compareTo(buyOrder.getPrice()) > 0) {
                break; // Resting asks are too expensive
            }

            Deque<LimitOrder> levelQueue = levelEntry.getValue();
            while (!levelQueue.isEmpty() && !buyOrder.isFilled()) {
                LimitOrder restingAsk = levelQueue.peekFirst();
                BigDecimal matchQty = buyOrder.getRemainingQuantity().min(restingAsk.getRemainingQuantity());
                BigDecimal matchPrice = restingAsk.getPrice(); // Maker's price governs

                // Update remaining quantities
                buyOrder.setRemainingQuantity(buyOrder.getRemainingQuantity().subtract(matchQty));
                restingAsk.setRemainingQuantity(restingAsk.getRemainingQuantity().subtract(matchQty));

                totalTradesCount++;
                lastTradedPrice = matchPrice;

                String tradeId = "trd_" + UUID.randomUUID().toString().substring(0, 8);
                TradeExecution trade = TradeExecution.create(
                        tradeId,
                        buyOrder,
                        restingAsk,
                        symbol,
                        matchPrice,
                        matchQty,
                        OrderSide.BUY,
                        18
                );
                executions.add(trade);
                tradeHistory.add(trade);

                if (restingAsk.isFilled()) {
                    restingAsk.setStatus(OrderStatus.FILLED);
                    levelQueue.pollFirst();
                } else {
                    restingAsk.setStatus(OrderStatus.PARTIALLY_FILLED);
                }
            }

            if (levelQueue.isEmpty()) {
                askIterator.remove();
            }
        }

        // Finalize incoming buy order status
        if (buyOrder.isFilled()) {
            buyOrder.setStatus(OrderStatus.FILLED);
        } else if (buyOrder.getType() == OrderType.IMMEDIATE_OR_CANCEL || buyOrder.getType() == OrderType.MARKET) {
            buyOrder.setStatus(buyOrder.getFilledQuantity().compareTo(BigDecimal.ZERO) > 0 
                    ? OrderStatus.PARTIALLY_FILLED : OrderStatus.CANCELLED);
            buyOrder.setRemainingQuantity(BigDecimal.ZERO); // Discard unfilled remainder
        } else {
            // Resting LIMIT order: place remaining quantity on the Bids book
            buyOrder.setStatus(buyOrder.getFilledQuantity().compareTo(BigDecimal.ZERO) > 0 
                    ? OrderStatus.PARTIALLY_FILLED : OrderStatus.PENDING);
            bids.computeIfAbsent(buyOrder.getPrice(), k -> new ArrayDeque<>()).addLast(buyOrder);
        }
    }

    private void matchSellOrder(LimitOrder sellOrder, List<TradeExecution> executions) {
        Iterator<Map.Entry<BigDecimal, Deque<LimitOrder>>> bidIterator = bids.entrySet().iterator();

        while (bidIterator.hasNext() && !sellOrder.isFilled()) {
            Map.Entry<BigDecimal, Deque<LimitOrder>> levelEntry = bidIterator.next();
            BigDecimal restingPrice = levelEntry.getKey();

            // Price limit check: For LIMIT/IOC/FOK orders, cannot match if resting price < sell limit price
            if (sellOrder.getPrice() != null && restingPrice.compareTo(sellOrder.getPrice()) < 0) {
                break; // Resting bids are too low
            }

            Deque<LimitOrder> levelQueue = levelEntry.getValue();
            while (!levelQueue.isEmpty() && !sellOrder.isFilled()) {
                LimitOrder restingBid = levelQueue.peekFirst();
                BigDecimal matchQty = sellOrder.getRemainingQuantity().min(restingBid.getRemainingQuantity());
                BigDecimal matchPrice = restingBid.getPrice(); // Maker's price governs

                sellOrder.setRemainingQuantity(sellOrder.getRemainingQuantity().subtract(matchQty));
                restingBid.setRemainingQuantity(restingBid.getRemainingQuantity().subtract(matchQty));

                totalTradesCount++;
                lastTradedPrice = matchPrice;

                String tradeId = "trd_" + UUID.randomUUID().toString().substring(0, 8);
                TradeExecution trade = TradeExecution.create(
                        tradeId,
                        restingBid,
                        sellOrder,
                        symbol,
                        matchPrice,
                        matchQty,
                        OrderSide.SELL,
                        16
                );
                executions.add(trade);
                tradeHistory.add(trade);

                if (restingBid.isFilled()) {
                    restingBid.setStatus(OrderStatus.FILLED);
                    levelQueue.pollFirst();
                } else {
                    restingBid.setStatus(OrderStatus.PARTIALLY_FILLED);
                }
            }

            if (levelQueue.isEmpty()) {
                bidIterator.remove();
            }
        }

        // Finalize incoming sell order status
        if (sellOrder.isFilled()) {
            sellOrder.setStatus(OrderStatus.FILLED);
        } else if (sellOrder.getType() == OrderType.IMMEDIATE_OR_CANCEL || sellOrder.getType() == OrderType.MARKET) {
            sellOrder.setStatus(sellOrder.getFilledQuantity().compareTo(BigDecimal.ZERO) > 0 
                    ? OrderStatus.PARTIALLY_FILLED : OrderStatus.CANCELLED);
            sellOrder.setRemainingQuantity(BigDecimal.ZERO); // Discard unfilled remainder
        } else {
            // Resting LIMIT order: place remaining quantity on the Asks book
            sellOrder.setStatus(sellOrder.getFilledQuantity().compareTo(BigDecimal.ZERO) > 0 
                    ? OrderStatus.PARTIALLY_FILLED : OrderStatus.PENDING);
            asks.computeIfAbsent(sellOrder.getPrice(), k -> new ArrayDeque<>()).addLast(sellOrder);
        }
    }

    private boolean canCompletelyFill(LimitOrder order) {
        BigDecimal needed = order.getQuantity();
        BigDecimal available = BigDecimal.ZERO;

        if (order.getSide() == OrderSide.BUY) {
            for (Map.Entry<BigDecimal, Deque<LimitOrder>> entry : asks.entrySet()) {
                if (order.getPrice() != null && entry.getKey().compareTo(order.getPrice()) > 0) {
                    break;
                }
                for (LimitOrder o : entry.getValue()) {
                    available = available.add(o.getRemainingQuantity());
                    if (available.compareTo(needed) >= 0) return true;
                }
            }
        } else {
            for (Map.Entry<BigDecimal, Deque<LimitOrder>> entry : bids.entrySet()) {
                if (order.getPrice() != null && entry.getKey().compareTo(order.getPrice()) < 0) {
                    break;
                }
                for (LimitOrder o : entry.getValue()) {
                    available = available.add(o.getRemainingQuantity());
                    if (available.compareTo(needed) >= 0) return true;
                }
            }
        }

        return available.compareTo(needed) >= 0;
    }

    /**
     * Cancels a pending order in the book.
     */
    public boolean cancelOrder(String orderId) {
        rwLock.writeLock().lock();
        try {
            LimitOrder order = orderLookup.get(orderId);
            if (order == null || order.isFilled() || order.getStatus() == OrderStatus.CANCELLED) {
                return false;
            }

            NavigableMap<BigDecimal, Deque<LimitOrder>> targetBook = 
                    order.getSide() == OrderSide.BUY ? bids : asks;

            Deque<LimitOrder> queue = targetBook.get(order.getPrice());
            if (queue != null) {
                queue.removeIf(o -> o.getOrderId().equals(orderId));
                if (queue.isEmpty()) {
                    targetBook.remove(order.getPrice());
                }
            }

            order.setStatus(OrderStatus.CANCELLED);
            return true;
        } finally {
            rwLock.writeLock().unlock();
        }
    }

    /**
     * Generates a snapshot of the L2 Order Book depth ladder (top 10 levels).
     */
    public OrderBookDepth getDepth(int maxLevels) {
        rwLock.readLock().lock();
        try {
            List<OrderBookLevel> bidLevels = new ArrayList<>();
            BigDecimal cumBidVol = BigDecimal.ZERO;
            int count = 0;
            for (Map.Entry<BigDecimal, Deque<LimitOrder>> entry : bids.entrySet()) {
                if (count++ >= maxLevels) break;
                BigDecimal price = entry.getKey();
                BigDecimal levelQty = BigDecimal.ZERO;
                int orderCount = 0;
                for (LimitOrder o : entry.getValue()) {
                    levelQty = levelQty.add(o.getRemainingQuantity());
                    orderCount++;
                }
                cumBidVol = cumBidVol.add(levelQty);
                bidLevels.add(new OrderBookLevel(price, levelQty, orderCount, cumBidVol));
            }

            List<OrderBookLevel> askLevels = new ArrayList<>();
            BigDecimal cumAskVol = BigDecimal.ZERO;
            count = 0;
            for (Map.Entry<BigDecimal, Deque<LimitOrder>> entry : asks.entrySet()) {
                if (count++ >= maxLevels) break;
                BigDecimal price = entry.getKey();
                BigDecimal levelQty = BigDecimal.ZERO;
                int orderCount = 0;
                for (LimitOrder o : entry.getValue()) {
                    levelQty = levelQty.add(o.getRemainingQuantity());
                    orderCount++;
                }
                cumAskVol = cumAskVol.add(levelQty);
                askLevels.add(new OrderBookLevel(price, levelQty, orderCount, cumAskVol));
            }

            BigDecimal bestBid = bids.isEmpty() ? BigDecimal.ZERO : bids.firstKey();
            BigDecimal bestAsk = asks.isEmpty() ? BigDecimal.ZERO : asks.firstKey();

            BigDecimal spread = BigDecimal.ZERO;
            BigDecimal spreadBps = BigDecimal.ZERO;
            BigDecimal midPrice = BigDecimal.ZERO;

            if (bestBid.compareTo(BigDecimal.ZERO) > 0 && bestAsk.compareTo(BigDecimal.ZERO) > 0) {
                spread = bestAsk.subtract(bestBid).max(BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
                midPrice = bestBid.add(bestAsk).divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP);
                if (midPrice.compareTo(BigDecimal.ZERO) > 0) {
                    spreadBps = spread.divide(midPrice, 6, RoundingMode.HALF_UP)
                            .multiply(BigDecimal.valueOf(10000))
                            .setScale(2, RoundingMode.HALF_UP);
                }
            } else if (bestBid.compareTo(BigDecimal.ZERO) > 0) {
                midPrice = bestBid;
            } else if (bestAsk.compareTo(BigDecimal.ZERO) > 0) {
                midPrice = bestAsk;
            }

            // Calculate VWAP over trade history
            BigDecimal vwap = calculateVwap();
            long avgLatency = totalOrdersSubmitted > 0 
                    ? cumulativeMatchingLatencyMicros / totalOrdersSubmitted : 18;

            return new OrderBookDepth(
                    symbol,
                    bidLevels,
                    askLevels,
                    spread,
                    spreadBps,
                    midPrice,
                    vwap,
                    lastTradedPrice,
                    totalOrdersSubmitted,
                    totalTradesCount,
                    avgLatency
            );
        } finally {
            rwLock.readLock().unlock();
        }
    }

    private BigDecimal calculateVwap() {
        if (tradeHistory.isEmpty()) {
            return lastTradedPrice.compareTo(BigDecimal.ZERO) > 0 ? lastTradedPrice : BigDecimal.valueOf(83.2500);
        }

        BigDecimal sumPv = BigDecimal.ZERO;
        BigDecimal sumV = BigDecimal.ZERO;

        synchronized (tradeHistory) {
            int startIdx = Math.max(0, tradeHistory.size() - 50);
            for (int i = startIdx; i < tradeHistory.size(); i++) {
                TradeExecution t = tradeHistory.get(i);
                sumPv = sumPv.add(t.price().multiply(t.quantity()));
                sumV = sumV.add(t.quantity());
            }
        }

        if (sumV.compareTo(BigDecimal.ZERO) == 0) {
            return lastTradedPrice;
        }

        return sumPv.divide(sumV, 4, RoundingMode.HALF_UP);
    }

    public List<TradeExecution> getRecentTrades(int limit) {
        synchronized (tradeHistory) {
            int size = tradeHistory.size();
            int from = Math.max(0, size - limit);
            List<TradeExecution> sublist = new ArrayList<>(tradeHistory.subList(from, size));
            Collections.reverse(sublist);
            return sublist;
        }
    }
}

package com.paypulse.payment.matching;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents an individual order in the Central Limit Order Book (CLOB).
 */
public class LimitOrder {
    private final String orderId;
    private final String traderId;
    private final String symbol;
    private final OrderSide side;
    private final OrderType type;
    private final BigDecimal price; // null for pure market orders, or limit price
    private final BigDecimal quantity;
    private BigDecimal remainingQuantity;
    private final long timestampNanos;
    private OrderStatus status;

    public LimitOrder(String orderId, String traderId, String symbol, OrderSide side, OrderType type,
                      BigDecimal price, BigDecimal quantity, long timestampNanos) {
        this.orderId = Objects.requireNonNull(orderId, "orderId cannot be null");
        this.traderId = traderId != null ? traderId : "SYSTEM";
        this.symbol = Objects.requireNonNull(symbol, "symbol cannot be null");
        this.side = Objects.requireNonNull(side, "side cannot be null");
        this.type = Objects.requireNonNull(type, "type cannot be null");
        this.price = price;
        this.quantity = Objects.requireNonNull(quantity, "quantity cannot be null");
        this.remainingQuantity = quantity;
        this.timestampNanos = timestampNanos;
        this.status = OrderStatus.PENDING;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getTraderId() {
        return traderId;
    }

    public String getSymbol() {
        return symbol;
    }

    public OrderSide getSide() {
        return side;
    }

    public OrderType getType() {
        return type;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public BigDecimal getRemainingQuantity() {
        return remainingQuantity;
    }

    public void setRemainingQuantity(BigDecimal remainingQuantity) {
        this.remainingQuantity = remainingQuantity;
    }

    public long getTimestampNanos() {
        return timestampNanos;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public BigDecimal getFilledQuantity() {
        return quantity.subtract(remainingQuantity);
    }

    public boolean isFilled() {
        return remainingQuantity.compareTo(BigDecimal.ZERO) <= 0;
    }
}

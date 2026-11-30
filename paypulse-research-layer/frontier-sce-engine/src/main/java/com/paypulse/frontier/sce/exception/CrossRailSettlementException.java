package com.paypulse.frontier.sce.exception;

public class CrossRailSettlementException extends RuntimeException {
    public CrossRailSettlementException(String message) {
        super(message);
    }

    public CrossRailSettlementException(String message, Throwable cause) {
        super(message, cause);
    }
}

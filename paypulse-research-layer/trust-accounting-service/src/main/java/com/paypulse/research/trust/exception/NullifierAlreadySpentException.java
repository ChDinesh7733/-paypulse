package com.paypulse.research.trust.exception;

public class NullifierAlreadySpentException extends RuntimeException {
    private final String nullifierHash;

    public NullifierAlreadySpentException(String nullifierHash) {
        super("Nullifier has already been spent. Replay attack or double-spend detected: " + nullifierHash);
        this.nullifierHash = nullifierHash;
    }

    public String getNullifierHash() {
        return nullifierHash;
    }
}

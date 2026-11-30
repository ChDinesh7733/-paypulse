package com.paypulse.research.batch.exception;

public class InvalidMerkleProofException extends RuntimeException {
    public InvalidMerkleProofException(String message) {
        super(message);
    }
}

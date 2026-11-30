package com.paypulse.research.rollback.exception;

public class PolicyNotFoundException extends RuntimeException {
    public PolicyNotFoundException(String policyId) {
        super("Governance policy not found with ID: " + policyId);
    }
}

package com.paypulse.research.trust.exception;

public class PropertyNotFoundException extends RuntimeException {
    public PropertyNotFoundException(String propertyId) {
        super("Trust property not found with ID: " + propertyId);
    }
}

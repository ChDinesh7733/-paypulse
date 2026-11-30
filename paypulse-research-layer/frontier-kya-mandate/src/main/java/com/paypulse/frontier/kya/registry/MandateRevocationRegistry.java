package com.paypulse.frontier.kya.registry;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory high-speed Certificate Revocation List (CRL) for KYA mandates.
 * Provides O(1) lookup during high-throughput payment settlement.
 */
@Slf4j
@Component
public class MandateRevocationRegistry {

    private final Set<String> revokedMandates = ConcurrentHashMap.newKeySet();

    public void revoke(String mandateId) {
        revokedMandates.add(mandateId);
        log.warn("Mandate [{}] added to Revocation Registry. All downstream delegations are immediately voided.", mandateId);
    }

    public boolean isRevoked(String mandateId) {
        return mandateId != null && revokedMandates.contains(mandateId);
    }

    public void clearRevocation(String mandateId) {
        revokedMandates.remove(mandateId);
    }

    public int size() {
        return revokedMandates.size();
    }
}

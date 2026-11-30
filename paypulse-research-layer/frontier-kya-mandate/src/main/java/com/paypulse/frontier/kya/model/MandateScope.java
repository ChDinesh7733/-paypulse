package com.paypulse.frontier.kya.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Bounds and permissions conferred upon an agent.
 * Enforces monotonic attenuation: sub-delegations can only narrow or match parent permissions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MandateScope implements Serializable {

    private String currency;
    private BigDecimal maxSingleAmount;
    private BigDecimal cumulativeCap;

    @Builder.Default
    private List<String> allowedMccList = new ArrayList<>();

    /**
     * Verifies that this scope is a strict or equal sub-set (attenuation) of the parent scope.
     * Prevents privilege escalation.
     */
    public boolean isAttenuatedFrom(MandateScope parent) {
        if (parent == null) return true;

        // Currency must strictly match
        if (this.currency != null && !this.currency.equalsIgnoreCase(parent.getCurrency())) {
            return false;
        }

        // Single transaction amount must be <= parent limit
        if (this.maxSingleAmount != null && parent.getMaxSingleAmount() != null) {
            if (this.maxSingleAmount.compareTo(parent.getMaxSingleAmount()) > 0) {
                return false;
            }
        }

        // Cumulative cap must be <= parent cumulative cap
        if (this.cumulativeCap != null && parent.getCumulativeCap() != null) {
            if (this.cumulativeCap.compareTo(parent.getCumulativeCap()) > 0) {
                return false;
            }
        }

        // Allowed MCC codes in child must be a subset of parent's allowed MCCs
        if (parent.getAllowedMccList() != null && !parent.getAllowedMccList().isEmpty()) {
            if (this.allowedMccList == null || this.allowedMccList.isEmpty()) {
                return false; // Cannot expand to any/unrestricted if parent is restricted
            }
            if (!parent.getAllowedMccList().containsAll(this.allowedMccList)) {
                return false; // Child specified an MCC not authorized by parent
            }
        }

        return true;
    }
}

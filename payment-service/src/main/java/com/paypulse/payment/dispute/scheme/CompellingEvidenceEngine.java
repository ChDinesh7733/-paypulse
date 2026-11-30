package com.paypulse.payment.dispute.scheme;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Evaluates Visa Compelling Evidence 3.0 (CE 3.0) and Mastercard First-Party Trust criteria.
 * Enforces the rule: >= 2 prior undisputed transactions between 120-365 days old with >= 2 matching data elements.
 */
@Component
public class CompellingEvidenceEngine {

    public record EvaluationResult(
            boolean qualified,
            int matchScore,
            List<String> matchedElements,
            String qualificationSummary
    ) {}

    public EvaluationResult evaluate(DisputeCase disputeCase) {
        if (!disputeCase.getReasonCode().isCe30Eligible()) {
            return new EvaluationResult(
                    false,
                    0,
                    List.of(),
                    "Reason code " + disputeCase.getReasonCode().getCode() + " is not eligible for CE 3.0 deflection."
            );
        }

        List<CompellingEvidenceRecord> history = disputeCase.getHistoricalEvidence();
        if (history == null || history.size() < 2) {
            return new EvaluationResult(
                    false,
                    25,
                    List.of(),
                    "Insufficient historical transactions. Mandates >= 2 qualifying undisputed transactions (found " + (history == null ? 0 : history.size()) + ")."
            );
        }

        // Count eligible historical transactions (undisputed and >= 120 days prior)
        long validHistoricalCount = history.stream()
                .filter(CompellingEvidenceRecord::undisputed)
                .filter(h -> h.daysPrior() >= 120 && h.daysPrior() <= 365)
                .count();

        if (validHistoricalCount < 2) {
            return new EvaluationResult(
                    false,
                    40,
                    List.of(),
                    "Qualifying transactions must be undisputed and between 120 and 365 days old. Valid found: " + validHistoricalCount
            );
        }

        // Check matching data elements across historical transactions
        Set<String> matchedElements = new HashSet<>();
        boolean ipMatches = false;
        boolean deviceMatches = false;
        boolean shippingMatches = false;
        boolean emailMatches = false;

        for (CompellingEvidenceRecord h : history) {
            if (disputeCase.getDisputedIpAddress() != null && disputeCase.getDisputedIpAddress().equalsIgnoreCase(h.ipAddress())) {
                ipMatches = true;
            }
            if (disputeCase.getDisputedDeviceFingerprint() != null && disputeCase.getDisputedDeviceFingerprint().equalsIgnoreCase(h.deviceFingerprint())) {
                deviceMatches = true;
            }
            if (disputeCase.getDisputedShippingAddress() != null && disputeCase.getDisputedShippingAddress().equalsIgnoreCase(h.shippingAddress())) {
                shippingMatches = true;
            }
            if (disputeCase.getDisputedCustomerEmail() != null && disputeCase.getDisputedCustomerEmail().equalsIgnoreCase(h.customerEmail())) {
                emailMatches = true;
            }
        }

        if (ipMatches) matchedElements.add("IP_ADDRESS");
        if (deviceMatches) matchedElements.add("DEVICE_FINGERPRINT");
        if (shippingMatches) matchedElements.add("SHIPPING_ADDRESS");
        if (emailMatches) matchedElements.add("CUSTOMER_EMAIL");

        List<String> matchedList = new ArrayList<>(matchedElements);
        boolean qualified = matchedList.size() >= 2;
        int score = qualified ? Math.min(98, 70 + (matchedList.size() * 10)) : (matchedList.size() * 20);

        String summary = qualified
                ? "CE 3.0 QUALIFIED: " + matchedList.size() + " data elements matched (" + String.join(", ", matchedList) + ") across " + validHistoricalCount + " prior undisputed transactions. Liability shifts back to issuer."
                : "CE 3.0 DISQUALIFIED: Only " + matchedList.size() + " element(s) matched. At least 2 distinct core elements required.";

        disputeCase.setCe30Eligible(qualified);
        disputeCase.setCe30MatchScore(score);
        disputeCase.setMatchedDataElements(matchedList);

        return new EvaluationResult(qualified, score, matchedList, summary);
    }
}

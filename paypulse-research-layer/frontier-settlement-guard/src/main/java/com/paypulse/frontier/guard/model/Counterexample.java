package com.paypulse.frontier.guard.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Concrete mathematical counterexample returned when a financial invariant is violated.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Counterexample {
    private InvariantType violatedInvariant;
    private String humanReadableSummary;
    private BigDecimal deltaDiscrepancy;
    private String offendingAccount;
    private BigDecimal actualValue;
    private BigDecimal permittedBound;
    private Map<String, Object> solverVariableModel;
}

package com.paypulse.frontier.guard.solver;

import com.paypulse.frontier.guard.model.GuardRequest;
import com.paypulse.frontier.guard.model.InvariantType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Generates canonical SMT-LIB2 scripts under QF_LRA (Quantifier-Free Linear Real Arithmetic).
 * This output can be directly evaluated by Z3, CVC5, or MathSAT.
 */
@Component
public class SmtFormulaBuilder {

    public String buildSmtLib2Script(GuardRequest request, List<InvariantType> invariants) {
        StringBuilder sb = new StringBuilder();

        sb.append("; ==============================================================================\n");
        sb.append("; PayPulse Frontier Lab - Formal Settlement Specification (SMT-LIB2)\n");
        sb.append("; Logic: QF_LRA (Quantifier-Free Linear Real Arithmetic)\n");
        sb.append("; Transaction ID: ").append(request.getTransactionId()).append("\n");
        sb.append("; ==============================================================================\n");
        sb.append("(set-logic QF_LRA)\n");
        sb.append("(set-info :source \"PayPulse Settlement Guard\")\n\n");

        // Declare variables
        sb.append("; --- State Variables ---\n");
        sb.append("(declare-const sender_init Real)\n");
        sb.append("(declare-const receiver_init Real)\n");
        sb.append("(declare-const gross_amount Real)\n");
        sb.append("(declare-const fee_amount Real)\n");
        sb.append("(declare-const sender_post Real)\n");
        sb.append("(declare-const receiver_post Real)\n\n");

        // Assert concrete initial values
        sb.append("; --- Initial Values ---\n");
        sb.append("(assert (= sender_init ").append(formatReal(request.getSenderInitialBalance())).append("))\n");
        sb.append("(assert (= receiver_init ").append(formatReal(request.getReceiverInitialBalance())).append("))\n");
        sb.append("(assert (= gross_amount ").append(formatReal(request.getGrossAmount())).append("))\n");
        sb.append("(assert (= fee_amount ").append(formatReal(request.getFeeAmount())).append("))\n\n");

        // State transition relations
        sb.append("; --- State Transitions ---\n");
        sb.append("(assert (= sender_post (- sender_init (+ gross_amount fee_amount))))\n");
        sb.append("(assert (= receiver_post (+ receiver_init gross_amount)))\n\n");

        // Formulate the violation conditions (Negation of Safety Invariants)
        sb.append("; --- Negation of Safety Invariants (Seeking Violation Model) ---\n");
        sb.append("(assert (or\n");

        if (invariants.contains(InvariantType.CONSERVATION_OF_MONEY)) {
            sb.append("  ; Violation: Money is created or destroyed\n");
            sb.append("  (not (= (+ sender_post receiver_post fee_amount) (+ sender_init receiver_init)))\n");
        }

        if (invariants.contains(InvariantType.SOLVENCY_NO_OVERDRAFT)) {
            sb.append("  ; Violation: Sender account is overdrawn\n");
            sb.append("  (< sender_post 0.0)\n");
        }

        if (invariants.contains(InvariantType.MANDATE_SPENDING_CAP)) {
            if (request.getSingleMandateCap() != null) {
                sb.append("  ; Violation: Amount exceeds single transaction mandate cap\n");
                sb.append("  (> gross_amount ").append(formatReal(request.getSingleMandateCap())).append(")\n");
            }
            if (request.getDailyMandateCap() != null) {
                BigDecimal spent = request.getDailyCumulativeSpent() != null ? request.getDailyCumulativeSpent() : BigDecimal.ZERO;
                sb.append("  ; Violation: Total spent exceeds daily mandate cap\n");
                sb.append("  (> (+ gross_amount ").append(formatReal(spent)).append(") ").append(formatReal(request.getDailyMandateCap())).append(")\n");
            }
        }

        sb.append("))\n\n");
        sb.append("(check-sat)\n");
        sb.append("(get-model)\n");

        return sb.toString();
    }

    private String formatReal(BigDecimal value) {
        if (value == null) return "0.0";
        String s = value.toPlainString();
        return s.contains(".") ? s : s + ".0";
    }
}

package com.paypulse.research.tla.engine;

import com.paypulse.research.tla.exception.InvalidStateTransitionException;
import com.paypulse.research.tla.exception.TlaInvariantViolationException;
import com.paypulse.research.tla.model.enums.PaymentAction;
import com.paypulse.research.tla.model.enums.PaymentState;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Honest Reference Payment State Machine Engine.
 * 
 * Directly conforms to the formal mathematical specification in PaymentLifecycle.tla.
 * Enforces all 8 safety invariants and mathematical balance conservation.
 */
@Component
public class PaymentStateMachineEngine {

    private static final Logger log = LoggerFactory.getLogger(PaymentStateMachineEngine.class);

    private static final Set<PaymentState> TERMINAL_STATES = Set.of(
            PaymentState.FAILED,
            PaymentState.REFUNDED,
            PaymentState.CHARGEBACK
    );

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MachineState {
        private PaymentState state;
        private BigDecimal debtorBalance;
        private BigDecimal creditorBalance;
        private BigDecimal escrowBalance;
        private BigDecimal amount;
        private BigDecimal initialTotalBalance;
        private boolean authExpired;
        private int captureCount;
        private boolean settledOnce;
        private boolean failedOnce;
    }

    public MachineState executeTransition(MachineState current, PaymentAction action) {
        log.debug("[TLA_STATE_TRANSITION_START] Current State: {}, Action: {}", current.getState(), action);

        // Pre-Transition Invariant Audit
        auditSafetyInvariants(current, "PRE_TRANSITION");

        // 1. Terminal Finality Invariant Check
        if (TERMINAL_STATES.contains(current.getState())) {
            throw new TlaInvariantViolationException(
                    "InvTerminalFinality",
                    String.format("State [%s] is terminal and cannot transition under action [%s]", current.getState(), action)
            );
        }

        PaymentState nextState;
        BigDecimal nextDebtor = current.getDebtorBalance();
        BigDecimal nextCreditor = current.getCreditorBalance();
        BigDecimal nextEscrow = current.getEscrowBalance();
        boolean nextAuthExpired = current.isAuthExpired();
        int nextCaptureCount = current.getCaptureCount();
        boolean nextSettledOnce = current.isSettledOnce();
        boolean nextFailedOnce = current.isFailedOnce();

        switch (action) {
            case AUTHORIZE -> {
                if (current.getState() != PaymentState.INIT) {
                    throw new InvalidStateTransitionException("AUTHORIZE only valid from INIT, was: " + current.getState());
                }
                if (current.getDebtorBalance().compareTo(current.getAmount()) < 0) {
                    throw new TlaInvariantViolationException("InvNonNegativeBalances", "Insufficient debtor funds to authorize");
                }
                nextState = PaymentState.AUTHORIZED;
                nextDebtor = nextDebtor.subtract(current.getAmount());
                nextEscrow = nextEscrow.add(current.getAmount());
            }

            case EXPIRE_AUTH -> {
                if (current.getState() != PaymentState.AUTHORIZED) {
                    throw new InvalidStateTransitionException("EXPIRE_AUTH only valid from AUTHORIZED, was: " + current.getState());
                }
                nextState = PaymentState.FAILED;
                nextAuthExpired = true;
                nextFailedOnce = true;
                nextEscrow = nextEscrow.subtract(current.getAmount());
                nextDebtor = nextDebtor.add(current.getAmount());
            }

            case CAPTURE -> {
                if (current.getState() != PaymentState.AUTHORIZED) {
                    throw new InvalidStateTransitionException("CAPTURE only valid from AUTHORIZED, was: " + current.getState());
                }
                if (current.isAuthExpired()) {
                    throw new TlaInvariantViolationException("InvAuthExpiryInvariance", "Cannot capture an expired authorization");
                }
                if (current.getCaptureCount() >= 1) {
                    throw new TlaInvariantViolationException("InvNoDoubleCapture", "Payment has already been captured");
                }
                nextState = PaymentState.CAPTURED;
                nextCaptureCount = current.getCaptureCount() + 1;
            }

            case SETTLE -> {
                if (current.getState() != PaymentState.CAPTURED) {
                    throw new InvalidStateTransitionException("SETTLE only valid from CAPTURED, was: " + current.getState());
                }
                if (current.isFailedOnce()) {
                    throw new TlaInvariantViolationException("InvNoSettleAfterFail", "Cannot settle a payment that previously failed");
                }
                nextState = PaymentState.SETTLED;
                nextSettledOnce = true;
                nextEscrow = nextEscrow.subtract(current.getAmount());
                nextCreditor = nextCreditor.add(current.getAmount());
            }

            case FAIL -> {
                if (current.getState() != PaymentState.INIT) {
                    throw new InvalidStateTransitionException("FAIL only valid from INIT, was: " + current.getState());
                }
                nextState = PaymentState.FAILED;
                nextFailedOnce = true;
            }

            case REFUND -> {
                if (current.getState() != PaymentState.SETTLED) {
                    throw new InvalidStateTransitionException("REFUND only valid from SETTLED, was: " + current.getState());
                }
                if (current.getCaptureCount() != 1) {
                    throw new TlaInvariantViolationException("InvNoRefundWithoutCapture", "Cannot refund without a prior capture");
                }
                if (current.getCreditorBalance().compareTo(current.getAmount()) < 0) {
                    throw new TlaInvariantViolationException("InvNonNegativeBalances", "Insufficient creditor balance to refund");
                }
                nextState = PaymentState.REFUNDED;
                nextCreditor = nextCreditor.subtract(current.getAmount());
                nextDebtor = nextDebtor.add(current.getAmount());
            }

            case CHARGEBACK -> {
                if (current.getState() != PaymentState.SETTLED) {
                    throw new InvalidStateTransitionException("CHARGEBACK only valid from SETTLED, was: " + current.getState());
                }
                if (current.getCaptureCount() != 1) {
                    throw new TlaInvariantViolationException("InvNoRefundWithoutCapture", "Cannot chargeback without prior capture");
                }
                nextState = PaymentState.CHARGEBACK;
                nextCreditor = nextCreditor.subtract(current.getAmount());
                nextDebtor = nextDebtor.add(current.getAmount());
            }

            default -> throw new IllegalArgumentException("Unknown payment action: " + action);
        }

        MachineState postState = MachineState.builder()
                .state(nextState)
                .debtorBalance(nextDebtor)
                .creditorBalance(nextCreditor)
                .escrowBalance(nextEscrow)
                .amount(current.getAmount())
                .initialTotalBalance(current.getInitialTotalBalance())
                .authExpired(nextAuthExpired)
                .captureCount(nextCaptureCount)
                .settledOnce(nextSettledOnce)
                .failedOnce(nextFailedOnce)
                .build();

        // Post-Transition Invariant Audit
        auditSafetyInvariants(postState, "POST_TRANSITION");

        log.info("[TLA_TRANSITION_SUCCESS] {} -> {} via action {}", current.getState(), postState.getState(), action);
        return postState;
    }

    public void auditSafetyInvariants(MachineState state, String phase) {
        // Invariant 1: No Double Capture
        if (state.getCaptureCount() > 1) {
            throw new TlaInvariantViolationException("InvNoDoubleCapture", "captureCount > 1 (" + state.getCaptureCount() + ")");
        }

        // Invariant 2: No Refund Without Prior Capture
        if (state.getState() == PaymentState.REFUNDED && state.getCaptureCount() != 1) {
            throw new TlaInvariantViolationException("InvNoRefundWithoutCapture", "State is REFUNDED but captureCount is " + state.getCaptureCount());
        }

        // Invariant 3: No Settlement After Failure
        if (state.isFailedOnce() && state.getState() == PaymentState.SETTLED) {
            throw new TlaInvariantViolationException("InvNoSettleAfterFail", "Payment in SETTLED state but failedOnce flag is true");
        }

        // Invariant 4: Balance Conservation Law (Net Zero Financial Drift)
        BigDecimal total = state.getDebtorBalance()
                .add(state.getCreditorBalance())
                .add(state.getEscrowBalance());
        if (total.compareTo(state.getInitialTotalBalance()) != 0) {
            throw new TlaInvariantViolationException(
                    "InvBalanceConservation",
                    String.format("Sum of balances (%s) does not match initial balance (%s)", total, state.getInitialTotalBalance())
            );
        }

        // Invariant 5: Authorization Expiry Invariance
        if (state.isAuthExpired() && state.getState() == PaymentState.CAPTURED) {
            throw new TlaInvariantViolationException("InvAuthExpiryInvariance", "authExpired is true but state is CAPTURED");
        }

        // Invariant 6: Non-Negative Ledger Balances
        if (state.getDebtorBalance().compareTo(BigDecimal.ZERO) < 0 ||
                state.getCreditorBalance().compareTo(BigDecimal.ZERO) < 0 ||
                state.getEscrowBalance().compareTo(BigDecimal.ZERO) < 0) {
            throw new TlaInvariantViolationException(
                    "InvNonNegativeBalances",
                    String.format("Negative balance detected: Debtor=%s, Creditor=%s, Escrow=%s",
                            state.getDebtorBalance(), state.getCreditorBalance(), state.getEscrowBalance())
            );
        }

        // Invariant 7: Amount positivity
        if (state.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new TlaInvariantViolationException("InvPositiveAmount", "Payment amount must be strictly positive: " + state.getAmount());
        }
    }
}

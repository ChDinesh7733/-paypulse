package com.paypulse.frontier.tla.engine;

import com.paypulse.frontier.tla.model.FormalHold;
import com.paypulse.frontier.tla.model.HoldState;
import com.paypulse.frontier.tla.model.HoldTransitionAction;
import com.paypulse.frontier.tla.model.HoldTransitionVerdict;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/**
 * Machine-checked hold lifecycle state machine.
 * Enforces the formal preconditions, transition relations, and invariants
 * specified in HoldLifecycle.tla.
 */
@Slf4j
@Component
public class MachineCheckedHoldStateMachine {

    public HoldTransitionVerdict transition(
            FormalHold hold,
            HoldTransitionAction action,
            BigDecimal amount
    ) {
        long start = System.nanoTime();
        HoldState prevState = hold.getState();
        BigDecimal delta = amount != null ? amount : BigDecimal.ZERO;

        // Terminal State Check: No transition allowed from terminal states
        if (prevState.isTerminal()) {
            return reject(hold, action, prevState, prevState, delta,
                    "Terminal state violation: Cannot execute action [" + action + "] on terminal hold in state [" + prevState + "]", start);
        }

        switch (action) {
            case CAPTURE_PARTIAL:
                return executeCapturePartial(hold, delta, start);
            case CAPTURE_FINAL:
                return executeCaptureFinal(hold, delta, start);
            case RELEASE:
                return executeRelease(hold, start);
            case EXPIRE:
                return executeExpire(hold, start);
            default:
                return reject(hold, action, prevState, prevState, delta, "Unsupported transition action: " + action, start);
        }
    }

    private HoldTransitionVerdict executeCapturePartial(FormalHold hold, BigDecimal amount, long start) {
        HoldState prevState = hold.getState();

        // Guard 1: amount must be strictly positive
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return reject(hold, HoldTransitionAction.CAPTURE_PARTIAL, prevState, prevState, amount,
                    "Partial capture amount must be strictly positive", start);
        }

        // Guard 2: Total capture must be strictly less than authorized amount for partial capture
        BigDecimal projectedCaptured = hold.getCapturedAmount().add(amount);
        if (projectedCaptured.compareTo(hold.getAuthorizedAmount()) >= 0) {
            return reject(hold, HoldTransitionAction.CAPTURE_PARTIAL, prevState, prevState, amount,
                    "TLA+ Guard breached: Partial capture would equal or exceed authorized limit ("
                            + projectedCaptured + " >= " + hold.getAuthorizedAmount() + "). Use CaptureFinal instead.", start);
        }

        // State Transition:
        hold.setState(HoldState.PARTIALLY_CAPTURED);
        hold.setCapturedAmount(projectedCaptured);
        hold.setRemainingEscrowAmount(hold.getRemainingEscrowAmount().subtract(amount));
        hold.setUpdatedAt(Instant.now());

        return verifyAndBuildVerdict(hold, HoldTransitionAction.CAPTURE_PARTIAL, prevState, HoldState.PARTIALLY_CAPTURED, amount, start);
    }

    private HoldTransitionVerdict executeCaptureFinal(FormalHold hold, BigDecimal amount, long start) {
        HoldState prevState = hold.getState();

        // Guard 1: amount must be positive
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return reject(hold, HoldTransitionAction.CAPTURE_FINAL, prevState, prevState, amount,
                    "Final capture amount must be strictly positive", start);
        }

        // Guard 2: Total capture must not exceed authorized amount
        BigDecimal projectedCaptured = hold.getCapturedAmount().add(amount);
        if (projectedCaptured.compareTo(hold.getAuthorizedAmount()) > 0) {
            return reject(hold, HoldTransitionAction.CAPTURE_FINAL, prevState, prevState, amount,
                    "TLA+ Guard breached (NoOverCapture): Total capture (" + projectedCaptured
                            + ") exceeds authorized limit (" + hold.getAuthorizedAmount() + ")", start);
        }

        // Guard 3: amount cannot exceed remaining held escrow
        if (amount.compareTo(hold.getRemainingEscrowAmount()) > 0) {
            return reject(hold, HoldTransitionAction.CAPTURE_FINAL, prevState, prevState, amount,
                    "Final capture amount (" + amount + ") exceeds remaining escrow (" + hold.getRemainingEscrowAmount() + ")", start);
        }

        // State Transition:
        // Remaining uncaptured escrow is released back to available balance!
        BigDecimal uncapturedRemainder = hold.getRemainingEscrowAmount().subtract(amount);
        hold.setAvailableCustomerBalance(hold.getAvailableCustomerBalance().add(uncapturedRemainder));
        hold.setCapturedAmount(projectedCaptured);
        hold.setRemainingEscrowAmount(BigDecimal.ZERO);
        hold.setState(HoldState.FULLY_CAPTURED);
        hold.setUpdatedAt(Instant.now());

        return verifyAndBuildVerdict(hold, HoldTransitionAction.CAPTURE_FINAL, prevState, HoldState.FULLY_CAPTURED, amount, start);
    }

    private HoldTransitionVerdict executeRelease(FormalHold hold, long start) {
        HoldState prevState = hold.getState();

        // State Transition:
        // Entire remaining escrow returned to available balance
        BigDecimal escrowToReturn = hold.getRemainingEscrowAmount();
        hold.setAvailableCustomerBalance(hold.getAvailableCustomerBalance().add(escrowToReturn));
        hold.setRemainingEscrowAmount(BigDecimal.ZERO);
        hold.setState(HoldState.RELEASED);
        hold.setUpdatedAt(Instant.now());

        return verifyAndBuildVerdict(hold, HoldTransitionAction.RELEASE, prevState, HoldState.RELEASED, escrowToReturn, start);
    }

    private HoldTransitionVerdict executeExpire(FormalHold hold, long start) {
        HoldState prevState = hold.getState();

        // State Transition:
        BigDecimal escrowToReturn = hold.getRemainingEscrowAmount();
        hold.setAvailableCustomerBalance(hold.getAvailableCustomerBalance().add(escrowToReturn));
        hold.setRemainingEscrowAmount(BigDecimal.ZERO);
        hold.setState(HoldState.EXPIRED);
        hold.setUpdatedAt(Instant.now());

        return verifyAndBuildVerdict(hold, HoldTransitionAction.EXPIRE, prevState, HoldState.EXPIRED, escrowToReturn, start);
    }

    /**
     * Machine-checks all TLA+ invariants post-transition.
     */
    private HoldTransitionVerdict verifyAndBuildVerdict(
            FormalHold hold,
            HoldTransitionAction action,
            HoldState fromState,
            HoldState toState,
            BigDecimal delta,
            long startNano
    ) {
        // Invariant 1: Balance Preservation: Available + Escrow + Captured == Initial Balance
        BigDecimal totalAccountCapital = hold.getAvailableCustomerBalance()
                .add(hold.getRemainingEscrowAmount())
                .add(hold.getCapturedAmount());
        boolean balancePreserved = totalAccountCapital.compareTo(hold.getInitialCustomerBalance()) == 0;

        // Invariant 2: No Over-Capture: Captured <= Authorized
        boolean noOverCapture = hold.getCapturedAmount().compareTo(hold.getAuthorizedAmount()) <= 0;

        // Invariant 3: Terminal State Integrity: if terminal, remaining escrow == 0
        boolean terminalIntegrity = !toState.isTerminal() || hold.getRemainingEscrowAmount().compareTo(BigDecimal.ZERO) == 0;

        boolean allInvariantsHold = balancePreserved && noOverCapture && terminalIntegrity;

        double elapsedMs = (System.nanoTime() - startNano) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        if (!allInvariantsHold) {
            log.error("CRITICAL FORMAL INVARIANT VIOLATED! Hold [{}], Action [{}], BalancePreserved={}, NoOverCapture={}, TerminalIntegrity={}",
                    hold.getHoldId(), action, balancePreserved, noOverCapture, terminalIntegrity);
        }

        return HoldTransitionVerdict.builder()
                .holdId(hold.getHoldId())
                .action(action)
                .previousState(fromState)
                .newState(toState)
                .deltaAmount(delta)
                .transitionAllowed(allInvariantsHold)
                .balancePreservationProved(balancePreserved)
                .noOverCaptureProved(noOverCapture)
                .rejectionReason(allInvariantsHold ? null : "Formal TLA+ invariant breach detected")
                .evaluationLatencyMs(elapsedMs)
                .evaluatedAt(Instant.now())
                .build();
    }

    private HoldTransitionVerdict reject(
            FormalHold hold,
            HoldTransitionAction action,
            HoldState from,
            HoldState to,
            BigDecimal delta,
            String reason,
            long startNano
    ) {
        double elapsedMs = (System.nanoTime() - startNano) / 1_000_000.0;
        elapsedMs = BigDecimal.valueOf(elapsedMs).setScale(3, RoundingMode.HALF_UP).doubleValue();

        log.warn("Hold Transition REJECTED: Hold [{}], Action [{}], Reason: {}", hold.getHoldId(), action, reason);

        return HoldTransitionVerdict.builder()
                .holdId(hold.getHoldId())
                .action(action)
                .previousState(from)
                .newState(to)
                .deltaAmount(delta)
                .transitionAllowed(false)
                .balancePreservationProved(true)
                .noOverCaptureProved(true)
                .rejectionReason(reason)
                .evaluationLatencyMs(elapsedMs)
                .evaluatedAt(Instant.now())
                .build();
    }
}

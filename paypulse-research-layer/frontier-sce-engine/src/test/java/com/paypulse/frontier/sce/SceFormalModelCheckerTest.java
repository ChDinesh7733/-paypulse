package com.paypulse.frontier.sce;

import com.paypulse.frontier.sce.tla.SceFormalModelChecker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SCE Formal TLA+ State Machine Model Checking Tests")
class SceFormalModelCheckerTest {

    private final SceFormalModelChecker modelChecker = new SceFormalModelChecker();

    @Test
    @DisplayName("Should exhaustively verify SceStateMachine.tla invariants with 0 violations")
    void shouldVerifyAllTlaInvariants() {
        SceFormalModelChecker.ModelCheckingResult result = modelChecker.verifySceStateMachine();

        assertTrue(result.isVerificationPassed(), "Model checking must pass with zero violations");
        assertEquals(0, result.getInvariantViolations(), "Violations must be zero");
        assertTrue(result.getTotalStatesExplored() > 0, "Must explore reachable states");
        assertTrue(result.getTotalTransitionsChecked() > 0, "Must explore transitions");
        assertFalse(result.getVerifiedInvariants().isEmpty(), "Must list verified formal invariants");
        assertTrue(result.getMathematicalProofSummary().contains("Proved 0 invariant violations"));
    }
}

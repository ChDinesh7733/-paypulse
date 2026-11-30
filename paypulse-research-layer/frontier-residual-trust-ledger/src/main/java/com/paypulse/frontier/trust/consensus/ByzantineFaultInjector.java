package com.paypulse.frontier.trust.consensus;

import com.paypulse.frontier.trust.model.NodeId;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Simulates adversarial Byzantine behavior in the BFT consensus network.
 * Allows live injection and observation of fault isolation and trust penalties.
 */
@Component
public class ByzantineFaultInjector {

    public enum FaultType {
        NONE,
        EQUIVOCATION,          // Double-signs conflicting digests at same height
        SILENCE_DROP,          // Drops messages (simulated network partition / crash)
        CORRUPTED_SIGNATURE    // Sends invalid cryptographic signatures
    }

    @Getter
    @Setter
    public static class ActiveFault {
        private final NodeId targetNode;
        private final FaultType faultType;
        private final int roundsRemaining;

        public ActiveFault(NodeId targetNode, FaultType faultType, int roundsRemaining) {
            this.targetNode = targetNode;
            this.faultType = faultType;
            this.roundsRemaining = roundsRemaining;
        }
    }

    private final AtomicReference<ActiveFault> activeFault = new AtomicReference<>(
            new ActiveFault(null, FaultType.NONE, 0)
    );

    public void injectFault(NodeId targetNode, FaultType faultType, int rounds) {
        activeFault.set(new ActiveFault(targetNode, faultType, rounds));
    }

    public void clearFault() {
        activeFault.set(new ActiveFault(null, FaultType.NONE, 0));
    }

    public ActiveFault getActiveFault() {
        return activeFault.get();
    }

    public boolean isFaultActiveFor(NodeId node) {
        ActiveFault fault = activeFault.get();
        return fault.getTargetNode() == node && fault.getFaultType() != FaultType.NONE && fault.getRoundsRemaining() > 0;
    }

    public void decrementRound() {
        activeFault.updateAndGet(current -> {
            if (current.getRoundsRemaining() <= 1) {
                return new ActiveFault(null, FaultType.NONE, 0);
            }
            return new ActiveFault(current.getTargetNode(), current.getFaultType(), current.getRoundsRemaining() - 1);
        });
    }
}

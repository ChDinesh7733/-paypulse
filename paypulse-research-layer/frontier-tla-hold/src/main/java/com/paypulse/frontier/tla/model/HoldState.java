package com.paypulse.frontier.tla.model;

/**
 * Valid states of the two-phase authorization hold lifecycle corresponding to the TLA+ specification.
 */
public enum HoldState {
    AUTHORIZED,
    PARTIALLY_CAPTURED,
    FULLY_CAPTURED,
    RELEASED,
    EXPIRED;

    public boolean isTerminal() {
        return this == FULLY_CAPTURED || this == RELEASED || this == EXPIRED;
    }
}

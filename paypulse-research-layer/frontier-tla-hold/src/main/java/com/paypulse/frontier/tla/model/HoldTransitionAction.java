package com.paypulse.frontier.tla.model;

/**
 * State machine actions operating on formal holds.
 */
public enum HoldTransitionAction {
    AUTHORIZE,
    CAPTURE_PARTIAL,
    CAPTURE_FINAL,
    RELEASE,
    EXPIRE
}

package com.paypulse.frontier.gate.model;

public enum CommerceLayer {
    AGENT,      // Layer 1: Prompt, model version, tool call trace
    IDENTITY,   // Layer 2: W3C DID, verifiable credentials, delegation depth
    PROCESSOR,  // Layer 3: Payment authorization, reserve lock, rail dispatch
    RISK,       // Layer 4: Real-time fraud detection & dynamic hold insertion
    AUDIT       // Layer 5: Immutable cryptographic WORM receipts
}

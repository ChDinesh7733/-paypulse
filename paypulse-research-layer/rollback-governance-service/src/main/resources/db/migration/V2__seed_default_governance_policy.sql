-- ==============================================================================
-- PayPulse Research Layer - Stage B (F4: Risk-Bounded Rollback Governance)
-- Flyway Migration V2: Seed Default Governance Policy v1.0.0
-- ==============================================================================

INSERT INTO rollback_policies (
    policy_id, version, name, policy_yaml, is_active
) VALUES (
    'POLICY-GOV-V1',
    '1.0.0',
    'Institutional Agent & Settlement Rollback Governance Policy',
    'policyId: "POLICY-GOV-V1"
version: "1.0.0"
name: "Institutional Agent & Settlement Rollback Governance Policy"
allowedTriggerAuthorities:
  - "CLIENT"
  - "COUNTERPARTY"
  - "ESCROW_AGENT"
  - "ARBITRATOR"
  - "MULTI_SIG"
temporalBoundaries:
  maxRollbackWindowMs: 86400000
  coolingOffPeriodMs: 30000
rules:
  - ruleId: "RULE-NON-DELIVERY"
    eligibleCondition: "NON_DELIVERY"
    requiredEvidenceStandard: "SIGNED_ATTESTATION"
    outcomePathway: "AUTO_ROLLBACK"
  - ruleId: "RULE-DEADLINE-BREACH"
    eligibleCondition: "DEADLINE_BREACH"
    requiredEvidenceStandard: "TIMEOUT_PROOF"
    outcomePathway: "AUTO_ROLLBACK"
  - ruleId: "RULE-DELIVERED-UNSATISFACTORY"
    eligibleCondition: "DELIVERED_UNSATISFACTORY"
    requiredEvidenceStandard: "SIGNED_ATTESTATION"
    outcomePathway: "ADJUDICATION"
  - ruleId: "RULE-EQUIVOCATION"
    eligibleCondition: "EQUIVOCATION"
    requiredEvidenceStandard: "CRYPTOGRAPHIC_EVIDENCE_BUNDLE"
    outcomePathway: "ADJUDICATION"',
    TRUE
);

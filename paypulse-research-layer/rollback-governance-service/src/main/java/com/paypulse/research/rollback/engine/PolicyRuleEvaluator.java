package com.paypulse.research.rollback.engine;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.paypulse.research.rollback.model.enums.EvidenceStandard;
import com.paypulse.research.rollback.model.enums.OutcomePathway;
import com.paypulse.research.rollback.model.enums.RollbackCondition;
import com.paypulse.research.rollback.model.enums.TriggerAuthority;
import com.paypulse.research.rollback.model.policy.GovernancePolicyDefinition;
import com.paypulse.research.rollback.model.policy.PolicyRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.Optional;

/**
 * Executable 5-Dimension Rollback Governance Policy Rule Evaluator.
 * 
 * Evaluates submitted rollback claims against active versioned YAML policies:
 * Dimension 1: Trigger Authority
 * Dimension 2: Rollback-Eligible Condition
 * Dimension 3: Required Evidence Standard
 * Dimension 4: Temporal Boundaries (Window & Cooling-Off)
 * Dimension 5: Outcome Pathway (AUTO_ROLLBACK / ADJUDICATION / DENY)
 */
@Component
public class PolicyRuleEvaluator {

    private static final Logger log = LoggerFactory.getLogger(PolicyRuleEvaluator.class);
    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());
    private GovernancePolicyDefinition activePolicy;

    public PolicyRuleEvaluator() {
        loadDefaultPolicy();
    }

    private void loadDefaultPolicy() {
        try (InputStream is = getClass().getResourceAsStream("/policies/governance-policy-v1.yml")) {
            if (is != null) {
                this.activePolicy = yamlMapper.readValue(is, GovernancePolicyDefinition.class);
                log.info("[GOVERNANCE_POLICY_LOADED] ID: {}, Version: {}, Rules: {}",
                        activePolicy.getPolicyId(), activePolicy.getVersion(), activePolicy.getRules().size());
            } else {
                throw new IllegalStateException("Default governance policy YAML not found on classpath");
            }
        } catch (Exception e) {
            log.error("[POLICY_LOAD_FAILED] Could not load governance policy: {}", e.getMessage(), e);
            throw new IllegalStateException("Failed to parse governance policy", e);
        }
    }

    public GovernancePolicyDefinition getActivePolicy() {
        return activePolicy;
    }

    public EvaluationResult evaluate(
            TriggerAuthority authority,
            RollbackCondition condition,
            EvidenceStandard evidence,
            long elapsedSincePaymentMs
    ) {
        // Dimension 1: Trigger Authority Check
        if (!activePolicy.getAllowedTriggerAuthorities().contains(authority)) {
            return new EvaluationResult(
                    OutcomePathway.DENY,
                    "TRIGGER_AUTHORITY_UNAUTHORIZED",
                    "Trigger authority [" + authority + "] is not permitted under policy " + activePolicy.getPolicyId(),
                    null
            );
        }

        // Dimension 4: Temporal Boundary Check (Max Window)
        long maxWindow = activePolicy.getTemporalBoundaries().getMaxRollbackWindowMs();
        if (elapsedSincePaymentMs > maxWindow) {
            return new EvaluationResult(
                    OutcomePathway.DENY,
                    "TEMPORAL_WINDOW_EXPIRED",
                    String.format("Rollback request elapsed time %d ms exceeds maximum policy window %d ms",
                            elapsedSincePaymentMs, maxWindow),
                    null
            );
        }

        // Dimension 4: Temporal Boundary Check (Cooling-off Period)
        long coolingOff = activePolicy.getTemporalBoundaries().getCoolingOffPeriodMs();
        if (elapsedSincePaymentMs < coolingOff) {
            return new EvaluationResult(
                    OutcomePathway.DENY,
                    "COOLING_OFF_ACTIVE",
                    String.format("Rollback request elapsed time %d ms is within cooling-off period of %d ms",
                            elapsedSincePaymentMs, coolingOff),
                    null
            );
        }

        // Dimension 2 & 3: Match Condition & Required Evidence Standard
        Optional<PolicyRule> matchedRule = activePolicy.getRules().stream()
                .filter(r -> r.getEligibleCondition() == condition)
                .findFirst();

        if (matchedRule.isEmpty()) {
            return new EvaluationResult(
                    OutcomePathway.DENY,
                    "CONDITION_NOT_ELIGIBLE",
                    "Condition [" + condition + "] is not eligible for rollback under policy " + activePolicy.getPolicyId(),
                    null
            );
        }

        PolicyRule rule = matchedRule.get();
        if (rule.getRequiredEvidenceStandard() != evidence) {
            return new EvaluationResult(
                    OutcomePathway.DENY,
                    "EVIDENCE_STANDARD_UNSATISFIED",
                    String.format("Condition [%s] mandates evidence standard [%s], but provided [%s]",
                            condition, rule.getRequiredEvidenceStandard(), evidence),
                    rule.getRuleId()
            );
        }

        // Dimension 5: Return Mapped Outcome Pathway (AUTO_ROLLBACK or ADJUDICATION)
        return new EvaluationResult(
                rule.getOutcomePathway(),
                "POLICY_MATCHED",
                rule.getDescription(),
                rule.getRuleId()
        );
    }

    public record EvaluationResult(
            OutcomePathway pathway,
            String code,
            String narrative,
            String matchedRuleId
    ) {}
}

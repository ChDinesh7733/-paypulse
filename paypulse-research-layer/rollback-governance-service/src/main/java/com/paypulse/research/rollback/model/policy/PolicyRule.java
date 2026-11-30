package com.paypulse.research.rollback.model.policy;

import com.paypulse.research.rollback.model.enums.EvidenceStandard;
import com.paypulse.research.rollback.model.enums.OutcomePathway;
import com.paypulse.research.rollback.model.enums.RollbackCondition;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PolicyRule {
    private String ruleId;
    private RollbackCondition eligibleCondition;
    private EvidenceStandard requiredEvidenceStandard;
    private OutcomePathway outcomePathway;
    private String description;
}

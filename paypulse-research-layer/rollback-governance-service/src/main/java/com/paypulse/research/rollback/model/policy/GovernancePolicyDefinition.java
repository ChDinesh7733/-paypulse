package com.paypulse.research.rollback.model.policy;

import com.paypulse.research.rollback.model.enums.TriggerAuthority;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GovernancePolicyDefinition {
    private String policyId;
    private String version;
    private String name;
    private String description;
    private List<TriggerAuthority> allowedTriggerAuthorities;
    private TemporalBoundary temporalBoundaries;
    private List<PolicyRule> rules;
}

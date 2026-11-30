package com.paypulse.research.rollback.model.policy;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TemporalBoundary {
    private long maxRollbackWindowMs;
    private long coolingOffPeriodMs;
}

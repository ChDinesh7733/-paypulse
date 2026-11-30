package com.paypulse.research.tla.model.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TlaVerificationReportDto {
    private String tlaSpecificationFile;
    private int totalSafetyInvariantsChecked;
    private int totalLivenessPropertiesSpecified;
    private int seededBugsTotal;
    private int seededBugsCaught;
    private boolean allBugsDetected;
    private List<BugDetectionResult> bugResults;
    private Map<String, Boolean> safetyInvariantsStatus;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BugDetectionResult {
        private String bugName;
        private String description;
        private String expectedInvariantViolated;
        private boolean caught;
        private String detectionMessage;
    }
}

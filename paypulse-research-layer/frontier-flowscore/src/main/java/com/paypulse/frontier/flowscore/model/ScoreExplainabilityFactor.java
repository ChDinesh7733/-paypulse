package com.paypulse.frontier.flowscore.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Regulatory credit attribution factor (CFPB / FCRA compliant Adverse Action and positive factor reporting).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScoreExplainabilityFactor implements Serializable {

    public enum Impact {
        POSITIVE,
        NEGATIVE,
        NEUTRAL
    }

    private String factorName;
    private Impact impact;
    private int scoreContributionPoints;
    private String reasonCode;
    private String description;
}

package com.paypulse.frontier.sce.model.dto;

import com.paypulse.frontier.sce.model.CrossRailStatus;
import com.paypulse.frontier.sce.model.RailType;
import com.paypulse.frontier.sce.model.SettlementLeg;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementIntentResponse {
    private String gtxId;
    private CrossRailStatus status;
    private RailType selectedSourceRail;
    private RailType selectedDestinationRail;
    private BigDecimal sourceAmount;
    private BigDecimal targetAmount;
    private BigDecimal protocolFeeAmount;
    private String stateVectorHash;
    private long executionTimestamp;
    private List<SettlementLeg> legs;
    private List<String> auditTrail;
    private String clipIntentId;
    private String message;
}

package com.paypulse.frontier.sce.model.dto;

import com.paypulse.frontier.sce.model.AssetProfile;
import com.paypulse.frontier.sce.model.ComplianceEnvelope;
import com.paypulse.frontier.sce.model.RailType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementIntentRequest {
    private String originatorId;
    private String beneficiaryId;
    private String sourceCurrency;
    private String targetCurrency;
    private BigDecimal sourceAmount;
    private BigDecimal targetAmount;
    private AssetProfile assetProfile;
    private ComplianceEnvelope complianceEnvelope;
    private RailType preferredSourceRail;
    private RailType preferredDestinationRail;
}

package com.paypulse.frontier.gate.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommerceEvent {
    private String eventId;
    private CommerceLayer layer;
    private String gtxId;
    private String agentDid;
    private String action;
    private String payload;
    private long timestamp;
    private String eventHash;
}

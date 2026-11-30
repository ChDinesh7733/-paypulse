package com.paypulse.frontier.kya.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Public identity of an agent or human principal with registered Ed25519 public key.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentIdentity implements Serializable {
    private String agentId;
    private AgentType agentType;
    private String publicKeyBase64;
    private String humanOwnerId;
    private String description;
}

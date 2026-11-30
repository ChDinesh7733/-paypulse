package com.paypulse.frontier.trust.model;

/**
 * Identifies the participant validator nodes in the 4-node BFT consortium.
 * Node count N = 4, Byzantine tolerance f = 1 (N >= 3f + 1).
 */
public enum NodeId {
    NODE_0("Leader / Payment Gateway"),
    NODE_1("Consortium Bank Alpha"),
    NODE_2("Consortium Bank Beta"),
    NODE_3("Central Clearinghouse");

    private final String roleDescription;

    NodeId(String roleDescription) {
        this.roleDescription = roleDescription;
    }

    public String getRoleDescription() {
        return roleDescription;
    }
}

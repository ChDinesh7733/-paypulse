package com.paypulse.payment.cbdc;

import java.math.BigDecimal;

/**
 * Node in the Cryptographic Merkle Sum Tree.
 * Represents an individual customer account leaf or an intermediate aggregated sub-tree.
 */
public class MerkleSumNode {
    private final String hash;
    private final BigDecimal balanceUsd;
    private final String accountId; // non-null for leaves
    private final MerkleSumNode left;
    private final MerkleSumNode right;

    public MerkleSumNode(String hash, BigDecimal balanceUsd, String accountId, MerkleSumNode left, MerkleSumNode right) {
        this.hash = hash;
        this.balanceUsd = balanceUsd;
        this.accountId = accountId;
        this.left = left;
        this.right = right;
    }

    public String getHash() { return hash; }
    public BigDecimal getBalanceUsd() { return balanceUsd; }
    public String getAccountId() { return accountId; }
    public MerkleSumNode getLeft() { return left; }
    public MerkleSumNode getRight() { return right; }
    public boolean isLeaf() { return left == null && right == null; }
}

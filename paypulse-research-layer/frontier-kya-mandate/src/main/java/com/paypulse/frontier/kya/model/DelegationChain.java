package com.paypulse.frontier.kya.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * An ordered cryptographic delegation chain from Root (Principal) to Leaf (Executing Agent).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DelegationChain implements Serializable {

    @Builder.Default
    private List<KyaMandate> chain = new ArrayList<>();

    public KyaMandate getRoot() {
        return (chain != null && !chain.isEmpty()) ? chain.get(0) : null;
    }

    public KyaMandate getLeaf() {
        return (chain != null && !chain.isEmpty()) ? chain.get(chain.size() - 1) : null;
    }

    public int getDepth() {
        return (chain != null) ? chain.size() - 1 : 0;
    }
}

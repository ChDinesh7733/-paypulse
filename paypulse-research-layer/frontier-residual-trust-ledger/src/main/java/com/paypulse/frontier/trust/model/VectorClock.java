package com.paypulse.frontier.trust.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.io.Serializable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Causal vector clock tracking logical sequence numbers across all consortium nodes.
 * Avoids dependency on physical wall clocks (NTP drift vulnerability).
 */
@Getter
@ToString
@EqualsAndHashCode
public class VectorClock implements Serializable, Comparable<VectorClock> {

    private final Map<NodeId, Long> clockMap;

    public VectorClock() {
        this.clockMap = new ConcurrentHashMap<>();
        for (NodeId node : NodeId.values()) {
            this.clockMap.put(node, 0L);
        }
    }

    @JsonCreator
    public VectorClock(@JsonProperty("clockMap") Map<NodeId, Long> clockMap) {
        this.clockMap = new ConcurrentHashMap<>();
        if (clockMap != null) {
            this.clockMap.putAll(clockMap);
        }
        for (NodeId node : NodeId.values()) {
            this.clockMap.putIfAbsent(node, 0L);
        }
    }

    public synchronized long increment(NodeId node) {
        long next = clockMap.getOrDefault(node, 0L) + 1;
        clockMap.put(node, next);
        return next;
    }

    public long get(NodeId node) {
        return clockMap.getOrDefault(node, 0L);
    }

    public synchronized void merge(VectorClock other) {
        if (other == null) return;
        for (NodeId node : NodeId.values()) {
            long current = this.clockMap.getOrDefault(node, 0L);
            long incoming = other.clockMap.getOrDefault(node, 0L);
            this.clockMap.put(node, Math.max(current, incoming));
        }
    }

    public boolean happenedBefore(VectorClock other) {
        if (other == null) return false;
        boolean strictlySmallerAtLeastOnce = false;
        for (NodeId node : NodeId.values()) {
            long v1 = this.get(node);
            long v2 = other.get(node);
            if (v1 > v2) {
                return false;
            }
            if (v1 < v2) {
                strictlySmallerAtLeastOnce = true;
            }
        }
        return strictlySmallerAtLeastOnce;
    }

    public boolean isConcurrentWith(VectorClock other) {
        if (other == null) return false;
        return !this.happenedBefore(other) && !other.happenedBefore(this) && !this.equals(other);
    }

    public VectorClock deepCopy() {
        return new VectorClock(new HashMap<>(this.clockMap));
    }

    @Override
    public int compareTo(VectorClock o) {
        if (this.happenedBefore(o)) return -1;
        if (o.happenedBefore(this)) return 1;
        return 0;
    }
}

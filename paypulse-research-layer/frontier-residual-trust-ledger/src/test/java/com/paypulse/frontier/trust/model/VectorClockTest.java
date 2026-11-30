package com.paypulse.frontier.trust.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Vector Clock Causal Ordering Tests")
class VectorClockTest {

    @Test
    @DisplayName("Should detect happened-before causality correctly")
    void testHappenedBefore() {
        VectorClock clockA = new VectorClock();
        clockA.increment(NodeId.NODE_0);

        VectorClock clockB = clockA.deepCopy();
        clockB.increment(NodeId.NODE_1);

        assertTrue(clockA.happenedBefore(clockB), "Clock A should have happened before Clock B");
        assertFalse(clockB.happenedBefore(clockA), "Clock B should not have happened before Clock A");
        assertFalse(clockA.isConcurrentWith(clockB), "A and B should have a causal relationship, not concurrent");
    }

    @Test
    @DisplayName("Should detect concurrent events between independent nodes")
    void testConcurrentClocks() {
        VectorClock clockA = new VectorClock();
        clockA.increment(NodeId.NODE_0);

        VectorClock clockB = new VectorClock();
        clockB.increment(NodeId.NODE_1);

        assertTrue(clockA.isConcurrentWith(clockB), "Clocks with disjoint increments must be concurrent");
        assertFalse(clockA.happenedBefore(clockB));
        assertFalse(clockB.happenedBefore(clockA));
    }

    @Test
    @DisplayName("Should merge vector clocks taking element-wise maximum")
    void testMerge() {
        VectorClock clockA = new VectorClock();
        clockA.increment(NodeId.NODE_0);
        clockA.increment(NodeId.NODE_0);

        VectorClock clockB = new VectorClock();
        clockB.increment(NodeId.NODE_1);

        clockA.merge(clockB);

        assertEquals(2L, clockA.get(NodeId.NODE_0));
        assertEquals(1L, clockA.get(NodeId.NODE_1));
        assertEquals(0L, clockA.get(NodeId.NODE_2));
    }
}

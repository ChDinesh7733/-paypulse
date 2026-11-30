"""
================================================================================
PayPulse Automated Test Suite: Adaptive Circuit Breaker & 30s FX Lock Engine
================================================================================
"""

import time
import unittest
from adaptive_circuit_breaker_fx import (
    CIRCUIT_MANAGER,
    FX_STORE,
    CircuitState
)
from fastapi import HTTPException


class TestAdaptiveCircuitBreakerAndFX(unittest.TestCase):

    def setUp(self):
        # Reset HDFC rail
        CIRCUIT_MANAGER.heal_rail("bank_hdfc")
        CIRCUIT_MANAGER.heal_rail("bank_icici")

    def test_01_circuit_breaker_outage_and_self_healing_reroute(self):
        print("\n--- Test 1: Bank Circuit Breaker Outage & Self-Healing Rerouting ---")
        # 1. Normal state
        res_normal = CIRCUIT_MANAGER.smart_route_payment("bank_hdfc", 500.0)
        self.assertTrue(res_normal["settled"])
        self.assertFalse(res_normal["rerouted"])
        self.assertEqual(res_normal["routedRailId"], "bank_hdfc")
        print("  [PASS] Healthy traffic cleared over HDFC primary rail.")

        # 2. Simulate Bank Outage
        outage_res = CIRCUIT_MANAGER.simulate_outage("bank_hdfc")
        self.assertEqual(outage_res["state"], "OPEN")
        self.assertEqual(CIRCUIT_MANAGER.rails["bank_hdfc"].state, CircuitState.OPEN)
        print("  [PASS] Outage injected on HDFC. Circuit tripped to OPEN (Red)!")

        # 3. Smart Routing: Inbound payment to HDFC automatically reroutes to ICICI
        res_failover = CIRCUIT_MANAGER.smart_route_payment("bank_hdfc", 500.0)
        self.assertTrue(res_failover["settled"])
        self.assertTrue(res_failover["rerouted"])
        self.assertEqual(res_failover["originalRailId"], "bank_hdfc")
        self.assertEqual(res_failover["routedRailId"], "bank_icici")
        self.assertEqual(res_failover["verdict"], "SELF_HEALING_FAILOVER_SUCCESSFUL")
        print(f"  [PASS] Traffic auto-rerouted to backup rail '{res_failover['routedRailName']}' with 0 payment failures!")

        # 4. Heal rail
        heal_res = CIRCUIT_MANAGER.heal_rail("bank_hdfc")
        self.assertEqual(heal_res["state"], "CLOSED")
        res_restored = CIRCUIT_MANAGER.smart_route_payment("bank_hdfc", 500.0)
        self.assertFalse(res_restored["rerouted"])
        self.assertEqual(res_restored["routedRailId"], "bank_hdfc")
        print("  [PASS] HDFC circuit healed and restored to primary traffic.")

    def test_02_cross_border_fx_rate_lock_and_30s_ttl(self):
        print("\n--- Test 2: Cross-Border FX Rate Lock & 30-Second TTL Guarantee ---")
        # 1. Lock a 30s quote for 100 USD -> INR
        quote = FX_STORE.lock_quote(source_curr="USD", target_curr="INR", amount=100.0, ttl_seconds=30)
        quote_id = quote["quoteId"]
        self.assertEqual(quote["lockedFxRate"], 84.50)
        self.assertEqual(quote["sourceAmount"], 100.0)
        self.assertTrue(len(quote["hmacSignature"]) > 20)
        print(f"  [PASS] FX Quote locked: 100 USD -> INR at guaranteed rate {quote['lockedFxRate']} (Quote: {quote_id})")

        # 2. Execute within 30s window (e.g. at 5s)
        settlement = FX_STORE.execute_quote(quote_id, client_time=quote["createdAt"] + 5.0)
        self.assertEqual(settlement["status"], "ATOMIC_SETTLEMENT_COMPLETED")
        self.assertEqual(settlement["lockedRateApplied"], 84.50)
        self.assertEqual(settlement["verdict"], "ATOMIC_RATE_GUARANTEE_HONORED")
        print(f"  [PASS] Atomic settlement executed at T+5s: {settlement['settledAmountInr']} INR locked.")

        # 3. Lock second quote and test expired TTL (> 30s)
        quote_expired = FX_STORE.lock_quote(source_curr="USD", target_curr="INR", amount=250.0, ttl_seconds=30)
        expired_id = quote_expired["quoteId"]

        # Attempt to execute at T+31s (Rate expired)
        with self.assertRaises(HTTPException) as ctx:
            FX_STORE.execute_quote(expired_id, client_time=quote_expired["createdAt"] + 31.0)
        self.assertEqual(ctx.exception.status_code, 410)
        self.assertIn("FX_QUOTE_EXPIRED", ctx.exception.detail)
        print("  [PASS] Stale token rejected cleanly at T+31s with HTTP 410 Gone!")


if __name__ == "__main__":
    unittest.main()

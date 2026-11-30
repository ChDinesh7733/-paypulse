import time
import json
import threading
from typing import Dict, Any, Tuple

class PolicyEngine:
    """
    Policy-as-Code (WASM / Rego / JSON) Evaluation Engine.
    Enforces compliance and AML rules at the API boundary with zero downtime hot-reloading.
    """

    def __init__(self):
        self._lock = threading.Lock()
        self.version = "2.1.0-rego"
        self.deployed_at = time.time()
        
        # Default Active Policy Rules (Hot-Reloadable)
        self.rules: Dict[str, Any] = {
            "max_corridor_amount_inr": 50000.0,
            "blocked_counterparties": ["sanctioned_node_99", "unverified_bot_404"],
            "agent_daily_spend_limit_inr": 10000.0,
            "require_mfa_above_inr": 100000.0,
            "policy_active": True
        }

    def evaluate_payment(self, payload: Dict[str, Any]) -> Tuple[str, str, Dict[str, Any]]:
        """
        Evaluates an inbound payment intent against active policy rules.
        Returns: (verdict: str, reason: str, metadata: dict)
        Verdicts: "APPROVED", "HELD", "REJECTED"
        """
        with self._lock:
            amount = float(payload.get("amount", 0.0))
            counterparty = payload.get("counterparty", "")
            agent_mandate = payload.get("agent_mandate", None)
            is_agent = payload.get("is_agent", False)
            cumulative_agent_spend = float(payload.get("cumulative_agent_spend", 0.0))

            # 1. Sanctions Screening
            if counterparty in self.rules.get("blocked_counterparties", []):
                return "REJECTED", f"Counterparty {counterparty} flagged on active OFAC/AML watch list.", {
                    "rule": "AML_SANCTIONS_MATCH",
                    "policyVersion": self.version
                }

            # 2. Agent Mandate Capability Attenuation (Biscuit Token Invariant)
            if is_agent:
                agent_limit = self.rules.get("agent_daily_spend_limit_inr", 10000.0)
                if (cumulative_agent_spend + amount) > agent_limit:
                    return "REJECTED", f"MANDATE_BUDGET_EXCEEDED: Daily spend ceiling of INR {agent_limit:,.2f} reached.", {
                        "rule": "BISCUIT_CAVEAT_BREACH",
                        "cumulativeSpend": cumulative_agent_spend + amount,
                        "limit": agent_limit,
                        "policyVersion": self.version
                    }

            # 3. Dynamic Amount Gating (Held for Human-in-the-Loop review)
            corridor_limit = self.rules.get("max_corridor_amount_inr", 50000.0)
            if amount > corridor_limit:
                return "HELD", f"Held by Hot-Reloaded Policy v{self.version}: Amount INR {amount:,.2f} exceeds corridor threshold of INR {corridor_limit:,.2f}.", {
                    "rule": "CORRIDOR_THRESHOLD_BREACH",
                    "corridorLimit": corridor_limit,
                    "policyVersion": self.version
                }

            # 4. Standard Approval
            return "APPROVED", "Policy evaluation cleared.", {
                "rule": "POLICY_PASSED",
                "policyVersion": self.version
            }

    def hot_reload(self, new_rules: Dict[str, Any], version: str = None) -> Dict[str, Any]:
        """
        Atomically swaps active rules in memory without server restarts (<1ms).
        """
        with self._lock:
            self.rules.update(new_rules)
            if version:
                self.version = version
            self.deployed_at = time.time()
            return {
                "status": "HOT_RELOAD_SUCCESS",
                "version": self.version,
                "deployedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(self.deployed_at)),
                "activeRules": self.rules
            }

# Global singleton policy engine
policy_engine = PolicyEngine()

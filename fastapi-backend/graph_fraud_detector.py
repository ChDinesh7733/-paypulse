"""PayPulse Phase 3: In-Stream Graph Fraud Analytics & Mule Ring Detection Subsystem.

Maintains an in-memory concurrent directed multigraph over a rolling sliding window,
executing depth-bounded incremental DFS cycle mining (v ~> u for hop depth k <= 6).
When closed financial cycles with high recirculation symmetry (>= 0.90) and rapid velocity
are discovered, triggers automated payment quarantine and freezing of constituent accounts.

Inspired by streaming graph analytics research and depth-bounded Tarjan/DFS SCC algorithms.
Operates with sub-5ms latency SLA on live streaming transactions.
"""

import time
import uuid
from typing import Dict, List, Optional, Set, Tuple, Any


class AccountStatus:
    ACTIVE = "ACTIVE"
    QUARANTINED = "QUARANTINED"
    FROZEN = "FROZEN"


class TransactionEdge:
    def __init__(
        self,
        tx_id: str,
        source: str,
        target: str,
        amount: float,
        currency: str = "INR",
        timestamp: Optional[float] = None
    ):
        self.tx_id = tx_id
        self.source = source
        self.target = target
        self.amount = float(amount)
        self.currency = currency
        self.timestamp = timestamp if timestamp is not None else time.time()

    def to_dict(self) -> Dict[str, Any]:
        return {
            "tx_id": self.tx_id,
            "source": self.source,
            "target": self.target,
            "amount": self.amount,
            "currency": self.currency,
            "timestamp": self.timestamp
        }


class GraphFraudDetector:
    """In-stream directed multigraph cycle miner & mule ring quarantine engine."""

    def __init__(self, window_ttl_seconds: float = 86400.0, max_search_depth: int = 6):
        self.window_ttl_seconds = window_ttl_seconds
        self.max_search_depth = max_search_depth
        
        # Multigraph Adjacency: source -> list of TransactionEdge
        self.adjacency: Dict[str, List[TransactionEdge]] = {}
        
        # Accounts registry: account_id -> {status, balance, frozen_at, quarantine_reason, in_degree, out_degree}
        self.accounts: Dict[str, Dict[str, Any]] = {}
        
        # Detected Rings Store
        self.detected_rings: List[Dict[str, Any]] = []
        
        # Telemetry & Metrics
        self.total_evaluations = 0
        self.rings_detected_count = 0
        self.quarantined_transactions_count = 0
        self.evaluation_latencies_ms: List[float] = []
        self.max_latency_samples = 500

    def get_or_create_account(self, account_id: str) -> Dict[str, Any]:
        """Ensure account exists in vertex store."""
        if account_id not in self.accounts:
            self.accounts[account_id] = {
                "account_id": account_id,
                "status": AccountStatus.ACTIVE,
                "frozen_at": None,
                "quarantine_reason": None,
                "total_inflow": 0.0,
                "total_outflow": 0.0,
                "transaction_count": 0
            }
        return self.accounts[account_id]

    def is_account_frozen(self, account_id: str) -> Tuple[bool, Optional[str]]:
        """Check if account is under compliance freeze."""
        acc = self.accounts.get(account_id)
        if acc and acc["status"] == AccountStatus.FROZEN:
            return True, acc.get("quarantine_reason", "COMPLIANCE_FREEZE")
        return False, None

    def unfreeze_account(self, account_id: str, reason: str, officer_id: str = "compliance_officer_01") -> Dict[str, Any]:
        """Compliance officer unfreeze workflow."""
        acc = self.get_or_create_account(account_id)
        prev_status = acc["status"]
        acc["status"] = AccountStatus.ACTIVE
        acc["frozen_at"] = None
        acc["quarantine_reason"] = None
        acc["unfrozen_by"] = officer_id
        acc["unfreeze_reason"] = reason
        acc["unfrozen_at"] = time.time()
        return {
            "account_id": account_id,
            "previous_status": prev_status,
            "current_status": AccountStatus.ACTIVE,
            "officer_id": officer_id,
            "reason": reason,
            "timestamp": acc["unfrozen_at"]
        }

    def _prune_expired_edges(self, now: float):
        """Evict edges outside rolling window TTL."""
        cutoff = now - self.window_ttl_seconds
        for src in list(self.adjacency.keys()):
            self.adjacency[src] = [e for e in self.adjacency[src] if e.timestamp >= cutoff]
            if not self.adjacency[src]:
                del self.adjacency[src]

    def _find_paths(
        self,
        current: str,
        target: str,
        visited: Set[str],
        depth_limit: int,
        path: List[TransactionEdge]
    ) -> List[List[TransactionEdge]]:
        """Pruned DFS seeking all directed paths from current -> target up to depth_limit."""
        if depth_limit <= 0:
            return []

        paths = []
        edges = self.adjacency.get(current, [])
        for edge in edges:
            if edge.target == target:
                paths.append(path + [edge])
            elif edge.target not in visited and depth_limit > 1:
                visited.add(edge.target)
                sub_paths = self._find_paths(
                    edge.target,
                    target,
                    visited,
                    depth_limit - 1,
                    path + [edge]
                )
                paths.extend(sub_paths)
                visited.remove(edge.target)

        return paths

    def calculate_cycle_risk(self, cycle_edges: List[TransactionEdge]) -> Dict[str, Any]:
        """Evaluate recirculation flow symmetry, hop tightness, and temporal velocity.
        
        Returns ring metadata and composite risk score in [0.0, 1.0].
        """
        hop_count = len(cycle_edges)
        amounts = [e.amount for e in cycle_edges]
        timestamps = [e.timestamp for e in cycle_edges]
        
        min_amount = min(amounts)
        max_amount = max(amounts)
        
        # 1. Flow Recirculation Symmetry S(C) = min(amounts) / max(amounts)
        recirculation_ratio = (min_amount / max_amount) if max_amount > 0 else 0.0
        
        # 2. Hop Tightness Bonus (mule rings prefer tight loops k=3,4,5)
        if hop_count in (3, 4):
            hop_bonus = 0.25
        elif hop_count == 5:
            hop_bonus = 0.15
        elif hop_count == 6:
            hop_bonus = 0.05
        else:
            hop_bonus = 0.0  # 2-hop reciprocal trade or > 6

        # 3. Temporal Velocity Bonus (rapid cycles indicate organized bot laundering)
        duration_sec = max(timestamps) - min(timestamps) if len(timestamps) > 1 else 0.0
        if duration_sec <= 300:  # <= 5 minutes
            velocity_bonus = 0.20
        elif duration_sec <= 1800:  # <= 30 minutes
            velocity_bonus = 0.10
        else:
            velocity_bonus = 0.0

        # Composite Risk Formula
        base_score = 0.30
        symmetry_contribution = recirculation_ratio * 0.35
        composite_risk = min(1.0, base_score + symmetry_contribution + hop_bonus + velocity_bonus)

        return {
            "hop_count": hop_count,
            "recirculation_ratio": round(recirculation_ratio, 4),
            "min_amount": min_amount,
            "max_amount": max_amount,
            "total_volume": round(sum(amounts), 2),
            "duration_seconds": round(duration_sec, 2),
            "hop_bonus": hop_bonus,
            "velocity_bonus": velocity_bonus,
            "composite_risk": round(composite_risk, 3),
            "is_high_risk_mule_ring": composite_risk >= 0.80 and recirculation_ratio >= 0.85
        }

    def evaluate_transaction(
        self,
        tx_id: str,
        source_account_id: str,
        target_account_id: str,
        amount: float,
        currency: str = "INR",
        timestamp: Optional[float] = None
    ) -> Dict[str, Any]:
        """In-stream evaluation of an incoming payment leg.
        
        1. Checks whether source or target account is currently FROZEN.
        2. Conducts incremental cycle mining from target back to source (target ~> source).
        3. If adding (source -> target) closes a high-risk circular mule loop, triggers QUARANTINE_PAYMENT
           and freezes constituent accounts.
        4. If clean, registers the edge in the graph and returns CLEARED_PASS.
        """
        start_ns = time.perf_counter_ns()
        self.total_evaluations += 1
        now = timestamp if timestamp is not None else time.time()
        self._prune_expired_edges(now)

        # 1. Check frozen account status
        src_frozen, src_reason = self.is_account_frozen(source_account_id)
        if src_frozen:
            latency_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
            self._record_latency(latency_ms)
            return {
                "transaction_id": tx_id,
                "status": "BLOCKED_FROZEN_ACCOUNT",
                "action": "BLOCK_TRANSACTION",
                "risk_score": 1.0,
                "reason": f"Source account {source_account_id} is FROZEN ({src_reason})",
                "evaluation_latency_ms": round(latency_ms, 3)
            }

        dst_frozen, dst_reason = self.is_account_frozen(target_account_id)
        if dst_frozen:
            latency_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
            self._record_latency(latency_ms)
            return {
                "transaction_id": tx_id,
                "status": "BLOCKED_FROZEN_ACCOUNT",
                "action": "BLOCK_TRANSACTION",
                "risk_score": 1.0,
                "reason": f"Target account {target_account_id} is FROZEN ({dst_reason})",
                "evaluation_latency_ms": round(latency_ms, 3)
            }

        # 2. Check for circular cycle completion: Search paths from target_account_id -> source_account_id
        candidate_edge = TransactionEdge(
            tx_id=tx_id,
            source=source_account_id,
            target=target_account_id,
            amount=amount,
            currency=currency,
            timestamp=now
        )

        visited = {target_account_id}
        paths_to_source = self._find_paths(
            current=target_account_id,
            target=source_account_id,
            visited=visited,
            depth_limit=self.max_search_depth - 1,
            path=[]
        )

        if paths_to_source:
            # We found closing paths! Evaluate each completed cycle: [candidate_edge] + path
            highest_risk_analysis = None
            highest_risk_cycle = None

            for path in paths_to_source:
                full_cycle = [candidate_edge] + path
                analysis = self.calculate_cycle_risk(full_cycle)
                if highest_risk_analysis is None or analysis["composite_risk"] > highest_risk_analysis["composite_risk"]:
                    highest_risk_analysis = analysis
                    highest_risk_cycle = full_cycle

            if highest_risk_analysis and highest_risk_analysis["is_high_risk_mule_ring"]:
                # High-Risk Mule Ring Detected! Trigger Quarantine and Freeze
                self.rings_detected_count += 1
                self.quarantined_transactions_count += 1
                
                ordered_accounts = [e.source for e in highest_risk_cycle] + [highest_risk_cycle[-1].target]
                ring_id = f"ring_{uuid.uuid4().hex[:8]}"

                # Freeze all accounts in the ring
                for acc_id in set(ordered_accounts):
                    acc = self.get_or_create_account(acc_id)
                    acc["status"] = AccountStatus.FROZEN
                    acc["frozen_at"] = now
                    acc["quarantine_reason"] = f"MULE_RING_DETECTED: {ring_id} (Symmetry: {highest_risk_analysis['recirculation_ratio']}, Hops: {highest_risk_analysis['hop_count']})"

                ring_record = {
                    "ring_id": ring_id,
                    "closing_tx_id": tx_id,
                    "ordered_accounts": ordered_accounts,
                    "hop_count": highest_risk_analysis["hop_count"],
                    "total_volume": highest_risk_analysis["total_volume"],
                    "recirculation_ratio": highest_risk_analysis["recirculation_ratio"],
                    "duration_seconds": highest_risk_analysis["duration_seconds"],
                    "risk_score": highest_risk_analysis["composite_risk"],
                    "severity": "CRITICAL",
                    "detected_at": now,
                    "action_taken": "QUARANTINE_PAYMENT_AND_FREEZE_ACCOUNTS"
                }
                self.detected_rings.append(ring_record)

                latency_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
                self._record_latency(latency_ms)

                return {
                    "transaction_id": tx_id,
                    "status": "QUARANTINED",
                    "action": "QUARANTINE_PAYMENT",
                    "ring_detected": True,
                    "risk_score": highest_risk_analysis["composite_risk"],
                    "severity": "CRITICAL",
                    "evaluation_latency_ms": round(latency_ms, 3),
                    "detected_cycle": ring_record
                }

        # 3. No high-risk cycle closed: Transaction is clean!
        # Insert edge into graph
        if source_account_id not in self.adjacency:
            self.adjacency[source_account_id] = []
        self.adjacency[source_account_id].append(candidate_edge)

        # Update accounts metadata
        src_acc = self.get_or_create_account(source_account_id)
        dst_acc = self.get_or_create_account(target_account_id)
        src_acc["total_outflow"] += amount
        src_acc["transaction_count"] += 1
        dst_acc["total_inflow"] += amount
        dst_acc["transaction_count"] += 1

        latency_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
        self._record_latency(latency_ms)

        return {
            "transaction_id": tx_id,
            "status": "CLEARED_PASS",
            "action": "ALLOW_SETTLEMENT",
            "ring_detected": False,
            "risk_score": 0.05,
            "severity": "LOW",
            "evaluation_latency_ms": round(latency_ms, 3)
        }

    def _record_latency(self, lat_ms: float):
        if len(self.evaluation_latencies_ms) >= self.max_latency_samples:
            self.evaluation_latencies_ms.pop(0)
        self.evaluation_latencies_ms.append(lat_ms)

    def get_telemetry(self) -> Dict[str, Any]:
        """Export live telemetry for Graph Fraud Subsystem."""
        mean_lat = (sum(self.evaluation_latencies_ms) / len(self.evaluation_latencies_ms)) if self.evaluation_latencies_ms else 0.0
        total_edges = sum(len(edges) for edges in self.adjacency.values())
        frozen_accounts = [acc for acc in self.accounts.values() if acc["status"] == AccountStatus.FROZEN]

        return {
            "subsystem": "In-Stream Graph Fraud Analytics",
            "algorithm": "Depth-Bounded Incremental DFS / Mule Ring Cycle Mining",
            "total_evaluations": self.total_evaluations,
            "active_vertices_count": len(self.accounts),
            "active_edges_count": total_edges,
            "rings_detected_count": self.rings_detected_count,
            "quarantined_transactions_count": self.quarantined_transactions_count,
            "frozen_accounts_count": len(frozen_accounts),
            "mean_evaluation_latency_ms": round(mean_lat, 3),
            "target_sla_ms": 5.0,
            "sla_compliance": mean_lat < 5.0 if self.evaluation_latencies_ms else True,
            "recent_detected_rings": self.detected_rings[-5:],
            "frozen_accounts_list": frozen_accounts
        }

    def reset_graph(self):
        """Reset graph state and caches."""
        self.adjacency.clear()
        self.accounts.clear()
        self.detected_rings.clear()
        self.total_evaluations = 0
        self.rings_detected_count = 0
        self.quarantined_transactions_count = 0
        self.evaluation_latencies_ms.clear()


# Global singleton instance
graph_fraud_detector = GraphFraudDetector()

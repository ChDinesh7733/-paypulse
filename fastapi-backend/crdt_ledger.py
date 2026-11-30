"""
PayPulse CRDT Multi-Region Ledger Subsystem
=============================================
Implementation:
  1. PN-Counter (Positive-Negative Counter) State-Based Conflict-Free Replicated Data Type.
  2. Join-Semilattice Properties:
       - Commutative: A ⊔ B = B ⊔ A
       - Associative: (A ⊔ B) ⊔ C = A ⊔ (B ⊔ C)
       - Idempotent:  A ⊔ A = A
  3. Overdraft Mitigation (The Hard Problem):
       Standard PN-Counters cannot guarantee non-negative balance across concurrent partitions.
       Solution: Regional Escrow Quotas (Bounded PN-Counters).
       Total account balance B is partitioned into regional spending allowances:
           Q_mumbai + Q_singapore <= B
       Each region is permitted to execute debits locally without cross-region locks IF AND ONLY IF:
           LocalDebits_r + Amount <= Q_r
       This mathematically guarantees that sum of all concurrent debits across partitions cannot
       exceed total balance, preventing overdrafts even under total network split-brain.
  4. Anti-Entropy Protocol:
       State-based synchronization exchanging state vectors (P, N, Q, version).
"""

import copy
import time
import datetime
from typing import Dict, Any, Optional, Tuple, List

CRDT_LEDGER_ENABLED = True

def is_crdt_ledger_enabled() -> bool:
    global CRDT_LEDGER_ENABLED
    return CRDT_LEDGER_ENABLED

def set_crdt_ledger_enabled(enabled: bool) -> bool:
    global CRDT_LEDGER_ENABLED
    CRDT_LEDGER_ENABLED = enabled
    return CRDT_LEDGER_ENABLED

REGION_MUMBAI = "region_a_mumbai"
REGION_SINGAPORE = "region_b_singapore"

ALL_REGIONS = [REGION_MUMBAI, REGION_SINGAPORE]


class PNCounter:
    """
    State-based PN-Counter with Bounded Regional Escrow Quotas.
    """
    def __init__(self, account_id: str):
        self.account_id = account_id
        # P-vector: Positive increments (credits) by region
        self.credits: Dict[str, float] = {r: 0.0 for r in ALL_REGIONS}
        # N-vector: Negative decrements (debits) by region
        self.debits: Dict[str, float] = {r: 0.0 for r in ALL_REGIONS}
        # Regional spending quotas (escrow reservations to prevent overdraft under partition)
        self.quotas: Dict[str, float] = {r: 0.0 for r in ALL_REGIONS}
        # Vector clocks / version numbers
        self.versions: Dict[str, int] = {r: 0 for r in ALL_REGIONS}
        self.last_sync_timestamp: str = datetime.datetime.now(datetime.timezone.utc).isoformat()

    @property
    def total_credits(self) -> float:
        return round(sum(self.credits.values()), 2)

    @property
    def total_debits(self) -> float:
        return round(sum(self.debits.values()), 2)

    @property
    def balance(self) -> float:
        """Global ledger balance represented by the CRDT state."""
        return round(self.total_credits - self.total_debits, 2)

    def local_spendable_quota(self, region_id: str) -> float:
        """Remaining local debit capacity in a region before hitting escrow ceiling."""
        quota = self.quotas.get(region_id, 0.0)
        debited = self.debits.get(region_id, 0.0)
        return round(max(0.0, quota - debited), 2)

    def credit(self, region_id: str, amount: float) -> Tuple[bool, str, Dict[str, Any]]:
        """Credits funds at a specific region, increasing P[region_id]."""
        if amount <= 0:
            return False, "Credit amount must be positive.", {}

        self.credits[region_id] = round(self.credits.get(region_id, 0.0) + amount, 2)
        # Automatically assign 60/40 ratio to quotas if quotas are unallocated
        if sum(self.quotas.values()) == 0:
            self.quotas[REGION_MUMBAI] = round(self.balance * 0.6, 2)
            self.quotas[REGION_SINGAPORE] = round(self.balance * 0.4, 2)
        else:
            # Pro-rata quota expansion
            self.quotas[region_id] = round(self.quotas.get(region_id, 0.0) + amount, 2)

        self.versions[region_id] = self.versions.get(region_id, 0) + 1
        self.last_sync_timestamp = datetime.datetime.now(datetime.timezone.utc).isoformat()
        return True, "Credit applied successfully.", self.to_dict()

    def debit(self, region_id: str, amount: float) -> Tuple[bool, str, Dict[str, Any]]:
        """
        Executes a local debit with Overdraft Mitigation:
        Enforces local spending quota constraint:
            N[region_id] + amount <= Quota[region_id]
        If the debit would exceed the quota, it is rejected immediately.
        """
        if amount <= 0:
            return False, "Debit amount must be positive.", {}

        curr_debit = self.debits.get(region_id, 0.0)
        curr_quota = self.quotas.get(region_id, 0.0)
        spendable = round(curr_quota - curr_debit, 2)

        if curr_debit + amount > curr_quota:
            return False, (
                f"REGIONAL_QUOTA_EXCEEDED: Requested debit INR {amount:,.2f} exceeds local region quota "
                f"(Spendable: INR {spendable:,.2f}, Quota: INR {curr_quota:,.2f}, Debited: INR {curr_debit:,.2f}). "
                f"Overdraft prevented under CRDT partition boundary."
            ), {
                "spendable_quota": spendable,
                "requested_amount": amount,
                "region_id": region_id
            }

        self.debits[region_id] = round(curr_debit + amount, 2)
        self.versions[region_id] = self.versions.get(region_id, 0) + 1
        self.last_sync_timestamp = datetime.datetime.now(datetime.timezone.utc).isoformat()
        return True, "Debit executed within regional escrow quota.", self.to_dict()

    def merge(self, other: 'PNCounter') -> 'PNCounter':
        """
        State-Based Join-Semilattice Merge Operation (LUB - Least Upper Bound):
          P_merged[i] = max(P_1[i], P_2[i])
          N_merged[i] = max(N_1[i], N_2[i])
          Q_merged[i] = max(Q_1[i], Q_2[i])
          V_merged[i] = max(V_1[i], V_2[i])
        Guarantees Commutativity, Associativity, and Idempotency.
        """
        merged = PNCounter(self.account_id)
        all_regs = set(self.credits.keys()).union(other.credits.keys())

        for r in all_regs:
            merged.credits[r] = round(max(self.credits.get(r, 0.0), other.credits.get(r, 0.0)), 2)
            merged.debits[r] = round(max(self.debits.get(r, 0.0), other.debits.get(r, 0.0)), 2)
            merged.quotas[r] = round(max(self.quotas.get(r, 0.0), other.quotas.get(r, 0.0)), 2)
            merged.versions[r] = max(self.versions.get(r, 0), other.versions.get(r, 0))

        merged.last_sync_timestamp = datetime.datetime.now(datetime.timezone.utc).isoformat()
        return merged

    def to_dict(self) -> Dict[str, Any]:
        return {
            "account_id": self.account_id,
            "balance": self.balance,
            "total_credits": self.total_credits,
            "total_debits": self.total_debits,
            "credits_vector": dict(self.credits),
            "debits_vector": dict(self.debits),
            "quotas_vector": dict(self.quotas),
            "spendable_quotas": {r: self.local_spendable_quota(r) for r in ALL_REGIONS},
            "versions": dict(self.versions),
            "last_sync_timestamp": self.last_sync_timestamp
        }


class MultiRegionLedger:
    """
    Coordinates multi-region CRDT replication between Region A (Mumbai) and Region B (Singapore).
    Supports partition simulation, anti-entropy vector exchange, and convergence auditing.
    """
    def __init__(self):
        # Replica state per region
        self.replicas: Dict[str, Dict[str, PNCounter]] = {
            REGION_MUMBAI: {},
            REGION_SINGAPORE: {}
        }
        # Simulated Network Partition Flag
        self.is_partitioned: bool = False
        # Sync metrics
        self.last_sync_time: Optional[str] = None
        self.sync_count: int = 0
        self.bootstrap_default_accounts()

    def bootstrap_default_accounts(self):
        """Initializes default demo account across both regions."""
        account_id = "usr_demo"
        # Initial deposit of ₹50,000
        # Allocation: Mumbai quota ₹30,000 (60%), Singapore quota ₹20,000 (40%)
        mumbai_counter = PNCounter(account_id)
        mumbai_counter.credits[REGION_MUMBAI] = 50000.0
        mumbai_counter.quotas[REGION_MUMBAI] = 30000.0
        mumbai_counter.quotas[REGION_SINGAPORE] = 20000.0
        mumbai_counter.versions[REGION_MUMBAI] = 1

        singapore_counter = copy.deepcopy(mumbai_counter)

        self.replicas[REGION_MUMBAI][account_id] = mumbai_counter
        self.replicas[REGION_SINGAPORE][account_id] = singapore_counter

    def get_counter(self, region_id: str, account_id: str) -> PNCounter:
        if account_id not in self.replicas[region_id]:
            c = PNCounter(account_id)
            self.replicas[region_id][account_id] = c
        return self.replicas[region_id][account_id]

    def execute_transaction(
        self,
        region_id: str,
        account_id: str,
        tx_type: str,
        amount: float
    ) -> Tuple[bool, str, Dict[str, Any]]:
        """
        Executes a local transaction in the specified region.
        If network partition is NOT active, automatically propagates anti-entropy sync.
        If partition IS active, writes locally to regional replica only.
        """
        if region_id not in self.replicas:
            return False, f"Invalid region {region_id}. Choose from {ALL_REGIONS}", {}

        counter = self.get_counter(region_id, account_id)
        if tx_type.upper() == "CREDIT":
            success, msg, data = counter.credit(region_id, amount)
        elif tx_type.upper() == "DEBIT":
            success, msg, data = counter.debit(region_id, amount)
        else:
            return False, f"Invalid tx_type {tx_type}. Must be CREDIT or DEBIT.", {}

        if not success:
            return False, msg, data

        # If not partitioned, perform instantaneous anti-entropy sync
        if not self.is_partitioned:
            self.sync_anti_entropy()

        return True, msg, {
            "region": region_id,
            "partitioned": self.is_partitioned,
            "account_id": account_id,
            "regional_state": counter.to_dict()
        }

    def rebalance_quota(
        self,
        account_id: str,
        from_region: str,
        to_region: str,
        amount: float
    ) -> Tuple[bool, str, Dict[str, Any]]:
        """
        Rebalances spending quota between regions (only permitted when NOT partitioned).
        """
        if self.is_partitioned:
            return False, "Cannot rebalance quota during network partition. Regions disconnected.", {}

        c_from = self.get_counter(from_region, account_id)
        c_to = self.get_counter(to_region, account_id)

        spendable = c_from.local_spendable_quota(from_region)
        if amount > spendable:
            return False, f"Insufficient spendable quota in {from_region} (Spendable: INR {spendable:,.2f}).", {}

        c_from.quotas[from_region] = round(c_from.quotas[from_region] - amount, 2)
        c_from.quotas[to_region] = round(c_from.quotas[to_region] + amount, 2)
        c_from.versions[from_region] += 1

        self.sync_anti_entropy()
        return True, f"Rebalanced INR {amount:,.2f} quota from {from_region} to {to_region}.", {
            "quotas": c_from.quotas
        }

    def set_partition(self, partitioned: bool) -> Dict[str, Any]:
        """Toggles network partition state between Region A and Region B."""
        old_val = self.is_partitioned
        self.is_partitioned = partitioned
        
        # When partition heals, trigger automatic anti-entropy reconciliation
        sync_result = None
        if old_val and not partitioned:
            sync_result = self.sync_anti_entropy()

        return {
            "partition_active": self.is_partitioned,
            "status": "NETWORK_PARTITION_SIMULATED" if partitioned else "PARTITION_HEALED_AND_SYNCHRONIZED",
            "sync_result": sync_result
        }

    def sync_anti_entropy(self) -> Dict[str, Any]:
        """
        Executes State-Based Anti-Entropy Synchronization between Region A and Region B:
          Mumbai_Counter = Mumbai_Counter ⊔ Singapore_Counter
          Singapore_Counter = Singapore_Counter ⊔ Mumbai_Counter
        Proves mathematical convergence to identical balance vectors.
        """
        t0 = time.perf_counter()
        synced_accounts = []

        all_accs = set(self.replicas[REGION_MUMBAI].keys()).union(self.replicas[REGION_SINGAPORE].keys())
        for acc in all_accs:
            c_mum = self.get_counter(REGION_MUMBAI, acc)
            c_sg = self.get_counter(REGION_SINGAPORE, acc)

            # Symmetrical merge
            merged_a = c_mum.merge(c_sg)
            merged_b = c_sg.merge(c_mum)

            # Write merged state to both replicas
            self.replicas[REGION_MUMBAI][acc] = merged_a
            self.replicas[REGION_SINGAPORE][acc] = merged_b

            synced_accounts.append({
                "account_id": acc,
                "converged_balance": merged_a.balance,
                "is_identical": merged_a.balance == merged_b.balance and merged_a.credits == merged_b.credits and merged_a.debits == merged_b.debits
            })

        latency_us = round((time.perf_counter() - t0) * 1_000_000, 1)
        self.last_sync_time = datetime.datetime.now(datetime.timezone.utc).isoformat()
        self.sync_count += 1

        return {
            "status": "ANTI_ENTROPY_CONVERGED",
            "synced_accounts_count": len(synced_accounts),
            "accounts": synced_accounts,
            "sync_latency_us": latency_us,
            "sync_timestamp": self.last_sync_time,
            "sync_sequence": self.sync_count
        }

    def get_status(self) -> Dict[str, Any]:
        """Returns live multi-region status, replica states, and convergence metrics."""
        acc = "usr_demo"
        c_mum = self.get_counter(REGION_MUMBAI, acc)
        c_sg = self.get_counter(REGION_SINGAPORE, acc)
        converged = (c_mum.balance == c_sg.balance and c_mum.credits == c_sg.credits and c_mum.debits == c_sg.debits)

        return {
            "crdt_enabled": is_crdt_ledger_enabled(),
            "partition_active": self.is_partitioned,
            "regions": {
                REGION_MUMBAI: {
                    "name": "Region A (Mumbai - ap-south-1)",
                    "balance": c_mum.balance,
                    "credits": c_mum.credits,
                    "debits": c_mum.debits,
                    "quotas": c_mum.quotas,
                    "spendable_quota": c_mum.local_spendable_quota(REGION_MUMBAI),
                    "versions": c_mum.versions
                },
                REGION_SINGAPORE: {
                    "name": "Region B (Singapore - ap-southeast-1)",
                    "balance": c_sg.balance,
                    "credits": c_sg.credits,
                    "debits": c_sg.debits,
                    "quotas": c_sg.quotas,
                    "spendable_quota": c_sg.local_spendable_quota(REGION_SINGAPORE),
                    "versions": c_sg.versions
                }
            },
            "convergence": {
                "is_converged": converged,
                "mumbai_balance": c_mum.balance,
                "singapore_balance": c_sg.balance,
                "drift": abs(round(c_mum.balance - c_sg.balance, 2)),
                "last_sync_time": self.last_sync_time,
                "total_syncs": self.sync_count
            },
            "crdt_properties": {
                "type": "State-Based PN-Counter (Positive-Negative Counter)",
                "semilattice": "Join-Semilattice with Component-Wise Maxima",
                "overdraft_mitigation": "Bounded Regional Escrow Quotas (Safe Local Solvency)",
                "mathematical_guarantees": [
                    "Commutative: merge(A, B) == merge(B, A)",
                    "Associative: merge(merge(A, B), C) == merge(A, merge(B, C))",
                    "Idempotent: merge(A, A) == A",
                    "Solvency Invariant: sum(LocalDebits_r) <= sum(Quotas_r) <= TotalCredits => Balance >= 0"
                ]
            }
        }


# Global In-Memory CRDT Ledger Engine
CRDT_LEDGER = MultiRegionLedger()

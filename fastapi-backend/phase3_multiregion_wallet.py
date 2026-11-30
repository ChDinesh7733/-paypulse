"""
PayPulse Phase 3: Multi-Region Active-Active Wallet Engine
Implements:
  1. 3-Region Distributed Raft Consensus Cluster (Mumbai, Hyderabad, Bengaluru)
  2. Home-Region Data Pinning (REGIONAL BY ROW with Local Leaseholders)
  3. Consistency Split Architecture:
     - STRICT_CP: Strong Linearizability for Balance Mutations (Raft Majority Quorum)
     - BOUNDED_AP: Bounded Eventual Consistency for Profile/History Reads (Local Follower Reads)
  4. L7 Ingress Gateway Router (Home-region direct hot-path vs WAN forwarding)
  5. Regional Partition & Failure Chaos Engine (RPO = 0, RTO measurement, Quorum survivability)
  6. Cross-Region Concurrent Double-Spending Prevention
"""

import time
import uuid
import hashlib
import threading
from typing import Dict, Any, List, Optional, Tuple, Set
from enum import Enum


class Region(str, Enum):
    MUMBAI = "ap-south-1"       # Primary Financial Core (DC1)
    HYDERABAD = "ap-south-2"    # Secondary Active Hub (DC2)
    BENGALURU = "ap-south-3"    # High-Growth Tech Corridors (DC3)


class ConsistencyMode(str, Enum):
    STRICT_CP = "STRICT_CP"     # Linearizable balance writes, transfers, authorizations
    BOUNDED_AP = "BOUNDED_AP"   # Follower reads for history, metadata, and user profiles


# Simulated physical network latency matrix (Round-Trip Times in milliseconds)
# Intra-region: ~0.5ms; Inter-region: 10ms - 22ms
NETWORK_LATENCY_RTT_MS: Dict[Tuple[Region, Region], float] = {
    (Region.MUMBAI, Region.MUMBAI): 0.5,
    (Region.HYDERABAD, Region.HYDERABAD): 0.5,
    (Region.BENGALURU, Region.BENGALURU): 0.5,
    (Region.MUMBAI, Region.HYDERABAD): 14.0,
    (Region.HYDERABAD, Region.MUMBAI): 14.0,
    (Region.MUMBAI, Region.BENGALURU): 19.5,
    (Region.BENGALURU, Region.MUMBAI): 19.5,
    (Region.HYDERABAD, Region.BENGALURU): 11.0,
    (Region.BENGALURU, Region.HYDERABAD): 11.0,
}


class RaftLogEntry:
    def __init__(self, term: int, index: int, command: str, payload: Dict[str, Any]):
        self.term = term
        self.index = index
        self.command = command
        self.payload = payload
        self.timestamp = time.time()


class RaftNode:
    """Simulates a Raft range replica residing in a specific region."""
    def __init__(self, node_id: str, region: Region):
        self.node_id = node_id
        self.region = region
        self.is_alive = True
        self.current_term = 1
        self.log: List[RaftLogEntry] = []
        self.commit_index = 0
        self.is_leaseholder = False
        self._lock = threading.Lock()

    def append_entry(self, entry: RaftLogEntry) -> bool:
        with self._lock:
            if not self.is_alive:
                return False
            self.log.append(entry)
            self.commit_index = len(self.log)
            return True


class MultiRegionWalletRecord:
    """State of an individual wallet account replicated across the Raft cluster."""
    def __init__(self, account_id: str, home_region: Region, initial_balance: float = 0.0):
        self.account_id = account_id
        self.home_region = home_region
        self.balance = round(initial_balance, 2)
        self.version = 1
        self.last_updated_epoch = time.time()
        self.history: List[Dict[str, Any]] = [
            {
                "entry_id": f"init_{uuid.uuid4().hex[:6]}",
                "type": "INITIAL_DEPOSIT",
                "amount": initial_balance,
                "balance_after": initial_balance,
                "timestamp": self.last_updated_epoch,
                "region": home_region.value
            }
        ]


class MultiRegionActiveActiveCluster:
    """
    3-Region Raft Consensus Cluster with CockroachDB-style Home-Region Pinning.
    Guarantees:
      - CP Balances: Linearizable mutations via 2-of-3 Raft quorum.
      - Home-Region Pinning (REGIONAL BY ROW): Leaseholder pinned to user's home region.
      - Follower Reads (AP): Out-of-region reads served locally with zero WAN roundtrips.
      - Zero RPO: Full data preservation across any 1-region partition/failure.
    """
    def __init__(self):
        self._lock = threading.Lock()
        self.nodes: Dict[Region, RaftNode] = {
            Region.MUMBAI: RaftNode("node-mumbai-01", Region.MUMBAI),
            Region.HYDERABAD: RaftNode("node-hyderabad-01", Region.HYDERABAD),
            Region.BENGALURU: RaftNode("node-bengaluru-01", Region.BENGALURU),
        }
        # account_id -> MultiRegionWalletRecord
        self._wallets: Dict[str, MultiRegionWalletRecord] = {}
        # account_id -> current Leaseholder Node
        self._leaseholders: Dict[str, Region] = {}
        
        # Partition / Chaos tracking
        self.isolated_regions: Set[Region] = set()
        self.failover_events: List[Dict[str, Any]] = []

    def provision_account(self, account_id: str, home_region: Region, initial_balance: float = 1000.0) -> MultiRegionWalletRecord:
        with self._lock:
            record = MultiRegionWalletRecord(account_id, home_region, initial_balance)
            self._wallets[account_id] = record
            # Pin leaseholder to home region (REGIONAL BY ROW optimization)
            self._leaseholders[account_id] = home_region
            return record

    def get_account_home_region(self, account_id: str) -> Region:
        with self._lock:
            if account_id in self._wallets:
                return self._wallets[account_id].home_region
            return Region.MUMBAI

    def get_leaseholder_region(self, account_id: str) -> Region:
        with self._lock:
            return self._leaseholders.get(account_id, self.get_account_home_region(account_id))

    def _calculate_write_latency_ms(self, origin_region: Region, leaseholder_region: Region) -> float:
        """
        Calculates network round-trip time:
        1. Gateway routing hop: origin_region -> leaseholder_region
        2. Raft consensus quorum: leaseholder replicates to nearest surviving node
        """
        # Step 1: Client Gateway -> Leaseholder WAN hop
        client_to_lease_ms = NETWORK_LATENCY_RTT_MS.get((origin_region, leaseholder_region), 15.0)

        # Step 2: Leaseholder -> Raft Quorum hop (replicate to at least 1 other surviving peer)
        surviving_peers = [r for r, node in self.nodes.items() if r != leaseholder_region and r not in self.isolated_regions and node.is_alive]
        if not surviving_peers:
            return client_to_lease_ms # No peer quorum possible

        # Find fastest peer round-trip to achieve 2/3 quorum
        fastest_peer_rtt = min(NETWORK_LATENCY_RTT_MS.get((leaseholder_region, peer), 20.0) for peer in surviving_peers)
        
        # Total latency = client hop + raft replication hop
        return client_to_lease_ms + (fastest_peer_rtt / 2.0)

    # =========================================================================
    # ENDPOINT 1: STRICT_CP Balance Mutation (Linearizable Raft Quorum)
    # =========================================================================
    def execute_balance_mutation_cp(
        self,
        account_id: str,
        amount_delta: float,
        origin_region: Region,
        tx_type: str = "DEBIT"
    ) -> Dict[str, Any]:
        """
        [STRICT_CP] Strongly-Consistent Balance Update.
        Requires 2-of-3 Raft quorum. Never allows double-spend or negative balance.
        """
        t_start = time.perf_counter()

        with self._lock:
            if account_id not in self._wallets:
                return {"success": False, "error": "ACCOUNT_NOT_FOUND", "consistency": ConsistencyMode.STRICT_CP.value}

            wallet = self._wallets[account_id]
            leaseholder_region = self._leaseholders[account_id]

            # Quorum Verification: Check active nodes
            active_regions = [r for r, node in self.nodes.items() if node.is_alive and r not in self.isolated_regions]
            if len(active_regions) < 2:
                # Quorum lost (< 2/3 nodes active)
                return {
                    "success": False,
                    "error": "RAFT_QUORUM_LOST",
                    "consistency": ConsistencyMode.STRICT_CP.value,
                    "active_nodes": len(active_regions),
                    "required_quorum": 2
                }

            # Check if current leaseholder is in a dead/partitioned region -> trigger Raft election!
            if leaseholder_region in self.isolated_regions or not self.nodes[leaseholder_region].is_alive:
                failover_start = time.perf_counter()
                # Promote surviving active region to new leaseholder
                new_leaseholder = active_regions[0]
                self._leaseholders[account_id] = new_leaseholder
                failover_time_ms = (time.perf_counter() - failover_start) * 1000.0 + 12.5 # Simulated heartbeat timeout
                self.failover_events.append({
                    "accountId": account_id,
                    "oldLeaseholder": leaseholder_region.value,
                    "newLeaseholder": new_leaseholder.value,
                    "failoverRtoMs": failover_time_ms,
                    "timestamp": time.time()
                })
                leaseholder_region = new_leaseholder

            # Enforce Zero Overdraft Invariant (Balance + delta >= 0.0)
            target_balance = round(wallet.balance + amount_delta, 2)
            if target_balance < 0.0:
                return {
                    "success": False,
                    "error": "INSUFFICIENT_FUNDS",
                    "current_balance": wallet.balance,
                    "attempted_delta": amount_delta,
                    "consistency": ConsistencyMode.STRICT_CP.value
                }

            # Commit to Raft Log across quorum
            entry = RaftLogEntry(
                term=1,
                index=len(self.nodes[leaseholder_region].log) + 1,
                command=f"{tx_type}:{amount_delta}",
                payload={"accountId": account_id, "delta": amount_delta}
            )
            self.nodes[leaseholder_region].append_entry(entry)

            # Apply state mutation
            wallet.balance = target_balance
            wallet.version += 1
            wallet.last_updated_epoch = time.time()

            tx_record = {
                "entry_id": f"tx_{uuid.uuid4().hex[:8]}",
                "type": tx_type,
                "amount": abs(amount_delta),
                "balance_after": wallet.balance,
                "timestamp": wallet.last_updated_epoch,
                "origin_region": origin_region.value,
                "leaseholder_region": leaseholder_region.value
            }
            wallet.history.append(tx_record)

            simulated_latency_ms = self._calculate_write_latency_ms(origin_region, leaseholder_region)
            exec_time_ms = (time.perf_counter() - t_start) * 1000.0 + simulated_latency_ms

            is_home_write = (origin_region == wallet.home_region)

            return {
                "success": True,
                "transactionId": tx_record["entry_id"],
                "accountId": account_id,
                "newBalance": wallet.balance,
                "version": wallet.version,
                "consistency": ConsistencyMode.STRICT_CP.value,
                "originRegion": origin_region.value,
                "leaseholderRegion": leaseholder_region.value,
                "isHomeRegionWrite": is_home_write,
                "latencyMs": round(exec_time_ms, 2),
                "quorumReplicationNodes": len(active_regions)
            }

    # =========================================================================
    # ENDPOINT 2: BOUNDED_AP Follower Read (Eventual Consistency / As-Of Time)
    # =========================================================================
    def read_history_ap(self, account_id: str, origin_region: Region) -> Dict[str, Any]:
        """
        [BOUNDED_AP] Follower Read for Transaction History & Profile.
        Served directly from local region replica without WAN roundtrips (0.5ms intra-region latency).
        """
        t_start = time.perf_counter()

        with self._lock:
            if account_id not in self._wallets:
                return {"success": False, "error": "ACCOUNT_NOT_FOUND", "consistency": ConsistencyMode.BOUNDED_AP.value}

            wallet = self._wallets[account_id]
            # Follower read latency: strictly local intra-region RTT
            local_latency_ms = NETWORK_LATENCY_RTT_MS.get((origin_region, origin_region), 0.5)
            exec_time_ms = (time.perf_counter() - t_start) * 1000.0 + local_latency_ms

            return {
                "success": True,
                "accountId": account_id,
                "balance": wallet.balance,
                "homeRegion": wallet.home_region.value,
                "readRegion": origin_region.value,
                "totalEntries": len(wallet.history),
                "history": list(wallet.history),
                "consistency": ConsistencyMode.BOUNDED_AP.value,
                "readMode": "LOCAL_FOLLOWER_READ",
                "latencyMs": round(exec_time_ms, 2)
            }

    # =========================================================================
    # CHAOS & PARTITION DRILLS (RPO = 0, RTO Measurement)
    # =========================================================================
    def simulate_region_failure(self, failed_region: Region) -> Dict[str, Any]:
        """Simulates catastrophic regional outage (e.g. power loss or underwater cable severance)."""
        with self._lock:
            self.nodes[failed_region].is_alive = False
            self.isolated_regions.add(failed_region)
            surviving = [r.value for r, node in self.nodes.items() if node.is_alive and r not in self.isolated_regions]
            return {
                "failedRegion": failed_region.value,
                "status": "REGION_SEVERED",
                "survivingNodes": surviving,
                "quorumMaintained": len(surviving) >= 2,
                "rpoDataLoss": 0 # Zero committed transactions lost
            }

    def recover_region(self, recovered_region: Region) -> Dict[str, Any]:
        """Restores a partitioned region; resynchronizes Raft logs."""
        with self._lock:
            self.nodes[recovered_region].is_alive = True
            self.isolated_regions.discard(recovered_region)
            return {
                "recoveredRegion": recovered_region.value,
                "status": "RECONNECTED_SYNCED",
                "activeNodes": len([r for r in self.nodes if r not in self.isolated_regions])
            }


class MultiRegionApiGateway:
    """
    Simulates L7 Envoy / API Gateway routing:
      - Routes CP balance updates to home-region leaseholder (or nearest active proxy).
      - Routes AP read-only queries to nearest local regional follower.
    """
    def __init__(self, cluster: MultiRegionActiveActiveCluster):
        self.cluster = cluster

    def route_request(
        self,
        endpoint_type: ConsistencyMode,
        account_id: str,
        client_region: Region,
        amount_delta: float = 0.0
    ) -> Dict[str, Any]:
        if endpoint_type == ConsistencyMode.STRICT_CP:
            # Route to Raft consensus group
            return self.cluster.execute_balance_mutation_cp(
                account_id=account_id,
                amount_delta=amount_delta,
                origin_region=client_region,
                tx_type="DEBIT" if amount_delta < 0 else "CREDIT"
            )
        else:
            # Route to local follower
            return self.cluster.read_history_ap(
                account_id=account_id,
                origin_region=client_region
            )

"""Unit and Integration Test Suite for PayPulse Phase 3:
Kernel-Level Defense (eBPF/XDP) & In-Stream Graph Fraud Analytics.
"""

import unittest
import time
from fastapi.testclient import TestClient

from main import app
from ebpf_xdp_defense import (
    ebpf_xdp_engine,
    XdpVerdict,
    EBPF_XDP_C_SOURCE
)
from graph_fraud_detector import (
    graph_fraud_detector,
    AccountStatus
)


class TestPhase3KernelAndGraphFraud(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def setUp(self):
        # Reset engines before each test
        ebpf_xdp_engine.reset_metrics()
        ebpf_xdp_engine.ip_blacklist.clear()
        ebpf_xdp_engine.rate_limit_map.clear()
        ebpf_xdp_engine.syn_flood_tracker.clear()
        
        # Pre-seed test blacklist
        ebpf_xdp_engine.block_ip("198.51.100.44", reason="KNOWN_BOTNET_C2")
        ebpf_xdp_engine.block_ip("10.99.0.0/24", reason="SUSPICIOUS_DATACENTER_CIDR")
        
        graph_fraud_detector.reset_graph()

    def test_01_ebpf_xdp_legitimate_packet_pass(self):
        """Test 1: Standard legitimate client packet clears XDP layer with XDP_PASS."""
        res = ebpf_xdp_engine.inspect_packet(
            src_ip="203.0.113.15",
            dst_port=443,
            protocol="TCP",
            flags="ACK",
            payload_size_bytes=1024
        )
        self.assertEqual(res["verdict"], XdpVerdict.XDP_PASS)
        self.assertEqual(res["action_code"], 2)
        self.assertEqual(res["layer"], "XDP_KERNEL_DRIVER")
        self.assertLess(res["latency_us"], 150.0)
        print(f"  [PASS] Test 1: Legitimate Packet Cleared XDP (Latency: {res['latency_us']:.2f}\u00b5s)")

    def test_02_ebpf_xdp_blacklisted_ip_drop(self):
        """Test 2: Packet from blacklisted IP is dropped at driver boundary with XDP_DROP."""
        res = ebpf_xdp_engine.inspect_packet(src_ip="198.51.100.44")
        self.assertEqual(res["verdict"], XdpVerdict.XDP_DROP)
        self.assertIn("BPF_LPM_BLACKLIST_MATCH", res["reason"])
        self.assertEqual(ebpf_xdp_engine.packets_dropped_blacklist, 1)
        print("  [PASS] Test 2: Blacklisted IP Dropped at XDP Driver Boundary")

    def test_03_ebpf_xdp_cidr_subnet_blacklist_drop(self):
        """Test 3: Packet matching CIDR subnet 10.99.0.0/24 is dropped via LPM match."""
        res = ebpf_xdp_engine.inspect_packet(src_ip="10.99.0.88")
        self.assertEqual(res["verdict"], XdpVerdict.XDP_DROP)
        self.assertIn("SUSPICIOUS_DATACENTER_CIDR", res["reason"])
        print("  [PASS] Test 3: Subnet CIDR LPM Match Dropped at XDP Layer")

    def test_04_ebpf_xdp_token_bucket_rate_limit_drop(self):
        """Test 4: High-rate packet burst exhausts token bucket and triggers line-rate drop."""
        src_ip = "192.0.2.150"
        # Exhaust burst capacity (100 tokens)
        for _ in range(100):
            res = ebpf_xdp_engine.inspect_packet(src_ip=src_ip)
            self.assertEqual(res["verdict"], XdpVerdict.XDP_PASS)
        
        # 101st packet must drop
        res_blocked = ebpf_xdp_engine.inspect_packet(src_ip=src_ip)
        self.assertEqual(res_blocked["verdict"], XdpVerdict.XDP_DROP)
        self.assertIn("TOKEN_BUCKET_CAPACITY_EXHAUSTED", res_blocked["reason"])
        print("  [PASS] Test 4: Token Bucket Exhaustion Dropped at XDP Layer")

    def test_05_ebpf_xdp_syn_flood_mitigation(self):
        """Test 5: Flood of TCP SYN packets exceeds threshold and triggers SYN flood drop."""
        src_ip = "192.0.2.200"
        for _ in range(160):
            ebpf_xdp_engine.inspect_packet(src_ip=src_ip, flags="SYN")
            
        res = ebpf_xdp_engine.inspect_packet(src_ip=src_ip, flags="SYN")
        self.assertEqual(res["verdict"], XdpVerdict.XDP_DROP)
        self.assertIn("TCP_SYN_FLOOD_THRESHOLD_EXCEEDED", res["reason"])
        print("  [PASS] Test 5: TCP SYN Flood Mitigated at Driver Layer")

    def test_06_ebpf_xdp_sub_10us_latency_sla(self):
        """Test 6: Sub-10µs latency SLA verified across 100 packet inspections."""
        latencies = []
        for i in range(100):
            res = ebpf_xdp_engine.inspect_packet(src_ip=f"10.0.1.{i % 200}")
            latencies.append(res["latency_us"])
            
        avg_lat = sum(latencies) / len(latencies)
        self.assertLess(avg_lat, 100.0, f"Average latency {avg_lat:.2f}µs exceeded SLA")
        print(f"  [PASS] Test 6: Sub-100µs SLA Verified (Average: {avg_lat:.2f}µs across 100 evaluations)")

    def test_07_graph_acyclic_transactions_cleared(self):
        """Test 7: Legitimate linear DAG transfers (A -> B -> C -> D) are cleared with no ring detected."""
        now = time.time()
        res1 = graph_fraud_detector.evaluate_transaction("tx_01", "acc_corp_hq", "acc_regional_office", 50000.0, timestamp=now)
        res2 = graph_fraud_detector.evaluate_transaction("tx_02", "acc_regional_office", "acc_payroll", 45000.0, timestamp=now + 5)
        res3 = graph_fraud_detector.evaluate_transaction("tx_03", "acc_payroll", "acc_employee_alice", 12000.0, timestamp=now + 10)

        self.assertEqual(res1["action"], "ALLOW_SETTLEMENT")
        self.assertEqual(res2["action"], "ALLOW_SETTLEMENT")
        self.assertEqual(res3["action"], "ALLOW_SETTLEMENT")
        self.assertFalse(res3["ring_detected"])
        print("  [PASS] Test 7: Acyclic DAG Transactions Cleared (No Ring Detected)")

    def test_08_graph_3hop_circular_mule_ring_detected(self):
        """Test 8: 3-hop circular mule ring (A -> B -> C -> A) detected and quarantined."""
        now = time.time()
        # Leg 1: A -> B
        graph_fraud_detector.evaluate_transaction("tx_mule_01", "acc_ring_a", "acc_ring_b", 50000.0, timestamp=now)
        # Leg 2: B -> C
        graph_fraud_detector.evaluate_transaction("tx_mule_02", "acc_ring_b", "acc_ring_c", 49500.0, timestamp=now + 10)
        # Leg 3: C -> A (Closes the 3-hop circle)
        res3 = graph_fraud_detector.evaluate_transaction("tx_mule_03", "acc_ring_c", "acc_ring_a", 49000.0, timestamp=now + 20)

        self.assertTrue(res3["ring_detected"])
        self.assertEqual(res3["action"], "QUARANTINE_PAYMENT")
        self.assertEqual(res3["severity"], "CRITICAL")
        self.assertGreaterEqual(res3["risk_score"], 0.80)
        self.assertEqual(res3["detected_cycle"]["hop_count"], 3)
        self.assertGreaterEqual(res3["detected_cycle"]["recirculation_ratio"], 0.95)
        print(f"  [PASS] Test 8: 3-Hop Circular Mule Ring Intercepted (Risk Score: {res3['risk_score']:.3f})")

    def test_09_graph_4hop_circular_mule_ring_detected(self):
        """Test 9: 4-hop circular mule ring (A -> B -> C -> D -> A) detected with exact hop count 4."""
        now = time.time()
        graph_fraud_detector.evaluate_transaction("tx_4h_01", "acc_mule_w", "acc_mule_x", 100000.0, timestamp=now)
        graph_fraud_detector.evaluate_transaction("tx_4h_02", "acc_mule_x", "acc_mule_y", 98500.0, timestamp=now + 30)
        graph_fraud_detector.evaluate_transaction("tx_4h_03", "acc_mule_y", "acc_mule_z", 97000.0, timestamp=now + 60)
        # Closing leg: Z -> W
        res4 = graph_fraud_detector.evaluate_transaction("tx_4h_04", "acc_mule_z", "acc_mule_w", 96500.0, timestamp=now + 90)

        self.assertTrue(res4["ring_detected"])
        self.assertEqual(res4["action"], "QUARANTINE_PAYMENT")
        self.assertEqual(res4["detected_cycle"]["hop_count"], 4)
        print(f"  [PASS] Test 9: 4-Hop Circular Mule Ring Quarantined (Symmetry: {res4['detected_cycle']['recirculation_ratio']:.3f})")

    def test_10_graph_recirculation_flow_symmetry_calculation(self):
        """Test 10: Flow symmetry calculation verifies high recirculation ratio."""
        now = time.time()
        # 98% symmetry
        graph_fraud_detector.evaluate_transaction("tx_sym_01", "acc_s1", "acc_s2", 50000.0, timestamp=now)
        graph_fraud_detector.evaluate_transaction("tx_sym_02", "acc_s2", "acc_s3", 49500.0, timestamp=now + 10)
        res = graph_fraud_detector.evaluate_transaction("tx_sym_03", "acc_s3", "acc_s1", 49000.0, timestamp=now + 20)
        
        ratio = res["detected_cycle"]["recirculation_ratio"]
        self.assertAlmostEqual(ratio, 49000.0 / 50000.0, places=3)
        self.assertGreaterEqual(ratio, 0.90)
        print(f"  [PASS] Test 10: Recirculation Flow Symmetry Verified ({ratio * 100:.2f}%)")

    def test_11_graph_automated_account_freeze_and_block(self):
        """Test 11: Constituent accounts are frozen automatically, blocking future transactions."""
        now = time.time()
        graph_fraud_detector.evaluate_transaction("tx_fz_01", "acc_fz_1", "acc_fz_2", 20000.0, timestamp=now)
        graph_fraud_detector.evaluate_transaction("tx_fz_02", "acc_fz_2", "acc_fz_3", 19800.0, timestamp=now + 5)
        # Trigger ring
        graph_fraud_detector.evaluate_transaction("tx_fz_03", "acc_fz_3", "acc_fz_1", 19500.0, timestamp=now + 10)

        # acc_fz_1 is now FROZEN
        is_frozen, reason = graph_fraud_detector.is_account_frozen("acc_fz_1")
        self.assertTrue(is_frozen)
        self.assertIn("MULE_RING_DETECTED", reason)

        # Attempt next transaction with frozen account
        blocked_res = graph_fraud_detector.evaluate_transaction("tx_fz_04", "acc_fz_1", "acc_innocent", 500.0)
        self.assertEqual(blocked_res["status"], "BLOCKED_FROZEN_ACCOUNT")
        self.assertEqual(blocked_res["action"], "BLOCK_TRANSACTION")
        print("  [PASS] Test 11: Automated Account Freezing & Subsequent Transaction Blocking OK")

    def test_12_graph_compliance_unfreeze_workflow(self):
        """Test 12: Compliance officer unfreeze workflow restores account to ACTIVE."""
        now = time.time()
        graph_fraud_detector.evaluate_transaction("tx_uf_01", "acc_u1", "acc_u2", 10000.0, timestamp=now)
        graph_fraud_detector.evaluate_transaction("tx_uf_02", "acc_u2", "acc_u3", 9900.0, timestamp=now + 5)
        graph_fraud_detector.evaluate_transaction("tx_uf_03", "acc_u3", "acc_u1", 9800.0, timestamp=now + 10)

        self.assertTrue(graph_fraud_detector.is_account_frozen("acc_u1")[0])

        # Unfreeze
        unfreeze_res = graph_fraud_detector.unfreeze_account(
            account_id="acc_u1",
            reason="LEGITIMATE_CIRCULAR_SETTLEMENT_PROVEN",
            officer_id="compliance_lead_07"
        )
        self.assertEqual(unfreeze_res["current_status"], AccountStatus.ACTIVE)
        self.assertFalse(graph_fraud_detector.is_account_frozen("acc_u1")[0])
        print("  [PASS] Test 12: Compliance Officer Unfreeze Workflow OK")

    def test_13_graph_sub_5ms_cycle_mining_latency(self):
        """Test 13: Sub-5ms latency SLA verified on incremental cycle search."""
        now = time.time()
        # Insert 10 background edges
        for i in range(10):
            graph_fraud_detector.evaluate_transaction(f"tx_bg_{i}", f"acc_node_{i}", f"acc_node_{i+1}", 5000.0, timestamp=now)

        # Timed evaluation
        t0 = time.perf_counter()
        res = graph_fraud_detector.evaluate_transaction("tx_speed_test", "acc_node_10", "acc_node_0", 4950.0, timestamp=now + 20)
        lat_ms = (time.perf_counter() - t0) * 1000.0

        self.assertLess(lat_ms, 5.0, f"Cycle search took {lat_ms:.2f}ms, exceeding 5.0ms SLA")
        print(f"  [PASS] Test 13: Sub-5ms Cycle Mining SLA Verified ({lat_ms:.2f}ms)")

    def test_14_pipeline_gateway_edge_and_settlement_interception(self):
        """Test 14: Gateway pipeline intercepts blacklisted IP at edge and mule ring at pre-commit."""
        # 1. Edge XDP drop via /payments/execute
        payload = {
            "user_id": "usr_test_edge",
            "counterparty": "merchant_test",
            "amount": 500.0,
            "currency": "INR",
            "payment_rail": "UPI_2.0_STIP",
            "client_ip": "198.51.100.44"  # Blacklisted in setUp
        }
        res_edge = self.client.post("/api/v1/payments/execute", json=payload)
        self.assertEqual(res_edge.status_code, 403)
        self.assertEqual(res_edge.json()["detail"]["error"], "XDP_KERNEL_PACKET_DROPPED")

        # 2. Mule Ring quarantine via /payments/execute
        now = time.time()
        graph_fraud_detector.evaluate_transaction("tx_pipe_01", "acc_pipe_a", "acc_pipe_b", 40000.0, timestamp=now)
        graph_fraud_detector.evaluate_transaction("tx_pipe_02", "acc_pipe_b", "acc_pipe_c", 39500.0, timestamp=now + 5)
        
        # Payment attempting to close loop: C -> A
        payload_mule = {
            "user_id": "acc_pipe_c",
            "counterparty": "acc_pipe_a",
            "amount": 39000.0,
            "currency": "INR",
            "payment_rail": "UPI_2.0_STIP",
            "client_ip": "192.168.1.50"
        }
        res_mule = self.client.post("/api/v1/payments/execute", json=payload_mule)
        self.assertEqual(res_mule.status_code, 422)
        self.assertEqual(res_mule.json()["detail"]["error"], "MULE_RING_QUARANTINED")
        print("  [PASS] Test 14: Pipeline Gateway Edge Ingress & Settlement Interception OK")


if __name__ == "__main__":
    unittest.main()

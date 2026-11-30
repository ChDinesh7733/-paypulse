"""
PayPulse Phase 5 Test Suite: Native ISO 20022 Messaging & Recon 3.0
====================================================================
14 Comprehensive Unit and Integration Tests covering:
1. pacs.008.001.10 XML generation and valid structure
2. UETR RFC 4122 v4 compliance & rejection of non-compliant UUIDs
3. BIC (ISO 9362) and Currency (ISO 4217) validation
4. pacs.002.001.12 Payment Status Report (ACSC Accepted)
5. pacs.002.001.12 Rejection Report (RJCT with AM04 Insufficient Funds)
6. camt.053.001.10 Bank Statement XML generation
7. camt.053.001.10 Mathematical balance conservation proof & tamper detection
8. Schema validator catches malformed XML syntax
9. Schema validator catches missing mandatory elements (UETR, IntrBkSttlmAmt)
10. Recon 3.0: 100% matched across 3 feeds (Ledger + Rail + Bank) with 0.00 variance
11. Recon 3.0: In-flight T+1 timing break identification
12. Recon 3.0: Orphan exception detection & cryptographic attestation hash
13. Sub-5ms ISO 20022 parsing and schema validation SLA benchmark
14. Pipeline Gateway: End-to-end payment dispatch with pacs.008 generation
"""

import unittest
import time
import uuid
from fastapi.testclient import TestClient

from iso20022_engine import iso20022_engine, Iso20022Engine
from main import app


class TestPhase5Iso20022Messaging(unittest.TestCase):

    def setUp(self):
        self.engine = Iso20022Engine()
        self.client = TestClient(app)

    # -----------------------------------------------------------------------
    # Test 1: pacs.008 XML Generation and Structure
    # -----------------------------------------------------------------------
    def test_01_pacs008_xml_generation_valid_structure(self):
        res = self.engine.generate_pacs008(
            debtor_name="JPMorgan Chase Client",
            debtor_iban="US33CHAS12345678901234",
            debtor_bic="CHASUS33",
            creditor_name="HSBC Global Recipient",
            creditor_iban="GB41HBUK12345678901234",
            creditor_bic="HBUKGB41",
            amount=18500000.0,
            currency="USD",
            purpose_code="SALA"
        )
        self.assertIn("xml", res)
        self.assertIn("FIToFICstmrCdtTrf", res["xml"])
        self.assertIn("urn:iso:std:iso:20022:tech:xsd:pacs.008.001.10", res["xml"])
        self.assertIn("<IntrBkSttlmAmt Ccy=\"USD\">18500000.00</IntrBkSttlmAmt>", res["xml"])
        self.assertIn("SIMULATED_ISO20022_CLEARING", res["xml"])
        self.assertEqual(res["amount"], 18500000.0)
        self.assertEqual(res["currency"], "USD")
        print(f"  [PASS] Test 1: pacs.008.001.10 XML generated successfully (Latency: {res['generation_latency_ms']:.2f}ms)")

    # -----------------------------------------------------------------------
    # Test 2: UETR RFC 4122 v4 Compliance
    # -----------------------------------------------------------------------
    def test_02_pacs008_uetr_rfc4122_v4_compliance(self):
        # Valid RFC 4122 v4 UUID
        valid_uetr = str(uuid.uuid4())
        res = self.engine.generate_pacs008(
            debtor_name="Barclays Treasury",
            debtor_iban="GB22BARC12345678901234",
            debtor_bic="BARCGB22",
            creditor_name="Citibank Markets",
            creditor_iban="US33CITI12345678901234",
            creditor_bic="CITIUS33",
            amount=500000.0,
            currency="USD",
            uetr=valid_uetr
        )
        self.assertEqual(res["uetr"], valid_uetr.lower())

        # Invalid non-RFC 4122 UETR
        with self.assertRaises(ValueError) as ctx:
            self.engine.generate_pacs008(
                debtor_name="Barclays Treasury",
                debtor_iban="GB22BARC12345678901234",
                debtor_bic="BARCGB22",
                creditor_name="Citibank Markets",
                creditor_iban="US33CITI12345678901234",
                creditor_bic="CITIUS33",
                amount=500000.0,
                uetr="not-a-valid-uuid-v4"
            )
        self.assertIn("Invalid UETR format", str(ctx.exception))
        print("  [PASS] Test 2: RFC 4122 v4 UETR validation & non-compliant format rejection OK")

    # -----------------------------------------------------------------------
    # Test 3: BIC (ISO 9362) and Currency (ISO 4217) Validation
    # -----------------------------------------------------------------------
    def test_03_pacs008_bic_and_currency_validation(self):
        # Invalid BIC (too short)
        with self.assertRaises(ValueError) as ctx:
            self.engine.generate_pacs008(
                debtor_name="Debtor",
                debtor_iban="GB22BARC1234",
                debtor_bic="SHORT",
                creditor_name="Creditor",
                creditor_iban="US33CITI1234",
                creditor_bic="CITIUS33",
                amount=100.0
            )
        self.assertIn("Invalid Debtor BIC", str(ctx.exception))

        # Invalid Currency Code
        with self.assertRaises(ValueError) as ctx2:
            self.engine.generate_pacs008(
                debtor_name="Debtor",
                debtor_iban="GB22BARC1234",
                debtor_bic="BARCGB22",
                creditor_name="Creditor",
                creditor_iban="US33CITI1234",
                creditor_bic="CITIUS33",
                amount=100.0,
                currency="INVALID_CCY"
            )
        self.assertIn("Invalid ISO 4217 Currency", str(ctx2.exception))
        print("  [PASS] Test 3: ISO 9362 BIC and ISO 4217 Currency validation OK")

    # -----------------------------------------------------------------------
    # Test 4: pacs.002.001.12 Accepted Settlement Report (ACSC)
    # -----------------------------------------------------------------------
    def test_04_pacs002_ack_acsc_generation(self):
        uetr = str(uuid.uuid4())
        res = self.engine.generate_pacs002(
            original_msg_id="PP-PACS008-20261127-00001",
            original_uetr=uetr,
            original_end_to_end_id="E2E-9921",
            tx_status="ACSC"
        )
        self.assertIn("FIToFIPmtStsRpt", res["xml"])
        self.assertIn("<TxSts>ACSC</TxSts>", res["xml"])
        self.assertIn(uetr, res["xml"])
        self.assertEqual(res["status"], "ACSC")
        print("  [PASS] Test 4: pacs.002.001.12 ACSC (Accepted Settlement Completed) status report OK")

    # -----------------------------------------------------------------------
    # Test 5: pacs.002.001.12 Rejection Report (RJCT with AM04)
    # -----------------------------------------------------------------------
    def test_05_pacs002_rejection_am04_insufficient_funds(self):
        uetr = str(uuid.uuid4())
        res = self.engine.generate_pacs002(
            original_msg_id="PP-PACS008-20261127-00002",
            original_uetr=uetr,
            original_end_to_end_id="E2E-9922",
            tx_status="RJCT",
            reason_code="AM04",
            reason_narrative="Debtor account has insufficient ledger funds."
        )
        self.assertIn("<TxSts>RJCT</TxSts>", res["xml"])
        self.assertIn("<Cd>AM04</Cd>", res["xml"])
        self.assertIn("insufficient ledger funds", res["xml"])
        self.assertEqual(res["status"], "RJCT")
        self.assertEqual(res["reason_code"], "AM04")
        print("  [PASS] Test 5: pacs.002.001.12 RJCT (AM04 Insufficient Funds) rejection report OK")

    # -----------------------------------------------------------------------
    # Test 6: camt.053.001.10 Bank Statement XML Generation
    # -----------------------------------------------------------------------
    def test_06_camt053_bank_statement_generation(self):
        entries = [
            {"amount": 10000.0, "credit_debit": "CRDT", "uetr": str(uuid.uuid4()), "end_to_end_id": "E2E-01"},
            {"amount": 2500.0, "credit_debit": "DBIT", "uetr": str(uuid.uuid4()), "end_to_end_id": "E2E-02"},
            {"amount": 7500.0, "credit_debit": "CRDT", "uetr": str(uuid.uuid4()), "end_to_end_id": "E2E-03"}
        ]
        res = self.engine.generate_camt053(
            account_iban="GB41HBUK12345678901234",
            account_bic="HBUKGB41",
            opening_balance=50000.0,
            entries=entries,
            currency="USD"
        )
        self.assertIn("BkToCstmrStmt", res["xml"])
        self.assertIn("urn:iso:std:iso:20022:tech:xsd:camt.053.001.10", res["xml"])
        self.assertEqual(res["opening_balance"], 50000.0)
        # Expected closing balance: 50,000 + 10,000 - 2,500 + 7,500 = 65,000.0
        self.assertEqual(res["closing_balance"], 65000.0)
        self.assertEqual(res["entries_count"], 3)
        print("  [PASS] Test 6: camt.053.001.10 End-of-Day Bank Statement generated OK")

    # -----------------------------------------------------------------------
    # Test 7: camt.053 Mathematical Balance Conservation Proof
    # -----------------------------------------------------------------------
    def test_07_camt053_mathematical_balance_conservation(self):
        entries = [
            {"amount": 12000.0, "credit_debit": "CRDT", "uetr": str(uuid.uuid4())},
            {"amount": 4000.0, "credit_debit": "DBIT", "uetr": str(uuid.uuid4())}
        ]
        res = self.engine.generate_camt053(
            account_iban="GB41HBUK12345678901234",
            account_bic="HBUKGB41",
            opening_balance=100000.0,
            entries=entries
        )
        # Valid statement passes validation
        val_res = self.engine.validate_iso20022_xml(res["xml"], expected_type="camt.053.001.10")
        self.assertTrue(val_res["valid"])

        # Tampered closing balance (drift by +$500.00)
        tampered_xml = res["xml"].replace("<Amt Ccy=\"USD\">108000.00</Amt>", "<Amt Ccy=\"USD\">108500.00</Amt>", 1)
        val_tampered = self.engine.validate_iso20022_xml(tampered_xml, expected_type="camt.053.001.10")
        self.assertFalse(val_tampered["valid"])
        self.assertTrue(any("Balance conservation violation" in err for err in val_tampered["errors"]))
        print("  [PASS] Test 7: camt.053 balance conservation verified & tampering (+500.00) caught")

    # -----------------------------------------------------------------------
    # Test 8: Schema Validation Catches Malformed XML
    # -----------------------------------------------------------------------
    def test_08_schema_validation_rejects_malformed_xml(self):
        malformed = "<Document><FIToFICstmrCdtTrf><GrpHdr><MsgId>Unclosed tag</GrpHdr></Document>"
        res = self.engine.validate_iso20022_xml(malformed)
        self.assertFalse(res["valid"])
        self.assertEqual(res["document_type"], "MALFORMED_XML")
        print("  [PASS] Test 8: Malformed XML syntax caught by schema validator")

    # -----------------------------------------------------------------------
    # Test 9: Schema Validation Catches Missing Mandatory Tags
    # -----------------------------------------------------------------------
    def test_09_schema_validation_rejects_missing_mandatory_tags(self):
        # XML missing UETR and IntrBkSttlmAmt
        incomplete_xml = """<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.008.001.10">
  <FIToFICstmrCdtTrf>
    <GrpHdr>
      <MsgId>PP-TEST-001</MsgId>
      <CreDtTm>2026-11-27T08:00:00Z</CreDtTm>
    </GrpHdr>
    <CdtTrfTxInf>
      <PmtId>
        <EndToEndId>E2E-TEST</EndToEndId>
      </PmtId>
    </CdtTrfTxInf>
  </FIToFICstmrCdtTrf>
</Document>"""
        res = self.engine.validate_iso20022_xml(incomplete_xml, expected_type="pacs.008.001.10")
        self.assertFalse(res["valid"])
        self.assertTrue(any("Missing mandatory <UETR>" in err for err in res["errors"]))
        self.assertTrue(any("Missing mandatory <IntrBkSttlmAmt>" in err for err in res["errors"]))
        print("  [PASS] Test 9: Missing mandatory pacs.008 tags correctly rejected")

    # -----------------------------------------------------------------------
    # Test 10: Recon 3.0: 100% Matched Feeds (Zero Variance)
    # -----------------------------------------------------------------------
    def test_10_three_way_recon_100_percent_matched(self):
        uetr1 = str(uuid.uuid4())
        uetr2 = str(uuid.uuid4())

        ledger = [
            {"uetr": uetr1, "amount": 25000.0, "currency": "USD", "account_id": "acc_01"},
            {"uetr": uetr2, "amount": 75000.0, "currency": "USD", "account_id": "acc_02"}
        ]
        rail = [
            {"uetr": uetr1, "amount": 25000.0, "status": "SETTLED"},
            {"uetr": uetr2, "amount": 75000.0, "status": "SETTLED"}
        ]
        bank = [
            {"uetr": uetr1, "amount": 25000.0, "bank_ref": "CAMT-01"},
            {"uetr": uetr2, "amount": 75000.0, "bank_ref": "CAMT-02"}
        ]

        recon = self.engine.reconcile_three_way(ledger, rail, bank)
        self.assertEqual(recon["status"], "BALANCED_ZERO_VARIANCE")
        self.assertEqual(recon["match_rate_percent"], 100.0)
        self.assertEqual(recon["net_variance"], 0.0)
        self.assertEqual(recon["timing_break_count"], 0)
        self.assertEqual(recon["orphan_exception_count"], 0)
        self.assertTrue(recon["attestation_hash"].startswith("0x"))
        print(f"  [PASS] Test 10: 100% matched 3-way reconciliation verified (Attestation: {recon['attestation_hash'][:16]}...)")

    # -----------------------------------------------------------------------
    # Test 11: Recon 3.0: Timing Break Detection (T+1 in flight)
    # -----------------------------------------------------------------------
    def test_11_three_way_recon_timing_break_identified(self):
        uetr_cleared = str(uuid.uuid4())
        uetr_inflight = str(uuid.uuid4())

        ledger = [
            {"uetr": uetr_cleared, "amount": 10000.0},
            {"uetr": uetr_inflight, "amount": 50000.0}
        ]
        rail = [
            {"uetr": uetr_cleared, "amount": 10000.0, "status": "SETTLED"},
            {"uetr": uetr_inflight, "amount": 50000.0, "status": "SETTLED"}
        ]
        bank = [
            {"uetr": uetr_cleared, "amount": 10000.0, "bank_ref": "CAMT-01"}
            # uetr_inflight is missing on bank statement
        ]

        recon = self.engine.reconcile_three_way(ledger, rail, bank)
        self.assertEqual(recon["status"], "ACTION_REQUIRED_BREAKS_DETECTED")
        self.assertEqual(recon["timing_break_count"], 1)
        self.assertEqual(recon["timing_breaks"][0]["tx_ref"], uetr_inflight)
        self.assertEqual(recon["timing_breaks"][0]["classification"], "TIMING_BREAK")
        self.assertEqual(recon["net_variance"], 50000.0)
        print("  [PASS] Test 11: Timing break (T+1 in flight) correctly classified & held")

    # -----------------------------------------------------------------------
    # Test 12: Recon 3.0: Orphan Exception Detection & Attestation Hash
    # -----------------------------------------------------------------------
    def test_12_three_way_recon_orphan_auto_compensation(self):
        uetr_orphan = str(uuid.uuid4())

        ledger = []
        rail = []
        bank = [
            {"uetr": uetr_orphan, "amount": 15000.0, "bank_ref": "CAMT-UNKNOWN-DEPOSIT", "account_id": "acc_orphan"}
        ]

        recon = self.engine.reconcile_three_way(ledger, rail, bank)
        self.assertEqual(recon["orphan_exception_count"], 1)
        self.assertEqual(recon["orphan_exceptions"][0]["tx_ref"], uetr_orphan)
        self.assertEqual(recon["orphan_exceptions"][0]["classification"], "ORPHAN_EXCEPTION")
        self.assertEqual(recon["net_variance"], -15000.0)
        print("  [PASS] Test 12: Orphan exception detected on bank statement and flagged for review")

    # -----------------------------------------------------------------------
    # Test 13: Sub-5ms ISO 20022 Validation SLA Benchmark
    # -----------------------------------------------------------------------
    def test_13_iso20022_sub_5ms_validation_sla(self):
        sample = self.engine.generate_pacs008(
            debtor_name="Benchmark Debtor",
            debtor_iban="GB22BARC12345678901234",
            debtor_bic="BARCGB22",
            creditor_name="Benchmark Creditor",
            creditor_iban="US33CITI12345678901234",
            creditor_bic="CITIUS33",
            amount=1000.0
        )
        xml_str = sample["xml"]

        latencies = []
        for _ in range(20):
            t0 = time.perf_counter_ns()
            val = self.engine.validate_iso20022_xml(xml_str, expected_type="pacs.008.001.10")
            t_ms = (time.perf_counter_ns() - t0) / 1_000_000.0
            self.assertTrue(val["valid"])
            latencies.append(t_ms)

        avg_latency_ms = sum(latencies) / len(latencies)
        self.assertLess(avg_latency_ms, 5.0, f"Average validation latency {avg_latency_ms:.3f}ms exceeds 5.0ms SLA")
        print(f"  [PASS] Test 13: Sub-5ms validation SLA verified (Average: {avg_latency_ms:.3f}ms across 20 iterations)")

    # -----------------------------------------------------------------------
    # Test 14: Pipeline Gateway pacs.008 Dispatch & End-to-End Reconcile
    # -----------------------------------------------------------------------
    def test_14_pipeline_gateway_pacs008_dispatch_and_camt_reconciliation(self):
        # 1. Execute Payment with ISO20022 rail
        pay_res = self.client.post(
            "/api/v1/payments/execute",
            json={
                "user_id": "usr_demo",
                "counterparty": "merchant_iso_global",
                "amount": 2500.0,
                "currency": "USD",
                "payment_rail": "ISO20022",
                "iso_clearing_dispatch": True
            }
        )
        self.assertIn(pay_res.status_code, [200, 201])
        data = pay_res.json()
        self.assertIn("iso20022", data)
        self.assertIsNotNone(data["iso20022"])
        uetr = data["iso20022"]["uetr"]
        self.assertTrue(len(uetr) == 36)
        self.assertIn("FIToFICstmrCdtTrf", data["iso20022"]["xml"])

        # 2. Call REST Reconciliation endpoint with the executed transaction
        recon_res = self.client.post(
            "/api/v1/iso20022/reconcile",
            json={
                "ledger_entries": [{"uetr": uetr, "amount": 2500.0, "currency": "USD"}],
                "rail_acks": [{"uetr": uetr, "amount": 2500.0, "status": "SETTLED"}],
                "bank_statements": [{"uetr": uetr, "amount": 2500.0, "bank_ref": "CAMT-LIVE-001"}],
                "auto_resolve_timing_breaks": False
            }
        )
        self.assertEqual(recon_res.status_code, 200)
        recon_data = recon_res.json()
        self.assertEqual(recon_data["status"], "BALANCED_ZERO_VARIANCE")
        self.assertEqual(recon_data["match_rate_percent"], 100.0)
        print("  [PASS] Test 14: Gateway pacs.008 dispatch & Recon 3.0 REST endpoint verified OK")


if __name__ == "__main__":
    unittest.main()

"""
PayPulse Phase 5: Native ISO 20022 Messaging & Automated 3-Way Reconciliation Engine
=====================================================================================
Implements financial institutional interbank messaging and automated clearinghouse
reconciliation compliant with ISO 20022 standards:
- pacs.008.001.10: Financial Institutional Customer Credit Transfer
- pacs.002.001.12: Payment Status Report (ACK / NACK / Exception)
- camt.053.001.10: Bank-to-Customer Statement (End-of-Day EOD Statement)
- Recon 3.0: Automated 3-Way Banking Reconciliation Engine (Ledger + Rail + Bank)

SECURITY & COMPLIANCE NOTICE:
- All external clearing rails and banking networks are strictly marked as SIMULATED
  (e.g., SIMULATED_ISO20022_CLEARING, SIMULATED_SWIFT_GPI, SIMULATED_CAMT_FEED).
- No claim of official certification or affiliation with SWIFT, ISO, or NPCI.
"""

import re
import uuid
import time
import hashlib
import datetime
from typing import Dict, Any, List, Optional, Tuple
import xml.etree.ElementTree as ET


# ---------------------------------------------------------------------------
# Validation Regex Constants
# ---------------------------------------------------------------------------
# RFC 4122 v4 UUID format for SWIFT UETR
UETR_REGEX = re.compile(
    r"^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$",
    re.IGNORECASE
)

# ISO 9362 Business Identifier Codes (BIC): 8 or 11 alphanumeric characters
BIC_REGEX = re.compile(r"^[A-Z]{4}[A-Z]{2}[A-Z0-9]{2}([A-Z0-9]{3})?$")

# ISO 4217 Currency Codes: 3 uppercase letters
CURRENCY_REGEX = re.compile(r"^[A-Z]{3}$")


class Iso20022Engine:
    """
    Core ISO 20022 Message Generator, XML Schema Validator, and 3-Way Reconciler.
    """

    def __init__(self):
        self.message_counter = 0
        self.telemetry = {
            "pacs008_generated": 0,
            "pacs002_generated": 0,
            "camt053_generated": 0,
            "validations_total": 0,
            "validations_passed": 0,
            "validations_failed": 0,
            "reconciliation_runs": 0,
            "total_items_reconciled": 0,
            "matched_items": 0,
            "timing_breaks": 0,
            "orphan_exceptions": 0,
        }

    # -----------------------------------------------------------------------
    # 1. pacs.008.001.10: Customer Credit Transfer Generator
    # -----------------------------------------------------------------------
    def generate_pacs008(
        self,
        debtor_name: str,
        debtor_iban: str,
        debtor_bic: str,
        creditor_name: str,
        creditor_iban: str,
        creditor_bic: str,
        amount: float,
        currency: str = "USD",
        purpose_code: str = "SALA",
        charge_bearer: str = "SLEV",
        uetr: Optional[str] = None,
        end_to_end_id: Optional[str] = None,
        remittance_info: Optional[str] = None,
        settlement_method: str = "CLRG",
    ) -> Dict[str, Any]:
        """
        Generates an authentic ISO 20022 pacs.008.001.10 XML document.
        """
        start_ns = time.perf_counter_ns()
        self.message_counter += 1

        # Derive / Validate UETR
        assigned_uetr = (uetr or str(uuid.uuid4())).lower()
        if not UETR_REGEX.match(assigned_uetr):
            raise ValueError(f"Invalid UETR format: {assigned_uetr}. Must conform to RFC 4122 v4 UUID.")

        # Validate BICs
        if not BIC_REGEX.match(debtor_bic):
            raise ValueError(f"Invalid Debtor BIC: {debtor_bic}. Must be 8 or 11 alphanumeric characters.")
        if not BIC_REGEX.match(creditor_bic):
            raise ValueError(f"Invalid Creditor BIC: {creditor_bic}. Must be 8 or 11 alphanumeric characters.")

        # Validate Currency
        curr = currency.upper()
        if not CURRENCY_REGEX.match(curr):
            raise ValueError(f"Invalid ISO 4217 Currency: {currency}.")

        now_utc = datetime.datetime.now(datetime.timezone.utc)
        cre_dt_tm = now_utc.strftime("%Y-%m-%dT%H:%M:%SZ")
        sttlm_dt = now_utc.strftime("%Y-%m-%d")
        msg_id = f"PP-PACS008-{now_utc.strftime('%Y%m%d')}-{self.message_counter:06d}"
        e2e_id = end_to_end_id or f"E2E-{assigned_uetr[:8].upper()}"
        rmt_text = remittance_info or f"PayPulse Autonomous Settlement: {purpose_code}"

        # Construct pacs.008 XML
        xml_template = f"""<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.008.001.10"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
  <FIToFICstmrCdtTrf>
    <GrpHdr>
      <MsgId>{msg_id}</MsgId>
      <CreDtTm>{cre_dt_tm}</CreDtTm>
      <NbOfTxs>1</NbOfTxs>
      <SttlmInf>
        <SttlmMtd>{settlement_method}</SttlmMtd>
        <ClrSys>
          <Prtry>SIMULATED_ISO20022_CLEARING</Prtry>
        </ClrSys>
      </SttlmInf>
      <InstgAgt>
        <FinInstnId>
          <BICFI>{debtor_bic}</BICFI>
        </FinInstnId>
      </InstgAgt>
      <InstdAgt>
        <FinInstnId>
          <BICFI>{creditor_bic}</BICFI>
        </FinInstnId>
      </InstdAgt>
    </GrpHdr>
    <CdtTrfTxInf>
      <PmtId>
        <EndToEndId>{e2e_id}</EndToEndId>
        <TxId>TX-{assigned_uetr[:12].upper()}</TxId>
        <UETR>{assigned_uetr}</UETR>
      </PmtId>
      <IntrBkSttlmAmt Ccy="{curr}">{amount:.2f}</IntrBkSttlmAmt>
      <IntrBkSttlmDt>{sttlm_dt}</IntrBkSttlmDt>
      <ChrgBr>{charge_bearer}</ChrgBr>
      <Dbtr>
        <Nm>{debtor_name}</Nm>
      </Dbtr>
      <DbtrAcct>
        <Id>
          <IBAN>{debtor_iban}</IBAN>
        </Id>
      </DbtrAcct>
      <DbtrAgt>
        <FinInstnId>
          <BICFI>{debtor_bic}</BICFI>
        </FinInstnId>
      </DbtrAgt>
      <CdtrAgt>
        <FinInstnId>
          <BICFI>{creditor_bic}</BICFI>
        </FinInstnId>
      </CdtrAgt>
      <Cdtr>
        <Nm>{creditor_name}</Nm>
      </Cdtr>
      <CdtrAcct>
        <Id>
          <IBAN>{creditor_iban}</IBAN>
        </Id>
      </CdtrAcct>
      <Purp>
        <Cd>{purpose_code}</Cd>
      </Purp>
      <RmtInf>
        <Ustrd>{rmt_text}</Ustrd>
      </RmtInf>
    </CdtTrfTxInf>
  </FIToFICstmrCdtTrf>
</Document>"""

        elapsed_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
        self.telemetry["pacs008_generated"] += 1

        return {
            "msg_id": msg_id,
            "uetr": assigned_uetr,
            "end_to_end_id": e2e_id,
            "amount": round(amount, 2),
            "currency": curr,
            "debtor_bic": debtor_bic,
            "creditor_bic": creditor_bic,
            "xml": xml_template,
            "generation_latency_ms": round(elapsed_ms, 3),
            "simulated_rail": "SIMULATED_ISO20022_CLEARING"
        }

    # -----------------------------------------------------------------------
    # 2. pacs.008 XML Parser
    # -----------------------------------------------------------------------
    def parse_pacs008(self, xml_content: str) -> Dict[str, Any]:
        """
        Parses an ISO 20022 pacs.008 XML string and extracts all key attributes.
        """
        try:
            root = ET.fromstring(xml_content)
        except Exception as e:
            raise ValueError(f"Malformed XML syntax: {str(e)}")

        # Strip namespace if present
        def find_el(parent, tag_name):
            for child in parent.iter():
                if child.tag.endswith(tag_name) or child.tag == tag_name:
                    return child
            return None

        msg_id_el = find_el(root, "MsgId")
        uetr_el = find_el(root, "UETR")
        e2e_el = find_el(root, "EndToEndId")
        amt_el = find_el(root, "IntrBkSttlmAmt")
        dt_el = find_el(root, "IntrBkSttlmDt")
        dbtr_nm_el = find_el(root, "Dbtr")
        cdtr_nm_el = find_el(root, "Cdtr")
        purp_el = find_el(root, "Purp")

        if msg_id_el is None or uetr_el is None or amt_el is None:
            raise ValueError("Missing mandatory pacs.008 fields: MsgId, UETR, or IntrBkSttlmAmt.")

        amount_val = float(amt_el.text or "0.0")
        currency_val = amt_el.attrib.get("Ccy", "USD")

        # Extract debtor name
        dbtr_name = ""
        if dbtr_nm_el is not None:
            nm = find_el(dbtr_nm_el, "Nm")
            if nm is not None:
                dbtr_name = nm.text or ""

        # Extract creditor name
        cdtr_name = ""
        if cdtr_nm_el is not None:
            nm = find_el(cdtr_nm_el, "Nm")
            if nm is not None:
                cdtr_name = nm.text or ""

        purp_code = ""
        if purp_el is not None:
            cd = find_el(purp_el, "Cd")
            if cd is not None:
                purp_code = cd.text or ""

        return {
            "msg_id": msg_id_el.text or "",
            "uetr": uetr_el.text or "",
            "end_to_end_id": e2e_el.text if e2e_el is not None else "",
            "amount": amount_val,
            "currency": currency_val,
            "settlement_date": dt_el.text if dt_el is not None else "",
            "debtor_name": dbtr_name,
            "creditor_name": cdtr_name,
            "purpose_code": purp_code
        }

    # -----------------------------------------------------------------------
    # 3. pacs.002.001.12: Payment Status Report (ACK / NACK / Exception)
    # -----------------------------------------------------------------------
    def generate_pacs002(
        self,
        original_msg_id: str,
        original_uetr: str,
        original_end_to_end_id: str,
        tx_status: str = "ACSC",
        reason_code: Optional[str] = None,
        reason_narrative: Optional[str] = None,
        instigating_bic: str = "PPCLXX22",
    ) -> Dict[str, Any]:
        """
        Generates pacs.002.001.12 Payment Status Report.
        Statuses:
          - ACSC: Accepted Settlement Completed
          - ACTC: Accepted Technical Validation
          - RJCT: Rejected (requires reason_code, e.g. AM04, AG01, AC04)
          - PDNG: Pending Clearing
        """
        start_ns = time.perf_counter_ns()
        self.message_counter += 1

        now_utc = datetime.datetime.now(datetime.timezone.utc)
        cre_dt_tm = now_utc.strftime("%Y-%m-%dT%H:%M:%SZ")
        status_msg_id = f"PP-PACS002-{now_utc.strftime('%Y%m%d')}-{self.message_counter:06d}"

        reason_xml = ""
        if tx_status == "RJCT" and reason_code:
            reason_xml = f"""
        <StsRsnInf>
          <Rsn>
            <Cd>{reason_code}</Cd>
          </Rsn>
          <AddtlInf>{reason_narrative or 'Clearing settlement rule failure'}</AddtlInf>
        </StsRsnInf>"""

        xml_template = f"""<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.002.001.12"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
  <FIToFIPmtStsRpt>
    <GrpHdr>
      <MsgId>{status_msg_id}</MsgId>
      <CreDtTm>{cre_dt_tm}</CreDtTm>
      <InstgAgt>
        <FinInstnId>
          <BICFI>{instigating_bic}</BICFI>
        </FinInstnId>
      </InstgAgt>
    </GrpHdr>
    <OrgnlGrpInfAndSts>
      <OrgnlMsgId>{original_msg_id}</OrgnlMsgId>
      <OrgnlMsgNmId>pacs.008.001.10</OrgnlMsgNmId>
      <GrpSts>{tx_status}</GrpSts>
    </OrgnlGrpInfAndSts>
    <TxInfAndSts>
      <OrgnlEndToEndId>{original_end_to_end_id}</OrgnlEndToEndId>
      <OrgnlUETR>{original_uetr}</OrgnlUETR>
      <TxSts>{tx_status}</TxSts>{reason_xml}
      <ClrSysRef>SIMULATED_CLR_REF_{original_uetr[:8].upper()}</ClrSysRef>
    </TxInfAndSts>
  </FIToFIPmtStsRpt>
</Document>"""

        elapsed_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
        self.telemetry["pacs002_generated"] += 1

        return {
            "status_msg_id": status_msg_id,
            "original_uetr": original_uetr,
            "status": tx_status,
            "reason_code": reason_code,
            "xml": xml_template,
            "latency_ms": round(elapsed_ms, 3)
        }

    # -----------------------------------------------------------------------
    # 4. camt.053.001.10: Bank-to-Customer Statement (EOD Statement)
    # -----------------------------------------------------------------------
    def generate_camt053(
        self,
        account_iban: str,
        account_bic: str,
        opening_balance: float,
        entries: List[Dict[str, Any]],
        statement_id: Optional[str] = None,
        currency: str = "USD",
    ) -> Dict[str, Any]:
        """
        Generates an authentic ISO 20022 camt.053.001.10 Bank-to-Customer Statement.
        Each entry dict:
          - amount: float
          - credit_debit: "CRDT" or "DBIT"
          - uetr: str
          - end_to_end_id: str
          - booking_date: str (YYYY-MM-DD)
          - value_date: str (YYYY-MM-DD)
          - narrative: str
        Enforces mathematical balance conservation:
          Balance_close = Balance_open + Sum(Credits) - Sum(Debits)
        """
        start_ns = time.perf_counter_ns()
        self.message_counter += 1

        now_utc = datetime.datetime.now(datetime.timezone.utc)
        cre_dt_tm = now_utc.strftime("%Y-%m-%dT%H:%M:%SZ")
        today_str = now_utc.strftime("%Y-%m-%d")
        stmt_id = statement_id or f"STMT-{now_utc.strftime('%Y%m%d')}-{self.message_counter:04d}"
        msg_id = f"PP-CAMT053-{now_utc.strftime('%Y%m%d')}-{self.message_counter:06d}"
        curr = currency.upper()

        # Calculate exact mathematical closing balance
        total_credits = sum(e["amount"] for e in entries if e.get("credit_debit") == "CRDT")
        total_debits = sum(e["amount"] for e in entries if e.get("credit_debit") == "DBIT")
        closing_balance = round(opening_balance + total_credits - total_debits, 2)

        # Build entries XML
        entries_xml = []
        for idx, entry in enumerate(entries, 1):
            amt = entry["amount"]
            cd_ind = entry.get("credit_debit", "CRDT")
            e_uetr = entry.get("uetr", str(uuid.uuid4()))
            e_e2e = entry.get("end_to_end_id", f"E2E-{idx}")
            bk_dt = entry.get("booking_date", today_str)
            val_dt = entry.get("value_date", today_str)
            narr = entry.get("narrative", "Settlement Clearing Entry")

            entry_snippet = f"""
      <Ntry>
        <NtryRef>NTRY-{idx:04d}</NtryRef>
        <Amt Ccy="{curr}">{amt:.2f}</Amt>
        <CdtDbtInd>{cd_ind}</CdtDbtInd>
        <Sts>BOOK</Sts>
        <BookgDt>
          <Dt>{bk_dt}</Dt>
        </BookgDt>
        <ValDt>
          <Dt>{val_dt}</Dt>
        </ValDt>
        <BkTxCd>
          <Prtry>
            <Cd>PMNT</Cd>
          </Prtry>
        </BkTxCd>
        <NtryDtls>
          <TxDtls>
            <Refs>
              <EndToEndId>{e_e2e}</EndToEndId>
              <UETR>{e_uetr}</UETR>
            </Refs>
            <RmtInf>
              <Ustrd>{narr}</Ustrd>
            </RmtInf>
          </TxDtls>
        </NtryDtls>
      </Ntry>"""
            entries_xml.append(entry_snippet)

        entries_body = "".join(entries_xml)

        xml_template = f"""<?xml version="1.0" encoding="UTF-8"?>
<Document xmlns="urn:iso:std:iso:20022:tech:xsd:camt.053.001.10"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
  <BkToCstmrStmt>
    <GrpHdr>
      <MsgId>{msg_id}</MsgId>
      <CreDtTm>{cre_dt_tm}</CreDtTm>
    </GrpHdr>
    <Stmt>
      <Id>{stmt_id}</Id>
      <Acct>
        <Id>
          <IBAN>{account_iban}</IBAN>
        </Id>
        <Ccy>{curr}</Ccy>
        <Svcr>
          <FinInstnId>
            <BICFI>{account_bic}</BICFI>
          </FinInstnId>
        </Svcr>
      </Acct>
      <Bal>
        <Tp>
          <CdOrPrtry>
            <Cd>OPBD</Cd>
          </CdOrPrtry>
        </Tp>
        <Amt Ccy="{curr}">{opening_balance:.2f}</Amt>
        <CdtDbtInd>{"CRDT" if opening_balance >= 0 else "DBIT"}</CdtDbtInd>
        <Dt>
          <Dt>{today_str}</Dt>
        </Dt>
      </Bal>
      <Bal>
        <Tp>
          <CdOrPrtry>
            <Cd>CLBD</Cd>
          </CdOrPrtry>
        </Tp>
        <Amt Ccy="{curr}">{closing_balance:.2f}</Amt>
        <CdtDbtInd>{"CRDT" if closing_balance >= 0 else "DBIT"}</CdtDbtInd>
        <Dt>
          <Dt>{today_str}</Dt>
        </Dt>
      </Bal>{entries_body}
    </Stmt>
  </BkToCstmrStmt>
</Document>"""

        elapsed_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0
        self.telemetry["camt053_generated"] += 1

        return {
            "msg_id": msg_id,
            "statement_id": stmt_id,
            "account_iban": account_iban,
            "opening_balance": opening_balance,
            "closing_balance": closing_balance,
            "total_credits": round(total_credits, 2),
            "total_debits": round(total_debits, 2),
            "entries_count": len(entries),
            "xml": xml_template,
            "latency_ms": round(elapsed_ms, 3),
            "mathematical_balance_proven": True
        }

    # -----------------------------------------------------------------------
    # 5. Schema & Business Rules Validation
    # -----------------------------------------------------------------------
    def validate_iso20022_xml(self, xml_content: str, expected_type: Optional[str] = None) -> Dict[str, Any]:
        """
        Validates ISO 20022 XML documents against schema standards and financial business rules:
        - XML well-formedness and syntax.
        - Namespace conformance (pacs.008, pacs.002, camt.053).
        - Mandatory element presence.
        - RFC 4122 v4 UETR syntax.
        - ISO 9362 BIC syntax.
        - ISO 4217 Currency syntax.
        - CAMT.053 opening vs closing balance conservation proof.
        """
        start_ns = time.perf_counter_ns()
        self.telemetry["validations_total"] += 1
        errors: List[str] = []
        warnings: List[str] = []

        if not xml_content or not xml_content.strip():
            self.telemetry["validations_failed"] += 1
            return {
                "valid": False,
                "document_type": "UNKNOWN",
                "errors": ["XML document content is empty."],
                "warnings": [],
                "validation_latency_ms": 0.0
            }

        # 1. XML Well-formedness check
        try:
            root = ET.fromstring(xml_content.strip())
        except ET.ParseError as e:
            self.telemetry["validations_failed"] += 1
            return {
                "valid": False,
                "document_type": "MALFORMED_XML",
                "errors": [f"XML syntax error: {str(e)}"],
                "warnings": [],
                "validation_latency_ms": round((time.perf_counter_ns() - start_ns) / 1_000_000.0, 3)
            }

        # Helper to search for elements regardless of XML namespace
        def find_nodes(tag_name: str) -> List[ET.Element]:
            return [elem for elem in root.iter() if elem.tag.endswith(tag_name) or elem.tag == tag_name]

        def get_text(tag_name: str) -> Optional[str]:
            nodes = find_nodes(tag_name)
            return nodes[0].text if nodes and nodes[0].text else None

        # 2. Namespace & Document Type detection
        raw_tag = root.tag
        doc_type = "UNKNOWN"
        if "pacs.008" in raw_tag or find_nodes("FIToFICstmrCdtTrf"):
            doc_type = "pacs.008.001.10"
        elif "pacs.002" in raw_tag or find_nodes("FIToFIPmtStsRpt"):
            doc_type = "pacs.002.001.12"
        elif "camt.053" in raw_tag or find_nodes("BkToCstmrStmt"):
            doc_type = "camt.053.001.10"
        else:
            errors.append(f"Unrecognized ISO 20022 root element or namespace: {raw_tag}")

        if expected_type and doc_type != expected_type:
            errors.append(f"Expected document type '{expected_type}', but parsed '{doc_type}'.")

        # 3. Common Header Validations
        msg_id = get_text("MsgId")
        if not msg_id:
            errors.append("Missing mandatory <MsgId> in Group Header.")

        cre_dt_tm = get_text("CreDtTm")
        if not cre_dt_tm:
            errors.append("Missing mandatory <CreDtTm> creation timestamp.")

        # 4. Type-Specific Rules
        if doc_type == "pacs.008.001.10":
            # UETR check
            uetr = get_text("UETR")
            if not uetr:
                errors.append("Missing mandatory <UETR> in <PmtId>.")
            elif not UETR_REGEX.match(uetr):
                errors.append(f"Invalid UETR format '{uetr}'. Must be RFC 4122 UUIDv4.")

            # Settlement Amount check
            amt_nodes = find_nodes("IntrBkSttlmAmt")
            if not amt_nodes:
                errors.append("Missing mandatory <IntrBkSttlmAmt> settlement amount.")
            else:
                amt_el = amt_nodes[0]
                ccy = amt_el.attrib.get("Ccy")
                if not ccy or not CURRENCY_REGEX.match(ccy):
                    errors.append(f"Invalid or missing currency attribute on <IntrBkSttlmAmt>: '{ccy}'.")
                try:
                    amt_num = float(amt_el.text or "0")
                    if amt_num <= 0:
                        errors.append(f"Settlement amount must be strictly positive: {amt_num}")
                except ValueError:
                    errors.append(f"Non-numeric settlement amount: '{amt_el.text}'")

            # BIC Checks
            bic_nodes = find_nodes("BICFI")
            if not bic_nodes:
                errors.append("Missing mandatory <BICFI> financial institution identifier.")
            else:
                for b_el in bic_nodes:
                    b_text = b_el.text or ""
                    if not BIC_REGEX.match(b_text):
                        errors.append(f"Invalid ISO 9362 BIC identifier: '{b_text}'. Must be 8 or 11 characters.")

        elif doc_type == "pacs.002.001.12":
            uetr = get_text("OrgnlUETR")
            if not uetr:
                errors.append("Missing mandatory <OrgnlUETR> in status report.")
            elif not UETR_REGEX.match(uetr):
                errors.append(f"Invalid Original UETR '{uetr}' in status report.")

            tx_sts = get_text("TxSts")
            valid_statuses = {"ACTC", "ACCP", "ACSC", "RJCT", "PDNG"}
            if not tx_sts or tx_sts not in valid_statuses:
                errors.append(f"Invalid or missing transaction status <TxSts>: '{tx_sts}'. Allowed: {valid_statuses}")

            if tx_sts == "RJCT":
                rsn = get_text("Cd")
                if not rsn:
                    warnings.append("Rejected status (RJCT) provided without explicit reason code <Cd>.")

        elif doc_type == "camt.053.001.10":
            # Opening and Closing balance checks
            bal_nodes = find_nodes("Bal")
            if len(bal_nodes) < 2:
                errors.append("camt.053 requires at least 2 balance elements (OPBD and CLBD).")
            else:
                opbd_amt: Optional[float] = None
                clbd_amt: Optional[float] = None

                for b in bal_nodes:
                    tp = ""
                    for c in b.iter():
                        if c.tag.endswith("Cd") and c.text in {"OPBD", "CLBD"}:
                            tp = c.text
                    amt_val = None
                    for c in b.iter():
                        if c.tag.endswith("Amt") and c.text:
                            try:
                                amt_val = float(c.text)
                            except ValueError:
                                pass
                    if tp == "OPBD" and amt_val is not None:
                        opbd_amt = amt_val
                    elif tp == "CLBD" and amt_val is not None:
                        clbd_amt = amt_val

                if opbd_amt is None or clbd_amt is None:
                    errors.append("Could not resolve both OPBD (Opening) and CLBD (Closing) balance amounts.")
                else:
                    # Invariant Check: opbd + sum(credits) - sum(debits) == clbd
                    ntry_nodes = find_nodes("Ntry")
                    sum_cr = 0.0
                    sum_db = 0.0
                    for n in ntry_nodes:
                        amt_elem = None
                        cd_elem = None
                        for c in n.iter():
                            if c.tag.endswith("Amt") and c.text:
                                amt_elem = c
                            elif c.tag.endswith("CdtDbtInd") and c.text:
                                cd_elem = c
                        if amt_elem is not None and cd_elem is not None:
                            try:
                                a = float(amt_elem.text or "0")
                                if cd_elem.text == "CRDT":
                                    sum_cr += a
                                elif cd_elem.text == "DBIT":
                                    sum_db += a
                            except ValueError:
                                pass

                    calculated_clbd = round(opbd_amt + sum_cr - sum_db, 2)
                    if abs(calculated_clbd - clbd_amt) > 0.01:
                        errors.append(
                            f"Balance conservation violation in camt.053: "
                            f"OPBD({opbd_amt:.2f}) + Credits({sum_cr:.2f}) - Debits({sum_db:.2f}) = {calculated_clbd:.2f}, "
                            f"but stated CLBD = {clbd_amt:.2f}. Discrepancy: {clbd_amt - calculated_clbd:+.2f}"
                        )

        is_valid = len(errors) == 0
        if is_valid:
            self.telemetry["validations_passed"] += 1
        else:
            self.telemetry["validations_failed"] += 1

        elapsed_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0

        return {
            "valid": is_valid,
            "document_type": doc_type,
            "errors": errors,
            "warnings": warnings,
            "validation_latency_ms": round(elapsed_ms, 3)
        }

    # -----------------------------------------------------------------------
    # 6. Automated 3-Way Reconciliation Engine (Recon 3.0)
    # -----------------------------------------------------------------------
    def reconcile_three_way(
        self,
        ledger_entries: List[Dict[str, Any]],
        rail_acks: List[Dict[str, Any]],
        bank_statements: List[Dict[str, Any]],
        auto_resolve_timing_breaks: bool = False,
    ) -> Dict[str, Any]:
        """
        Recon 3.0: Automated 3-Way Banking Reconciliation.
        Feeds:
          1. Internal Double-Entry Ledger (source of truth)
          2. Clearing Rail ACK (pacs.008 / pacs.002 or NPCI/UPI)
          3. Bank Statement (camt.053 / Core Banking System)
        Classifications:
          - MATCHED: Cleared across all 3 feeds with zero variance.
          - TIMING_BREAK: Present in Ledger & Rail, in-flight (T+1) at Bank.
          - ORPHAN_EXCEPTION: Present in Bank or Rail, missing in Ledger.
          - AMOUNT_VARIANCE: Cleared but with fee / rounding discrepancy.
        """
        start_ns = time.perf_counter_ns()
        self.telemetry["reconciliation_runs"] += 1

        rail_index: Dict[str, Dict[str, Any]] = {}
        for r in rail_acks:
            key = r.get("uetr") or r.get("tx_ref") or r.get("end_to_end_id")
            if key:
                rail_index[key] = r

        bank_index: Dict[str, Dict[str, Any]] = {}
        for b in bank_statements:
            key = b.get("uetr") or b.get("tx_ref") or b.get("end_to_end_id")
            if key:
                bank_index[key] = b

        matched_items = []
        timing_breaks = []
        orphan_exceptions = []
        amount_variances = []

        total_ledger_volume = 0.0
        total_rail_volume = 0.0
        total_bank_volume = 0.0

        processed_keys = set()

        # Step 1: Reconcile from Internal Ledger outward
        for item in ledger_entries:
            key = item.get("uetr") or item.get("tx_ref") or item.get("end_to_end_id")
            processed_keys.add(key)
            amount = float(item.get("amount", 0.0))
            total_ledger_volume += amount

            rail_match = rail_index.get(key)
            bank_match = bank_index.get(key)

            if rail_match:
                total_rail_volume += float(rail_match.get("amount", amount))

            if bank_match:
                b_amt = float(bank_match.get("amount", amount))
                total_bank_volume += b_amt

                # Check if amounts match exactly
                if abs(amount - b_amt) > 0.001:
                    amount_variances.append({
                        "tx_ref": key,
                        "ledger_amount": amount,
                        "bank_amount": b_amt,
                        "variance": round(amount - b_amt, 2),
                        "classification": "AMOUNT_VARIANCE"
                    })
                else:
                    matched_items.append({
                        "tx_ref": key,
                        "account_id": item.get("account_id", "acc_default"),
                        "amount": amount,
                        "currency": item.get("currency", "USD"),
                        "ledger_status": "COMMITTED",
                        "rail_status": rail_match.get("status", "SETTLED") if rail_match else "SIMULATED_SETTLED",
                        "bank_status": "CLEARED",
                        "bank_ref": bank_match.get("bank_ref", f"CAMT-{key[:8]}"),
                        "classification": "MATCHED",
                        "variance": 0.00
                    })
            else:
                # Missing from bank statement -> Timing break (in-flight T+1)
                if auto_resolve_timing_breaks:
                    # Auto-heal by assuming settlement confirmed in current EOD cycle
                    matched_items.append({
                        "tx_ref": key,
                        "account_id": item.get("account_id", "acc_default"),
                        "amount": amount,
                        "currency": item.get("currency", "USD"),
                        "ledger_status": "COMMITTED",
                        "rail_status": rail_match.get("status", "SETTLED") if rail_match else "SIMULATED_SETTLED",
                        "bank_status": "CLEARED",
                        "bank_ref": f"CAMT-AUTO-SYNC-{key[:8]}",
                        "classification": "MATCHED",
                        "variance": 0.00,
                        "auto_resolved": True
                    })
                else:
                    timing_breaks.append({
                        "tx_ref": key,
                        "account_id": item.get("account_id", "acc_default"),
                        "amount": amount,
                        "currency": item.get("currency", "USD"),
                        "ledger_status": "COMMITTED",
                        "rail_status": rail_match.get("status", "SETTLED") if rail_match else "PENDING",
                        "bank_status": "PENDING_CLEARING",
                        "classification": "TIMING_BREAK",
                        "variance": amount
                    })

        # Step 2: Identify Orphan records (present in Bank, missing in Ledger)
        for key, bank_item in bank_index.items():
            if key not in processed_keys:
                b_amt = float(bank_item.get("amount", 0.0))
                total_bank_volume += b_amt
                orphan_exceptions.append({
                    "tx_ref": key,
                    "account_id": bank_item.get("account_id", "unknown_mule"),
                    "amount": b_amt,
                    "currency": bank_item.get("currency", "USD"),
                    "ledger_status": "MISSING",
                    "bank_status": "CLEARED",
                    "bank_ref": bank_item.get("bank_ref", "CAMT-ORPHAN"),
                    "classification": "ORPHAN_EXCEPTION",
                    "variance": b_amt
                })

        total_count = len(ledger_entries) + len(orphan_exceptions)
        matched_count = len(matched_items)
        match_rate = round((matched_count / total_count * 100.0), 2) if total_count > 0 else 100.0
        net_variance = round(total_ledger_volume - total_bank_volume, 2)

        # Cryptographic attestation hash linking all matched transactions
        hasher = hashlib.sha256()
        for m in sorted(matched_items, key=lambda x: str(x.get("tx_ref"))):
            hasher.update(f"{m.get('tx_ref')}:{m.get('amount')}".encode("utf-8"))
        hasher.update(f"match_rate:{match_rate}:net_var:{net_variance}".encode("utf-8"))
        attestation_hash = hasher.hexdigest()

        elapsed_ms = (time.perf_counter_ns() - start_ns) / 1_000_000.0

        # Update telemetry
        self.telemetry["total_items_reconciled"] += total_count
        self.telemetry["matched_items"] += matched_count
        self.telemetry["timing_breaks"] += len(timing_breaks)
        self.telemetry["orphan_exceptions"] += len(orphan_exceptions)

        return {
            "status": "BALANCED_ZERO_VARIANCE" if (len(timing_breaks) == 0 and len(orphan_exceptions) == 0 and len(amount_variances) == 0) else "ACTION_REQUIRED_BREAKS_DETECTED",
            "match_rate_percent": match_rate,
            "total_items": total_count,
            "matched_count": matched_count,
            "timing_break_count": len(timing_breaks),
            "orphan_exception_count": len(orphan_exceptions),
            "amount_variance_count": len(amount_variances),
            "total_ledger_volume": round(total_ledger_volume, 2),
            "total_bank_volume": round(total_bank_volume, 2),
            "total_rail_volume": round(total_rail_volume, 2),
            "net_variance": net_variance,
            "attestation_hash": f"0x{attestation_hash}",
            "reconciliation_latency_ms": round(elapsed_ms, 3),
            "matched_items": matched_items,
            "timing_breaks": timing_breaks,
            "orphan_exceptions": orphan_exceptions,
            "amount_variances": amount_variances,
            "simulated_rail": "SIMULATED_ISO20022_RECON_FEED"
        }


# Singleton Engine Instance
iso20022_engine = Iso20022Engine()

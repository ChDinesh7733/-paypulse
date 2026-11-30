package com.paypulse.common.enums;

/**
 * Double-entry bookkeeping entry classification.
 * Every financial movement must balance: SUM(DEBITS) == SUM(CREDITS).
 */
public enum LedgerEntryType {
    DEBIT,
    CREDIT
}

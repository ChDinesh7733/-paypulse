package com.paypulse.payment.bnpl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record BnplTrancheSchedule(
    int trancheNumber,
    BigDecimal principalDue,
    BigDecimal interestDue,
    BigDecimal lateFeeDue,
    BigDecimal totalAmountDue,
    BigDecimal amountPaid,
    LocalDate dueDate,
    Instant paidAt,
    BnplTrancheStatus status,
    int dunningAttemptCount
) {
    public boolean isFullyPaid() {
        return status == BnplTrancheStatus.PAID;
    }
}

package com.paypulse.payment.ach;

public record AchReturnNotification(
    String traceNumber,
    AchReturnCode returnCode,
    String returnReasonDescription
) {}

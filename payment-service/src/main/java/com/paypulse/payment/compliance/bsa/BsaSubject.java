package com.paypulse.payment.compliance.bsa;

/**
 * Details of the individual or entity subject to FinCEN BSA regulatory reporting.
 */
public record BsaSubject(
        String subjectId,
        String legalName,
        String taxIdOrTin,
        String tinType, // SSN, EIN, FOREIGN_PASSPORT
        String dobOrIncorpDate,
        String country,
        String city,
        String streetAddress,
        String primaryAccountNumber,
        String occupationOrIndustry
) {}

package com.paypulse.payment.compliance.bsa;

/**
 * Supported FinCEN Bank Secrecy Act (BSA) Electronic Filing Form Types.
 */
public enum BsaReportType {
    SAR_FORM_111("Suspicious Activity Report (FinCEN Form 111)", "SARX", "31 CFR 1020.320"),
    CTR_FORM_112("Currency Transaction Report (FinCEN Form 112)", "CTRX", "31 CFR 1010.311");

    private final String description;
    private final String xmlFormCode;
    private final String regulationCfr;

    BsaReportType(String description, String xmlFormCode, String regulationCfr) {
        this.description = description;
        this.xmlFormCode = xmlFormCode;
        this.regulationCfr = regulationCfr;
    }

    public String getDescription() {
        return description;
    }

    public String getXmlFormCode() {
        return xmlFormCode;
    }

    public String getRegulationCfr() {
        return regulationCfr;
    }
}

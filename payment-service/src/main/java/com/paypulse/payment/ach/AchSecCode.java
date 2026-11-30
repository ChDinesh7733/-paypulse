package com.paypulse.payment.ach;

public enum AchSecCode {
    PPD("Prearranged Payment and Deposit", "Consumer recurring direct debit or direct deposit"),
    CCD("Corporate Credit or Debit", "B2B commercial fund transfers and invoice settlements"),
    WEB("Internet-Initiated Entry", "Consumer online or mobile authorization under NACHA WEB rules"),
    TEL("Telephone-Initiated Entry", "Oral authorization captured via recorded customer telephone call");

    private final String title;
    private final String description;

    AchSecCode(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }
}

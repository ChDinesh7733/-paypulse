package com.paypulse.payment.hsm;

public enum PinBlockFormat {
    ISO_FORMAT_0_ANSI_X9_8(
        "ISO 9564-1 Format 0 (ANSI X9.8)",
        "0 + L + PIN + F-pad XOR 0000 + 12 PAN Digits",
        16
    ),
    ISO_FORMAT_1(
        "ISO 9564-1 Format 1 (Non-PAN Linked for E-Commerce)",
        "1 + L + PIN + Random Pad",
        16
    ),
    ISO_FORMAT_3(
        "ISO 9564-1 Format 3",
        "3 + L + PIN + Random Pad XOR 0000 + 12 PAN Digits",
        16
    );

    private final String standardName;
    private final String layoutDescription;
    private final int blockLengthHex;

    PinBlockFormat(String standardName, String layoutDescription, int blockLengthHex) {
        this.standardName = standardName;
        this.layoutDescription = layoutDescription;
        this.blockLengthHex = blockLengthHex;
    }

    public String getStandardName() {
        return standardName;
    }

    public String getLayoutDescription() {
        return layoutDescription;
    }

    public int getBlockLengthHex() {
        return blockLengthHex;
    }
}

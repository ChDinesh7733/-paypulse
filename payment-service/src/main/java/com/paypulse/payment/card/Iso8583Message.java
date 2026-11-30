package com.paypulse.payment.card;

import java.math.BigDecimal;
import java.util.*;

/**
 * ISO 8583 / AS 2805 Financial Transaction Card Originated Message.
 * 
 * Supports Message Type Identifiers (MTIs):
 * 0100 - Authorization Request
 * 0110 - Authorization Response
 * 0200 - Financial Presentment
 * 0420 - Acquirer Reversal
 * 
 * Includes 64-bit Primary Bitmap and canonical Field Elements.
 */
public class Iso8583Message {
    private String mti;
    private String primaryBitmapHex;
    private final Map<Integer, String> fields = new TreeMap<>();

    public Iso8583Message() {
    }

    public Iso8583Message(String mti) {
        this.mti = mti;
    }

    public String getMti() {
        return mti;
    }

    public void setMti(String mti) {
        this.mti = mti;
    }

    public String getPrimaryBitmapHex() {
        return primaryBitmapHex;
    }

    public void setPrimaryBitmapHex(String primaryBitmapHex) {
        this.primaryBitmapHex = primaryBitmapHex;
    }

    public void setField(int fieldNumber, String value) {
        fields.put(fieldNumber, value);
    }

    public String getField(int fieldNumber) {
        return fields.get(fieldNumber);
    }

    public Map<Integer, String> getFields() {
        return fields;
    }

    /**
     * Calculates the 64-bit primary bitmap based on populated fields (1 to 64)
     * and formats it as a 16-character hexadecimal string.
     */
    public String computePrimaryBitmapHex() {
        char[] bits = new char[64];
        Arrays.fill(bits, '0');

        for (Integer fieldNum : fields.keySet()) {
            if (fieldNum >= 1 && fieldNum <= 64) {
                bits[fieldNum - 1] = '1';
            }
        }

        StringBuilder hex = new StringBuilder();
        for (int i = 0; i < 64; i += 4) {
            String nibble = new String(bits, i, 4);
            int val = Integer.parseInt(nibble, 2);
            hex.append(Integer.toHexString(val).toUpperCase());
        }

        this.primaryBitmapHex = hex.toString();
        return this.primaryBitmapHex;
    }

    /**
     * Serializes message into raw network wire format: MTI + BitmapHex + Fields
     */
    public String toWireString() {
        if (primaryBitmapHex == null || primaryBitmapHex.isEmpty()) {
            computePrimaryBitmapHex();
        }
        StringBuilder sb = new StringBuilder();
        sb.append(mti).append(primaryBitmapHex);
        for (Map.Entry<Integer, String> entry : fields.entrySet()) {
            sb.append("[").append(entry.getKey()).append(":").append(entry.getValue()).append("]");
        }
        return sb.toString();
    }
}

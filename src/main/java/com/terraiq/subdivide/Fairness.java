package com.terraiq.subdivide;

public enum Fairness {
    HIGH, MEDIUM, LOW;

    /** Based on how much the value differs between the parts. */
    public static Fairness fromValueSpread(double spreadPercent) {
        if (spreadPercent <= 10) {
            return HIGH;
        }
        return spreadPercent <= 25 ? MEDIUM : LOW;
    }
}

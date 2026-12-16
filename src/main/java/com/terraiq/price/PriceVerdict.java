package com.terraiq.price;

/** How an asking price compares with similar land. */
public record PriceVerdict(double askingPerAcre, double meanPerAcre, double stdDev, double zScore,
                           double percentDiff, int comparables, Level level) {

    public enum Level {
        FAIR, HIGH, LOW, INSUFFICIENT_DATA
    }
}

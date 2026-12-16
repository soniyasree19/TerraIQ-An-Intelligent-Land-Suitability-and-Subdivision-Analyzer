package com.terraiq.price;

import com.terraiq.util.Stats;

import java.util.List;

/** Flags unusual prices with a Z-score against comparable land (same district and soil). */
public final class PriceAnalyzer {
    public static final int MIN_COMPARABLES = 3;
    public static final double Z_LIMIT = 1.5;

    public PriceVerdict analyze(double askingPerAcre, List<Double> comparablePerAcre) {
        int n = comparablePerAcre.size();
        if (n < MIN_COMPARABLES) {
            return new PriceVerdict(askingPerAcre, n == 0 ? 0 : Stats.mean(comparablePerAcre), 0, 0, 0, n,
                    PriceVerdict.Level.INSUFFICIENT_DATA);
        }
        double mean = Stats.mean(comparablePerAcre);
        double sd = Stats.stdDev(comparablePerAcre);
        double pct = mean == 0 ? 0 : (askingPerAcre - mean) / mean * 100.0;
        double z;
        PriceVerdict.Level level;
        if (sd == 0) {
            // all comparables cost the same: fall back to a 10% band
            z = askingPerAcre == mean ? 0 : Math.signum(askingPerAcre - mean) * Z_LIMIT * 2;
            level = Math.abs(pct) <= 10 ? PriceVerdict.Level.FAIR
                    : pct > 0 ? PriceVerdict.Level.HIGH : PriceVerdict.Level.LOW;
        } else {
            z = (askingPerAcre - mean) / sd;
            level = z > Z_LIMIT ? PriceVerdict.Level.HIGH : z < -Z_LIMIT ? PriceVerdict.Level.LOW
                    : PriceVerdict.Level.FAIR;
        }
        return new PriceVerdict(askingPerAcre, mean, sd, z, pct, n, level);
    }
}

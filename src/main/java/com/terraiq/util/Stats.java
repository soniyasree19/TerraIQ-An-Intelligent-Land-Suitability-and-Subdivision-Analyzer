package com.terraiq.util;

import java.util.List;

public final class Stats {
    private Stats() {
    }

    public static double mean(List<Double> v) {
        return v.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    /** Population standard deviation. */
    public static double stdDev(List<Double> v) {
        if (v.isEmpty()) {
            return 0;
        }
        double m = mean(v);
        double s = 0;
        for (double x : v) {
            s += (x - m) * (x - m);
        }
        return Math.sqrt(s / v.size());
    }

    /** (max - min) / mean as a percentage; 0 when the mean is 0. */
    public static double spreadPercent(List<Double> v) {
        if (v.isEmpty()) {
            return 0;
        }
        double mean = mean(v);
        if (mean == 0) {
            return 0;
        }
        double max = v.stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double min = v.stream().mapToDouble(Double::doubleValue).min().orElse(0);
        return (max - min) / mean * 100.0;
    }
}

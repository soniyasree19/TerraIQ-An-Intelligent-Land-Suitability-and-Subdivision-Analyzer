package com.terraiq.usage;

import com.terraiq.model.ParcelStats;
import com.terraiq.model.RiskLevel;
import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;

import java.util.Map;
import java.util.Set;

/** Ready-made rules used by the land uses. */
final class RuleKit {
    private RuleKit() {
    }

    /** Soil: weighted by how much of the parcel each soil covers. */
    static Rule soil(String key, int max, Map<SoilType, Double> factor) {
        return (s, cfg) -> {
            int m = cfg.points(key, max);
            double f = 0;
            StringBuilder why = new StringBuilder();
            for (Map.Entry<SoilType, Double> e : s.soilShare().entrySet()) {
                f += e.getValue() * factor.getOrDefault(e.getKey(), 0.0);
                if (e.getValue() >= 0.10) {
                    if (why.length() > 0) {
                        why.append(", ");
                    }
                    why.append(e.getKey().pretty().toLowerCase()).append(' ')
                            .append(Math.round(e.getValue() * 100)).append('%');
                }
            }
            return new Finding("soil", (int) Math.round(f * m), why.toString());
        };
    }

    /** Slope: flat (up to 3%) earns full points, gentle (up to 8%) half, steep none. */
    static Rule slope(String key, int max) {
        return (s, cfg) -> {
            int m = cfg.points(key, max);
            double sl = s.avgSlope();
            int pts = sl <= 3 ? m : sl <= 8 ? m / 2 : 0;
            String word = sl <= 3 ? "flat" : sl <= 8 ? "gentle" : "steep";
            return new Finding("slope", pts, String.format("%.1f%% %s", sl, word));
        };
    }

    /** Road access uses the closest cell of the parcel to a road. */
    static Rule road(String key, int max, double near, double far) {
        return (s, cfg) -> {
            int m = cfg.points(key, max);
            double d = s.minRoadDist();
            int pts = d <= near ? m : d <= far ? m / 2 : 0;
            return new Finding("road access", pts, String.format("road %.0fm away", d));
        };
    }

    /** Water access uses the closest cell of the parcel to a water source. */
    static Rule water(String key, int max, double near, double far) {
        return (s, cfg) -> {
            int m = cfg.points(key, max);
            double d = s.minWaterDist();
            int pts = d <= near ? m : d <= far ? m / 2 : 0;
            return new Finding("water", pts, String.format("water %.0fm away", d));
        };
    }

    static Rule zone(String key, int max, Set<Zone> good, Set<Zone> partial) {
        return (s, cfg) -> {
            int m = cfg.points(key, max);
            Zone z = s.dominantZone();
            int pts = good.contains(z) ? m : partial.contains(z) ? m / 2 : 0;
            return new Finding("zone", pts, z.pretty().toLowerCase() + " zone");
        };
    }

    /** Larger parcels score higher for uses that need space. */
    static Rule size(String key, int max, int big, int medium) {
        return (s, cfg) -> {
            int m = cfg.points(key, max);
            int pts = s.cells() >= big ? m : s.cells() >= medium ? m / 2 : 0;
            return new Finding("size", pts, s.cells() + " cells");
        };
    }

    /** Flood risk takes points away. */
    static Rule flood(String key, int high, int medium) {
        return (s, cfg) -> {
            int h = cfg.points(key + ".high", high);
            int m = cfg.points(key + ".medium", medium);
            int pts = s.floodRisk() == RiskLevel.HIGH ? -h : s.floodRisk() == RiskLevel.MEDIUM ? -m : 0;
            String why = s.floodRisk() == RiskLevel.LOW
                    ? "no significant flooding"
                    : s.floodRisk().name().toLowerCase() + " flood risk, " + s.floodedCells() + " cells under water";
            return new Finding("flood", pts, why);
        };
    }
}

package com.terraiq.usage;

import com.terraiq.model.SoilType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Compares land values with documented crop requirements. Each factor earns full, half or no points;
 * factors we have no data for are skipped, so the percentage is earned / available.
 */
public final class CropMatcher {
    private static final int SOIL = 30;
    private static final int PH = 20;
    private static final int RAIN = 20;
    private static final int WATER = 15;
    private static final int SLOPE = 15;

    public CropMatch match(CropRequirement crop, LandProfile land) {
        List<Finding> findings = new ArrayList<>();
        int earned = 0;
        int available = 0;

        // soil: share of the land covered by soils the crop accepts
        double ok = 0;
        for (Map.Entry<SoilType, Double> e : land.soilShare().entrySet()) {
            if (crop.soils().contains(e.getKey())) {
                ok += e.getValue();
            }
        }
        int soilPts = (int) Math.round(ok * SOIL);
        findings.add(new Finding("soil", soilPts, Math.round(ok * 100) + "% of the land has a suitable soil"));
        earned += soilPts;
        available += SOIL;

        if (land.ph() != null) {
            int pts = range(land.ph(), crop.phMin(), crop.phMax(), 0.5, PH);
            findings.add(new Finding("soil pH", pts, String.format("pH %.1f, needs %.1f to %.1f", land.ph(),
                    crop.phMin(), crop.phMax())));
            earned += pts;
            available += PH;
        }
        if (land.rainfallMm() != null) {
            double tol = 0.15 * (crop.rainMax() - crop.rainMin());
            int pts = range(land.rainfallMm(), crop.rainMin(), crop.rainMax(), Math.max(tol, 50), RAIN);
            findings.add(new Finding("rainfall", pts, String.format("%.0f mm, needs %.0f to %.0f mm",
                    land.rainfallMm(), crop.rainMin(), crop.rainMax())));
            earned += pts;
            available += RAIN;
        }
        if (land.minWaterDist() != null) {
            int pts = upTo(land.minWaterDist(), crop.maxWaterDist(), WATER);
            findings.add(new Finding("water", pts, String.format("water %.0fm away, crop needs within %.0fm",
                    land.minWaterDist(), crop.maxWaterDist())));
            earned += pts;
            available += WATER;
        }
        if (land.avgSlope() != null) {
            int pts = upTo(land.avgSlope(), crop.maxSlope(), SLOPE);
            findings.add(new Finding("slope", pts, String.format("slope %.1f%%, crop tolerates up to %.0f%%",
                    land.avgSlope(), crop.maxSlope())));
            earned += pts;
            available += SLOPE;
        }
        int percent = available == 0 ? 0 : (int) Math.round(earned * 100.0 / available);
        CropMatch.Verdict verdict = percent >= 80 ? CropMatch.Verdict.SUITABLE
                : percent >= 50 ? CropMatch.Verdict.CONDITIONAL : CropMatch.Verdict.UNSUITABLE;
        return new CropMatch(crop, percent, verdict, findings);
    }

    /** Best match first. */
    public List<CropMatch> matchAll(List<CropRequirement> crops, LandProfile land) {
        List<CropMatch> list = new ArrayList<>();
        for (CropRequirement c : crops) {
            list.add(match(c, land));
        }
        list.sort(Comparator.comparingInt(CropMatch::percent).reversed().thenComparing(m -> m.crop().name()));
        return list;
    }

    private static int range(double v, double min, double max, double tolerance, int points) {
        if (v >= min && v <= max) {
            return points;
        }
        double off = v < min ? min - v : v - max;
        return off <= tolerance ? points / 2 : 0;
    }

    private static int upTo(double v, double limit, int points) {
        if (v <= limit) {
            return points;
        }
        return v <= limit * 1.5 ? points / 2 : 0;
    }
}

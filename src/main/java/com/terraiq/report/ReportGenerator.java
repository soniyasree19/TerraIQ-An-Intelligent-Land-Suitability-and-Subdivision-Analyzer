package com.terraiq.report;

import com.terraiq.analysis.BuildableAreaFinder;
import com.terraiq.engine.MapAnalysis;
import com.terraiq.engine.ScoredParcel;
import com.terraiq.engine.TerraEngine;
import com.terraiq.model.Parcel;
import com.terraiq.model.ParcelStats;
import com.terraiq.model.RiskLevel;
import com.terraiq.model.SoilType;
import com.terraiq.usage.LandUse;
import com.terraiq.usage.Score;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Summary numbers for a map, built with streams. Used by the console report and the website. */
public final class ReportGenerator {
    private final TerraEngine engine;

    public ReportGenerator(TerraEngine engine) {
        this.engine = engine;
    }

    /** One row per parcel. */
    public record Row(String label, String owner, int cells, double acres, SoilType soil, RiskLevel flood,
                      int floodedCells, String bestUse, int bestScore, Map<String, Integer> scores,
                      int buildableRectCells, double buildableShare) {
    }

    public record Summary(String mapName, int rows, int cols, int parcels, double totalAcres,
                          double buildableAcres, Map<RiskLevel, Long> riskCounts,
                          Map<SoilType, Double> soilPercent, Map<String, Long> bestUseCounts,
                          List<Row> parcelRows, int overlaps, int pools) {
    }

    public Summary summarize(MapAnalysis a) {
        Map<String, List<Score>> allScores = engine.scoreAll(a);
        List<Row> rows = new ArrayList<>();
        double buildableCells = 0;
        for (Parcel p : a.parcels()) {
            ParcelStats s = a.statsOf(p);
            List<Score> scores = allScores.get(p.label());
            Score best = scores.stream().max(java.util.Comparator.comparingInt(Score::total)).orElseThrow();
            BuildableAreaFinder.Result b = engine.buildable(a, p);
            buildableCells += b.rectCells();
            Map<String, Integer> byUse = new LinkedHashMap<>();
            scores.forEach(sc -> byUse.put(sc.use(), sc.total()));
            rows.add(new Row(p.label(), p.ownerName(), s.cells(), s.acres(), s.dominantSoil(), s.floodRisk(),
                    s.floodedCells(), best.use(), best.total(), byUse, b.rectCells(), b.shareOfParcel()));
        }
        Map<RiskLevel, Long> risk = new EnumMap<>(RiskLevel.class);
        for (RiskLevel r : RiskLevel.values()) {
            risk.put(r, rows.stream().filter(x -> x.flood() == r).count());
        }
        long totalCells = a.map().cells().count();
        Map<SoilType, Double> soil = new EnumMap<>(SoilType.class);
        a.map().cells().collect(Collectors.groupingBy(c -> c.soil(), Collectors.counting()))
                .forEach((k, v) -> soil.put(k, v * 100.0 / totalCells));
        Map<String, Long> bestUse = rows.stream()
                .collect(Collectors.groupingBy(Row::bestUse, LinkedHashMap::new, Collectors.counting()));
        double totalAcres = rows.stream().mapToDouble(Row::acres).sum();
        return new Summary(a.map().name(), a.map().rows(), a.map().cols(), rows.size(), totalAcres,
                buildableCells * a.map().cellAcres(), risk, soil, bestUse, rows, a.overlaps().size(),
                a.flood().pools().size());
    }

    public Map<String, List<ScoredParcel>> topPerUse(MapAnalysis a, int k) {
        Map<String, List<ScoredParcel>> out = new LinkedHashMap<>();
        for (LandUse u : engine.uses()) {
            out.put(u.name(), engine.topParcels(a, u.name(), k));
        }
        return out;
    }
}

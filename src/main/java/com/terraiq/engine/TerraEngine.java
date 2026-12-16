package com.terraiq.engine;

import com.terraiq.analysis.BuildableAreaFinder;
import com.terraiq.analysis.FloodResult;
import com.terraiq.analysis.FloodSimulator;
import com.terraiq.analysis.ParcelAnalyzer;
import com.terraiq.analysis.ParcelDetector;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.model.ParcelStats;
import com.terraiq.network.AccessPathFinder;
import com.terraiq.network.RoadPlan;
import com.terraiq.network.RoadPlanner;
import com.terraiq.registry.ParcelRegistry;
import com.terraiq.subdivide.AccessFirst;
import com.terraiq.subdivide.AreaEqual;
import com.terraiq.subdivide.SubdivisionResult;
import com.terraiq.subdivide.SubdivisionStrategy;
import com.terraiq.subdivide.ValueEqual;
import com.terraiq.subdivide.ValueModel;
import com.terraiq.usage.CropMatch;
import com.terraiq.usage.CropMatcher;
import com.terraiq.usage.CropRequirement;
import com.terraiq.usage.Farming;
import com.terraiq.usage.Housing;
import com.terraiq.usage.LandProfile;
import com.terraiq.usage.LandUse;
import com.terraiq.usage.Score;
import com.terraiq.usage.ScoringConfig;
import com.terraiq.usage.Solar;
import com.terraiq.usage.Warehouse;
import com.terraiq.util.TopK;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** The brain of TerraIQ: wires all algorithms together. Pure Java, no database. */
public final class TerraEngine {
    public static final double MAX_BUILDABLE_SLOPE = 5.0;

    private final ScoringConfig config;
    private final List<LandUse> uses = List.of(new Farming(), new Housing(), new Solar(), new Warehouse());
    private final List<SubdivisionStrategy> strategies = List.of(new AreaEqual(), new ValueEqual(), new AccessFirst());
    private final ParcelDetector detector = new ParcelDetector();
    private final FloodSimulator simulator = new FloodSimulator();
    private final ParcelAnalyzer analyzer = new ParcelAnalyzer();
    private final BuildableAreaFinder buildable = new BuildableAreaFinder();
    private final CropMatcher cropMatcher = new CropMatcher();
    private final RoadPlanner roadPlanner = new RoadPlanner();
    private final AccessPathFinder accessPathFinder = new AccessPathFinder();

    public TerraEngine(ScoringConfig config) {
        this.config = config;
    }

    public List<LandUse> uses() {
        return uses;
    }

    public List<SubdivisionStrategy> strategies() {
        return strategies;
    }

    public AccessPathFinder accessPathFinder() {
        return accessPathFinder;
    }

    public MapAnalysis analyze(long mapId, LandMap map, double rainMm) {
        List<Parcel> parcels = detector.detect(map);
        FloodResult flood = simulator.simulate(map, rainMm);
        double[][] slope = map.slopeGrid();
        Map<String, ParcelStats> stats = new LinkedHashMap<>();
        for (Parcel p : parcels) {
            stats.put(p.label(), analyzer.stats(map, p, flood, slope));
        }
        ParcelRegistry registry = new ParcelRegistry(parcels, map.claims());
        return new MapAnalysis(mapId, map, rainMm, parcels, flood, slope, stats, registry, registry.overlaps());
    }

    /** Scores one parcel for all four land uses. */
    public List<Score> scores(MapAnalysis a, Parcel parcel) {
        ParcelStats s = a.statsOf(parcel);
        List<Score> list = new ArrayList<>();
        for (LandUse u : uses) {
            list.add(u.score(s, config));
        }
        return list;
    }

    public Score bestUse(MapAnalysis a, Parcel parcel) {
        return scores(a, parcel).stream().max(Comparator.comparingInt(Score::total)).orElseThrow();
    }

    /** Scores every parcel of the map for every use, in parallel (one task per parcel). */
    public Map<String, List<Score>> scoreAll(MapAnalysis a) {
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(2, Runtime.getRuntime().availableProcessors()));
        try {
            Map<String, Future<List<Score>>> futures = new LinkedHashMap<>();
            for (Parcel p : a.parcels()) {
                futures.put(p.label(), pool.submit(() -> scores(a, p)));
            }
            Map<String, List<Score>> out = new LinkedHashMap<>();
            for (Map.Entry<String, Future<List<Score>>> e : futures.entrySet()) {
                out.put(e.getKey(), e.getValue().get());
            }
            return out;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Scoring was interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Scoring failed: " + e.getCause().getMessage(), e.getCause());
        } finally {
            pool.shutdown();
        }
    }

    /** Best k parcels for one land use (min-heap of size k). */
    public List<ScoredParcel> topParcels(MapAnalysis a, String useName, int k) {
        LandUse use = uses.stream().filter(u -> u.name().equalsIgnoreCase(useName)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown land use: " + useName));
        TopK<ScoredParcel> top = new TopK<>(k, Comparator.comparingInt((ScoredParcel sp) -> sp.score().total())
                .thenComparing(sp -> sp.parcel().label(), Comparator.reverseOrder()));
        for (Parcel p : a.parcels()) {
            top.add(new ScoredParcel(p, use.score(a.statsOf(p), config)));
        }
        return top.result();
    }

    public List<CropMatch> crops(MapAnalysis a, Parcel parcel, List<CropRequirement> crops, Double ph, Double rain) {
        return cropMatcher.matchAll(crops, LandProfile.of(a.statsOf(parcel), ph, rain));
    }

    public List<CropMatch> cropsForSoil(List<CropRequirement> crops, com.terraiq.model.SoilType soil, Double ph,
                                        Double rain) {
        return cropMatcher.matchAll(crops, LandProfile.soilOnly(soil, ph, rain));
    }

    public BuildableAreaFinder.Result buildable(MapAnalysis a, Parcel parcel) {
        return buildable.analyze(a.map(), a.flood(), parcel, a.slope(), MAX_BUILDABLE_SLOPE);
    }

    /** All strategies on the same parcel, for comparison. */
    public List<SubdivisionResult> subdivide(MapAnalysis a, Parcel parcel, int n) {
        ValueModel vm = new ValueModel(a.flood(), a.slope());
        List<SubdivisionResult> list = new ArrayList<>();
        for (SubdivisionStrategy s : strategies) {
            list.add(s.split(parcel, n, vm));
        }
        return list;
    }

    /** The strategy with the smallest value spread (the fairest). */
    public SubdivisionResult fairest(List<SubdivisionResult> results) {
        return results.stream().min(Comparator.comparingDouble(SubdivisionResult::valueSpread)).orElseThrow();
    }

    public RoadPlan roads(MapAnalysis a, SubdivisionResult result) {
        return roadPlanner.plan(a.map(), a.flood().floodedMask(), result.plots(), a.slope());
    }
}

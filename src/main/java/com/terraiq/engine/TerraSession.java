package com.terraiq.engine;

import com.terraiq.data.LandStore;
import com.terraiq.data.ListingData;
import com.terraiq.data.MapEntry;
import com.terraiq.data.PricePoint;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.model.ParcelStats;
import com.terraiq.price.FairValueCalculator;
import com.terraiq.price.PriceAnalyzer;
import com.terraiq.price.PriceVerdict;
import com.terraiq.price.RiskScorer;
import com.terraiq.registry.Overlap;
import com.terraiq.subdivide.SubdivisionResult;
import com.terraiq.usage.CropMatch;
import com.terraiq.usage.CropRequirement;
import com.terraiq.util.UndoManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * The working session shared by the console menu and the website: it reads from a LandStore, caches analyses and
 * remembers applied subdivisions (with undo). Methods are synchronized because web requests run in parallel.
 */
public final class TerraSession {
    private final LandStore store;
    private final TerraEngine engine;
    private final double defaultRainMm;
    private final PriceAnalyzer priceAnalyzer = new PriceAnalyzer();
    private final FairValueCalculator fairValue = new FairValueCalculator();
    private final RiskScorer riskScorer = new RiskScorer();
    private final Map<String, MapAnalysis> cache = new LinkedHashMap<>();
    private final Map<Long, Map<String, SubdivisionResult>> applied = new LinkedHashMap<>();
    private final UndoManager undo = new UndoManager();

    public TerraSession(LandStore store, TerraEngine engine, double defaultRainMm) {
        this.store = store;
        this.engine = engine;
        this.defaultRainMm = defaultRainMm;
    }

    public TerraEngine engine() {
        return engine;
    }

    public LandStore store() {
        return store;
    }

    public double defaultRainMm() {
        return defaultRainMm;
    }

    public List<MapEntry> maps() {
        return store.maps();
    }

    public MapEntry mapEntry(long id) {
        return store.map(id).orElseThrow(() -> new NoSuchElementException("No map with id " + id));
    }

    public synchronized MapAnalysis analysis(long mapId) {
        return analysis(mapId, defaultRainMm);
    }

    public synchronized MapAnalysis analysis(long mapId, double rainMm) {
        String key = mapId + "|" + rainMm;
        MapAnalysis cached = cache.get(key);
        if (cached == null) {
            mapEntry(mapId); // fails with a clear message if the id does not exist
            LandMap map = store.loadMap(mapId);
            cached = engine.analyze(mapId, map, rainMm);
            cache.put(key, cached);
        }
        return cached;
    }

    public List<CropRequirement> crops() {
        return store.crops();
    }

    // ------------------------------------------------------------------ subdivisions (with undo)

    public synchronized Map<String, SubdivisionResult> appliedFor(long mapId) {
        return Map.copyOf(applied.getOrDefault(mapId, Map.of()));
    }

    public synchronized Optional<SubdivisionResult> appliedSubdivision(long mapId, String label) {
        return Optional.ofNullable(applied.getOrDefault(mapId, Map.of()).get(label));
    }

    public synchronized void applySubdivision(long mapId, String label, SubdivisionResult result) {
        Map<String, SubdivisionResult> forMap = applied.computeIfAbsent(mapId, k -> new LinkedHashMap<>());
        SubdivisionResult previous = forMap.put(label, result);
        undo.push("Subdivision of " + label + " (" + result.strategy() + ")", () -> restore(mapId, label, previous));
    }

    /** Merges the sub-plots of a parcel back into one parcel. */
    public synchronized boolean mergeSubdivision(long mapId, String label) {
        Map<String, SubdivisionResult> forMap = applied.get(mapId);
        if (forMap == null || !forMap.containsKey(label)) {
            return false;
        }
        SubdivisionResult previous = forMap.remove(label);
        undo.push("Merge of " + label, () -> restore(mapId, label, previous));
        return true;
    }

    private void restore(long mapId, String label, SubdivisionResult previous) {
        Map<String, SubdivisionResult> forMap = applied.computeIfAbsent(mapId, k -> new LinkedHashMap<>());
        if (previous == null) {
            forMap.remove(label);
        } else {
            forMap.put(label, previous);
        }
    }

    /** @return description of what was undone, or empty if there was nothing to undo */
    public synchronized Optional<String> undo() {
        return undo.undo();
    }

    public synchronized Optional<String> lastAction() {
        return undo.peek();
    }

    // ------------------------------------------------------------------ price intelligence

    public List<ListingData> listings() {
        return store.listings();
    }

    public List<PriceReport> priceReports() {
        List<PriceReport> list = new ArrayList<>();
        for (ListingData l : store.listings()) {
            list.add(priceReport(l));
        }
        return list;
    }

    public PriceReport priceReport(long listingId) {
        return priceReport(store.listing(listingId)
                .orElseThrow(() -> new NoSuchElementException("No listing with id " + listingId)));
    }

    public PriceReport priceReport(ListingData l) {
        List<Double> comparables = new ArrayList<>();
        for (ListingData other : store.listings()) {
            if (other.id() != l.id() && other.district().equalsIgnoreCase(l.district()) && other.soil() == l.soil()) {
                comparables.add(other.pricePerAcre());
            }
        }
        PriceVerdict verdict = priceAnalyzer.analyze(l.pricePerAcre(), comparables);

        List<CropMatch> matches;
        com.terraiq.model.RiskLevel floodRisk = null;
        boolean disputed = false;
        Double waterDist = null;
        String mapName = null;
        Optional<Parcel> parcel = Optional.empty();
        MapAnalysis an = null;
        if (l.linked() && store.map(l.mapId()).isPresent()) {
            an = analysis(l.mapId());
            mapName = an.map().name();
            parcel = an.parcel(l.parcelLabel());
        }
        if (an != null && parcel.isPresent()) {
            Parcel p = parcel.get();
            ParcelStats s = an.statsOf(p);
            matches = engine.crops(an, p, store.crops(), l.soilPh(), l.rainfallMm());
            floodRisk = s.floodRisk();
            waterDist = s.minWaterDist();
            disputed = isDisputed(an, p);
        } else {
            matches = engine.cropsForSoil(store.crops(), l.soil(), l.soilPh(), l.rainfallMm());
        }
        var risk = riskScorer.score(new RiskScorer.Input(floodRisk, l.missingDocuments(), verdict.level(),
                disputed, waterDist));
        List<PricePoint> history = store.history(l.id());
        double trend = 0;
        if (history.size() >= 2 && history.get(0).totalPrice() > 0) {
            trend = (history.get(history.size() - 1).totalPrice() - history.get(0).totalPrice())
                    / history.get(0).totalPrice() * 100.0;
        }
        return new PriceReport(l, verdict, fairValue.estimate(matches, l.pricePerAcre()), risk,
                matches.stream().limit(3).toList(), history, trend, mapName);
    }

    /** A parcel is in a boundary dispute when a claim in its owner's name overlaps another claim. */
    public static boolean isDisputed(MapAnalysis a, Parcel p) {
        for (Overlap o : a.overlaps()) {
            if (o.a().owner().equalsIgnoreCase(p.ownerName()) || o.b().owner().equalsIgnoreCase(p.ownerName())) {
                return true;
            }
        }
        return false;
    }
}

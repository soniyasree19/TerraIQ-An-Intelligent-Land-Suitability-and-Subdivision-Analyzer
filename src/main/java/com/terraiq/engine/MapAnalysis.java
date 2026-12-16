package com.terraiq.engine;

import com.terraiq.analysis.FloodResult;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.model.ParcelStats;
import com.terraiq.registry.Overlap;
import com.terraiq.registry.ParcelRegistry;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Everything computed once for a map at a given rainfall. */
public record MapAnalysis(long mapId, LandMap map, double rainMm, List<Parcel> parcels, FloodResult flood,
                          double[][] slope, Map<String, ParcelStats> stats, ParcelRegistry registry,
                          List<Overlap> overlaps) {

    public Optional<Parcel> parcel(String label) {
        return registry.find(label);
    }

    public ParcelStats statsOf(Parcel p) {
        return stats.get(p.label());
    }
}

package com.terraiq.analysis;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.model.ParcelStats;
import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;

import java.util.EnumMap;
import java.util.Map;

/** Builds the summary numbers (ParcelStats) of a parcel. */
public final class ParcelAnalyzer {

    public ParcelStats stats(LandMap map, Parcel parcel, FloodResult flood, double[][] slope) {
        int n = parcel.area();
        double elev = 0;
        double slopeSum = 0;
        double minWater = Double.MAX_VALUE;
        double minRoad = Double.MAX_VALUE;
        double roadSum = 0;
        Map<SoilType, Integer> soilCount = new EnumMap<>(SoilType.class);
        Map<Zone, Integer> zoneCount = new EnumMap<>(Zone.class);
        for (Cell c : parcel.cells()) {
            elev += c.elevation();
            slopeSum += slope[c.row()][c.col()];
            minWater = Math.min(minWater, c.waterDist());
            minRoad = Math.min(minRoad, c.roadDist());
            roadSum += c.roadDist();
            soilCount.merge(c.soil(), 1, Integer::sum);
            zoneCount.merge(c.zone(), 1, Integer::sum);
        }
        Map<SoilType, Double> share = new EnumMap<>(SoilType.class);
        SoilType dominantSoil = null;
        int bestSoil = -1;
        for (SoilType s : SoilType.values()) {
            int cnt = soilCount.getOrDefault(s, 0);
            if (cnt > 0) {
                share.put(s, cnt / (double) n);
            }
            if (cnt > bestSoil) {
                bestSoil = cnt;
                dominantSoil = s;
            }
        }
        Zone dominantZone = null;
        int bestZone = -1;
        for (Zone z : Zone.values()) {
            int cnt = zoneCount.getOrDefault(z, 0);
            if (cnt > bestZone) {
                bestZone = cnt;
                dominantZone = z;
            }
        }
        int flooded = flood.floodedIn(parcel);
        double ratio = flooded / (double) n;
        return new ParcelStats(parcel.label(), n, n * map.cellAcres(), elev / n, slopeSum / n, minWater, minRoad,
                roadSum / n, share, dominantSoil, dominantZone, flooded, ratio, FloodResult.riskOf(ratio));
    }
}

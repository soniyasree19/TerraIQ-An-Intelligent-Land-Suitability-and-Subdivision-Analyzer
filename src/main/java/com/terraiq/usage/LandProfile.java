package com.terraiq.usage;

import com.terraiq.model.ParcelStats;
import com.terraiq.model.SoilType;

import java.util.EnumMap;
import java.util.Map;

/** What we know about a piece of land when matching crops. Unknown values are null and are skipped. */
public record LandProfile(Map<SoilType, Double> soilShare, Double avgSlope, Double minWaterDist,
                          Double ph, Double rainfallMm) {

    public static LandProfile of(ParcelStats s, Double ph, Double rainfall) {
        return new LandProfile(s.soilShare(), s.avgSlope(), s.minWaterDist(), ph, rainfall);
    }

    public static LandProfile soilOnly(SoilType soil, Double ph, Double rainfall) {
        Map<SoilType, Double> share = new EnumMap<>(SoilType.class);
        share.put(soil, 1.0);
        return new LandProfile(share, null, null, ph, rainfall);
    }
}

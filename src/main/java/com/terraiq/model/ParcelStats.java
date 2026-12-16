package com.terraiq.model;

import java.util.Map;

/** Summary numbers for one parcel; the input of every scoring rule. */
public record ParcelStats(String label, int cells, double acres, double avgElevation, double avgSlope,
                          double minWaterDist, double minRoadDist, double avgRoadDist,
                          Map<SoilType, Double> soilShare, SoilType dominantSoil, Zone dominantZone,
                          int floodedCells, double floodRatio, RiskLevel floodRisk) {
}

package com.terraiq.usage;

import com.terraiq.model.SoilType;

import java.util.Set;

/**
 * Growing needs of a crop. The numbers in the sample data are approximate planning ranges for learning;
 * replace them with values from ICAR, FAO or your state agriculture university before relying on them.
 */
public record CropRequirement(String name, Set<SoilType> soils, double phMin, double phMax,
                              double rainMin, double rainMax, double maxWaterDist, double maxSlope,
                              double yieldQtlPerAcre, double pricePerQtl, double costPerAcre) {

    public double netIncomePerAcre() {
        return yieldQtlPerAcre * pricePerQtl - costPerAcre;
    }
}

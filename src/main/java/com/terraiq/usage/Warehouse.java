package com.terraiq.usage;

import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Warehouse extends LandUse {
    private static final Map<SoilType, Double> SOIL = Map.of(SoilType.RED, 1.0, SoilType.LOAM, 0.8,
            SoilType.SAND, 0.7, SoilType.CLAY, 0.5, SoilType.BLACK, 0.3);

    @Override
    public String name() {
        return "Warehouse";
    }

    @Override
    protected List<Rule> rules() {
        return List.of(
                RuleKit.road("warehouse.road", 35, 40, 200),
                RuleKit.slope("warehouse.slope", 25),
                RuleKit.zone("warehouse.zone", 20, Set.of(Zone.INDUSTRIAL), Set.of(Zone.COMMERCIAL)),
                RuleKit.soil("warehouse.soil", 10, SOIL),
                RuleKit.size("warehouse.size", 10, 30, 15),
                RuleKit.flood("warehouse.flood", 25, 12));
    }
}

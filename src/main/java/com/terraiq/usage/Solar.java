package com.terraiq.usage;

import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Solar extends LandUse {
    // keep fertile land for farming: low-fertility soil suits solar better
    private static final Map<SoilType, Double> SOIL = Map.of(SoilType.SAND, 1.0, SoilType.RED, 0.9,
            SoilType.CLAY, 0.6, SoilType.LOAM, 0.4, SoilType.BLACK, 0.3);

    @Override
    public String name() {
        return "Solar";
    }

    @Override
    protected List<Rule> rules() {
        return List.of(
                RuleKit.slope("solar.slope", 30),
                RuleKit.zone("solar.zone", 20, Set.of(Zone.INDUSTRIAL), Set.of(Zone.AGRICULTURAL, Zone.COMMERCIAL)),
                RuleKit.soil("solar.soil", 15, SOIL),
                RuleKit.road("solar.road", 15, 300, 800),
                RuleKit.size("solar.size", 20, 40, 20),
                RuleKit.flood("solar.flood", 20, 10));
    }
}

package com.terraiq.usage;

import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Farming extends LandUse {
    private static final Map<SoilType, Double> SOIL = Map.of(SoilType.LOAM, 1.0, SoilType.BLACK, 0.95,
            SoilType.CLAY, 0.7, SoilType.RED, 0.5, SoilType.SAND, 0.3);

    @Override
    public String name() {
        return "Farming";
    }

    @Override
    protected List<Rule> rules() {
        return List.of(
                RuleKit.soil("farming.soil", 30, SOIL),
                RuleKit.water("farming.water", 25, 100, 300),
                RuleKit.slope("farming.slope", 15),
                RuleKit.zone("farming.zone", 15, Set.of(Zone.AGRICULTURAL), Set.of()),
                RuleKit.road("farming.road", 10, 200, 500),
                RuleKit.flood("farming.flood", 20, 10));
    }
}

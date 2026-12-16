package com.terraiq.usage;

import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Housing extends LandUse {
    // foundation stability: expansive black soil and soft clay are weaker
    private static final Map<SoilType, Double> SOIL = Map.of(SoilType.RED, 1.0, SoilType.LOAM, 0.9,
            SoilType.SAND, 0.7, SoilType.CLAY, 0.5, SoilType.BLACK, 0.3);

    @Override
    public String name() {
        return "Housing";
    }

    @Override
    protected List<Rule> rules() {
        return List.of(
                RuleKit.slope("housing.slope", 25),
                RuleKit.road("housing.road", 25, 60, 200),
                RuleKit.water("housing.water", 15, 300, 800),
                RuleKit.zone("housing.zone", 20, Set.of(Zone.RESIDENTIAL), Set.of(Zone.COMMERCIAL)),
                RuleKit.soil("housing.soil", 15, SOIL),
                RuleKit.flood("housing.flood", 25, 12));
    }
}

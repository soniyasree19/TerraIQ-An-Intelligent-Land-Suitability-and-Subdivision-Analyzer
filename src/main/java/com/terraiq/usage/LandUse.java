package com.terraiq.usage;

import com.terraiq.model.ParcelStats;

import java.util.ArrayList;
import java.util.List;

/** A way of using land. Each use has its own rules; every rule explains its points. */
public abstract class LandUse {

    public abstract String name();

    protected abstract List<Rule> rules();

    public Score score(ParcelStats stats, ScoringConfig config) {
        List<Finding> findings = new ArrayList<>();
        int total = 0;
        for (Rule rule : rules()) {
            Finding f = rule.evaluate(stats, config);
            findings.add(f);
            total += f.points();
        }
        return new Score(name(), Math.max(0, Math.min(100, total)), findings);
    }
}

package com.terraiq.usage;

import com.terraiq.model.ParcelStats;

/** One scoring factor (soil, slope, road access, ...). */
@FunctionalInterface
public interface Rule {
    Finding evaluate(ParcelStats stats, ScoringConfig config);
}

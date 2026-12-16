package com.terraiq.price;

import com.terraiq.usage.CropMatch;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Fair value = net income of the best suitable crop / capitalisation rate.
 * The rate is an assumption (default 8%): tune it with local land-return data.
 */
public final class FairValueCalculator {
    private final double capRate;

    public FairValueCalculator(double capRate) {
        this.capRate = capRate;
    }

    public FairValueCalculator() {
        this(0.08);
    }

    public Optional<FairValue> estimate(List<CropMatch> matches, double askingPerAcre) {
        return matches.stream()
                .filter(m -> m.verdict() != CropMatch.Verdict.UNSUITABLE)
                .filter(m -> m.crop().netIncomePerAcre() > 0)
                .max(Comparator.comparingDouble(m -> m.crop().netIncomePerAcre() * m.percent()))
                .map(m -> {
                    double net = m.crop().netIncomePerAcre();
                    return new FairValue(m.crop().name(), net, net / capRate, askingPerAcre / net);
                });
    }
}

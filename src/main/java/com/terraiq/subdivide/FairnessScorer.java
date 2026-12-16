package com.terraiq.subdivide;

import com.terraiq.model.Cell;
import com.terraiq.util.Stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Builds a SubdivisionResult from a list of cell groups and scores its fairness. */
final class FairnessScorer {
    static final double ACCESS_METRES = 30;

    private FairnessScorer() {
    }

    static void validate(int cellCount, int n) {
        if (n < 2) {
            throw new IllegalArgumentException("A plot must be split into at least 2 parts");
        }
        if (n > cellCount) {
            throw new IllegalArgumentException("Cannot split " + cellCount + " cells into " + n + " parts");
        }
        if (n > 26) {
            throw new IllegalArgumentException("At most 26 parts are supported");
        }
    }

    static SubdivisionResult build(String strategy, String parcelLabel, List<List<Cell>> groups, ValueModel vm) {
        List<SubPlot> plots = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            List<Cell> cells = groups.get(i);
            double value = 0;
            int flood = 0;
            int access = 0;
            for (Cell c : cells) {
                value += vm.value(c);
                if (vm.floodProne(c)) {
                    flood++;
                }
                if (c.roadDist() <= ACCESS_METRES) {
                    access++;
                }
            }
            plots.add(new SubPlot(String.valueOf((char) ('A' + i)), List.copyOf(cells), value, flood, access));
        }
        double areaSpread = Stats.spreadPercent(plots.stream().map(p -> (double) p.area()).toList());
        double valueSpread = Stats.spreadPercent(plots.stream().map(SubPlot::value).toList());
        int accessParts = (int) plots.stream().filter(p -> p.accessCells() > 0).count();
        return new SubdivisionResult(strategy, parcelLabel, plots, areaSpread, valueSpread, accessParts,
                Fairness.fromValueSpread(valueSpread), explain(plots));
    }

    private static String explain(List<SubPlot> plots) {
        SubPlot big = plots.stream().max(Comparator.comparingInt(SubPlot::area)).orElseThrow();
        SubPlot small = plots.stream().min(Comparator.comparingInt(SubPlot::area)).orElseThrow();
        if (big.area() == small.area()) {
            SubPlot rich = plots.stream().max(Comparator.comparingDouble(SubPlot::value)).orElseThrow();
            SubPlot poor = plots.stream().min(Comparator.comparingDouble(SubPlot::value)).orElseThrow();
            return String.format("All plots have %d cells, but plot %s is worth %.1f against %.1f for plot %s "
                            + "(%d flood-prone cells vs %d).", big.area(), rich.id(), rich.value(), poor.value(),
                    poor.id(), poor.floodCells(), rich.floodCells());
        }
        String facts = String.format("Plot %s has %d cells (avg value %.2f, %d flood-prone) and plot %s has %d cells "
                        + "(avg value %.2f, %d flood-prone)", big.id(), big.area(), big.avgValue(), big.floodCells(),
                small.id(), small.area(), small.avgValue(), small.floodCells());
        return big.avgValue() < small.avgValue()
                ? facts + ": the larger plot is lower-value land, so it needs more area to match in value."
                : facts + ".";
    }
}

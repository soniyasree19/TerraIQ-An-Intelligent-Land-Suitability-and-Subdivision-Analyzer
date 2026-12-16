package com.terraiq.subdivide;

import java.util.List;

public record SubdivisionResult(String strategy, String parcelLabel, List<SubPlot> plots, double areaSpread,
                                double valueSpread, int accessParts, Fairness fairness, String why) {

    public int parts() {
        return plots.size();
    }
}

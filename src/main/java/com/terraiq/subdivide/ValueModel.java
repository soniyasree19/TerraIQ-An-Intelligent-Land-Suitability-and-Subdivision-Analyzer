package com.terraiq.subdivide;

import com.terraiq.analysis.FloodResult;
import com.terraiq.model.Cell;

/**
 * Relative value of one cell (1.0 = ordinary land). These factors are assumptions that the user can change.
 */
public final class ValueModel {
    private final FloodResult flood;
    private final double[][] slope;

    public ValueModel(FloodResult flood, double[][] slope) {
        this.flood = flood;
        this.slope = slope;
    }

    public double value(Cell c) {
        double v = switch (c.soil()) {
            case LOAM -> 1.20;
            case BLACK -> 1.15;
            case CLAY -> 1.00;
            case RED -> 0.90;
            case SAND -> 0.70;
        };
        if (flood.isFlooded(c.row(), c.col())) {
            v *= 0.30;
        }
        if (c.roadDist() <= 30) {
            v *= 1.20;
        }
        if (slope[c.row()][c.col()] > 8) {
            v *= 0.80;
        }
        return v;
    }

    public boolean floodProne(Cell c) {
        return flood.isFlooded(c.row(), c.col());
    }

}

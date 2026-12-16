package com.terraiq.analysis;

import com.terraiq.model.Cell;
import com.terraiq.model.Parcel;
import com.terraiq.model.RiskLevel;

import java.util.List;

/** Result of a rain simulation. */
public final class FloodResult {

    /** A natural depression where water collects. */
    public record Pool(int id, List<Cell> cells, double spillLevel, double minElevation, double maxDepth,
                       double capacity, double volume, double fillFraction, double waterline,
                       int catchmentCells, int floodedCells) {

        public String bounds() {
            int r1 = Integer.MAX_VALUE;
            int c1 = Integer.MAX_VALUE;
            int r2 = -1;
            int c2 = -1;
            for (Cell c : cells) {
                r1 = Math.min(r1, c.row());
                c1 = Math.min(c1, c.col());
                r2 = Math.max(r2, c.row());
                c2 = Math.max(c2, c.col());
            }
            return "(r" + r1 + ",c" + c1 + ")-(r" + r2 + ",c" + c2 + ")";
        }
    }

    private final double rainMm;
    private final List<Pool> pools;
    private final boolean[][] flooded;
    private final boolean[][] prone;

    FloodResult(double rainMm, List<Pool> pools, boolean[][] flooded, boolean[][] prone) {
        this.rainMm = rainMm;
        this.pools = pools;
        this.flooded = flooded;
        this.prone = prone;
    }

    public double rainMm() {
        return rainMm;
    }

    public List<Pool> pools() {
        return pools;
    }

    /** Cells under water at this rainfall. */
    public boolean isFlooded(int r, int c) {
        return flooded[r][c];
    }

    /** Cells that are in a natural depression (can hold water). */
    public boolean isProne(int r, int c) {
        return prone[r][c];
    }

    public boolean[][] floodedMask() {
        return flooded;
    }

    public int floodedCount() {
        int n = 0;
        for (boolean[] row : flooded) {
            for (boolean b : row) {
                if (b) {
                    n++;
                }
            }
        }
        return n;
    }

    public int proneCount() {
        int n = 0;
        for (boolean[] row : prone) {
            for (boolean b : row) {
                if (b) {
                    n++;
                }
            }
        }
        return n;
    }

    public int floodedIn(Parcel p) {
        int n = 0;
        for (Cell c : p.cells()) {
            if (flooded[c.row()][c.col()]) {
                n++;
            }
        }
        return n;
    }

    public int proneIn(Parcel p) {
        int n = 0;
        for (Cell c : p.cells()) {
            if (prone[c.row()][c.col()]) {
                n++;
            }
        }
        return n;
    }

    public static RiskLevel riskOf(double floodedRatio) {
        if (floodedRatio >= 0.15) {
            return RiskLevel.HIGH;
        }
        if (floodedRatio >= 0.05) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }
}

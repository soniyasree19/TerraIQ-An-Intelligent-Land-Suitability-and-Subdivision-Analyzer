package com.terraiq;

import com.terraiq.data.MapAssembler;
import com.terraiq.model.Cell;
import com.terraiq.model.Zone;
import com.terraiq.model.LandMap;
import com.terraiq.model.SoilType;

/** Builds small maps for the tests (cell size 10 m, so slope% = height difference x 10). */
final class TestMaps {
    private TestMaps() {
    }

    interface SoilFn {
        SoilType at(int r, int c);
    }

    interface RoadFn {
        double at(int r, int c);
    }

    interface OwnerFn {
        int at(int r, int c);
    }

    static LandMap build(double[][] elev, OwnerFn owner, SoilFn soil, RoadFn road) {
        java.util.List<Cell> cells = new java.util.ArrayList<>();
        for (int r = 0; r < elev.length; r++) {
            for (int c = 0; c < elev[0].length; c++) {
                cells.add(new Cell(r, c, elev[r][c], soil.at(r, c), 0, road.at(r, c), Zone.AGRICULTURAL,
                        owner.at(r, c)));
            }
        }
        return MapAssembler.assemble("Test", "Testville", 10, cells, new java.util.LinkedHashMap<>(),
                new java.util.ArrayList<>());
    }

    /** All LOAM, owner 1, road far away (no road cell). */
    static LandMap withElevation(double[][] elev) {
        return build(elev, (r, c) -> 1, (r, c) -> SoilType.LOAM, (r, c) -> 50);
    }

    static double[][] flat(int rows, int cols, double value) {
        double[][] e = new double[rows][cols];
        for (double[] row : e) {
            java.util.Arrays.fill(row, value);
        }
        return e;
    }
}

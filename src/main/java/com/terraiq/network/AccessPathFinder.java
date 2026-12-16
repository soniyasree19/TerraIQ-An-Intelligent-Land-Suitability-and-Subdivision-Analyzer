package com.terraiq.network;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;

import java.util.Optional;

/** Cheapest route from a cell to the nearest road cell. */
public final class AccessPathFinder {

    public Optional<PathResult> toNearestRoad(LandMap map, boolean[][] flooded, Cell start) {
        GridDijkstra.Result res = GridDijkstra.run(map, flooded, start);
        Cell best = null;
        double bestCost = Double.POSITIVE_INFINITY;
        for (int r = 0; r < map.rows(); r++) {
            for (int c = 0; c < map.cols(); c++) {
                Cell cell = map.cell(r, c);
                if (cell.isRoad() && res.costTo(cell) < bestCost) {
                    bestCost = res.costTo(cell);
                    best = cell;
                }
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(new PathResult(res.pathTo(best), bestCost));
    }
}

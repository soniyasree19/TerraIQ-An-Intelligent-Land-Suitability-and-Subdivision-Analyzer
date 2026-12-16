package com.terraiq.network;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;
import com.terraiq.subdivide.SubPlot;
import com.terraiq.util.UnionFind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Plans internal roads with Kruskal's minimum spanning tree.
 * Nodes are the sub-plot entrances plus one extra node for the existing road; edge weights are grid-Dijkstra costs.
 */
public final class RoadPlanner {

    private record Candidate(int from, int to, double cost, List<Cell> cells) {
    }

    public RoadPlan plan(LandMap map, boolean[][] flooded, List<SubPlot> plots, double[][] slope) {
        int n = plots.size();
        List<Cell> entrances = new ArrayList<>();
        for (SubPlot p : plots) {
            entrances.add(entrance(p, slope));
        }
        int roadNode = n;
        List<Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            GridDijkstra.Result res = GridDijkstra.run(map, flooded, entrances.get(i));
            for (int j = i + 1; j < n; j++) {
                Cell target = entrances.get(j);
                double cost = res.costTo(target);
                if (!Double.isInfinite(cost)) {
                    candidates.add(new Candidate(i, j, cost, res.pathTo(target)));
                }
            }
            Cell nearestRoad = null;
            double best = Double.POSITIVE_INFINITY;
            for (int r = 0; r < map.rows(); r++) {
                for (int c = 0; c < map.cols(); c++) {
                    Cell cell = map.cell(r, c);
                    if (cell.isRoad() && res.costTo(cell) < best) {
                        best = res.costTo(cell);
                        nearestRoad = cell;
                    }
                }
            }
            if (nearestRoad != null) {
                candidates.add(new Candidate(i, roadNode, best, res.pathTo(nearestRoad)));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::cost));

        UnionFind uf = new UnionFind(n + 1);
        List<RoadPlan.Edge> chosen = new ArrayList<>();
        Set<Cell> newCells = new LinkedHashSet<>();
        double total = 0;
        for (Candidate c : candidates) {
            if (uf.union(c.from(), c.to())) {
                chosen.add(new RoadPlan.Edge(c.from(), c.to() == roadNode ? -1 : c.to(), c.cost(), c.cells()));
                total += c.cost();
                for (Cell cell : c.cells()) {
                    if (!cell.isRoad()) {
                        newCells.add(cell);
                    }
                }
            }
        }
        // connected when plots and the main road form one component (only possible if a road exists)
        boolean connected = uf.components() == 1;
        return new RoadPlan(chosen, entrances, newCells.size(), total, connected);
    }

    /** The cell of the sub-plot closest to a road; ties go to the flattest, then the first. */
    static Cell entrance(SubPlot plot, double[][] slope) {
        Cell best = plot.cells().get(0);
        for (Cell c : plot.cells()) {
            if (c.roadDist() < best.roadDist() || (c.roadDist() == best.roadDist()
                    && slope[c.row()][c.col()] < slope[best.row()][best.col()])) {
                best = c;
            }
        }
        return best;
    }
}

package com.terraiq.network;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Dijkstra's shortest path over the grid (4 directions).
 * Cost of a step = 1 + slope% / 10 (so steeper steps cost more), plus 5 for stepping into a flooded cell.
 */
public final class GridDijkstra {
    private static final int[] DR = {-1, 1, 0, 0};
    private static final int[] DC = {0, 0, -1, 1};
    private static final double FLOOD_PENALTY = 5.0;

    /** Distances from one start cell to every cell, plus the route back (prev). */
    public record Result(LandMap map, double[] dist, int[] prev, int start) {

        public double costTo(Cell target) {
            return dist[target.row() * map.cols() + target.col()];
        }

        /** Cells from the start to the target, or an empty list if unreachable. */
        public List<Cell> pathTo(Cell target) {
            int idx = target.row() * map.cols() + target.col();
            if (Double.isInfinite(dist[idx])) {
                return List.of();
            }
            List<Cell> path = new ArrayList<>();
            for (int cur = idx; cur != -1; cur = prev[cur]) {
                path.add(map.cell(cur / map.cols(), cur % map.cols()));
            }
            Collections.reverse(path);
            return path;
        }
    }

    public static double stepCost(LandMap map, boolean[][] flooded, Cell from, Cell to) {
        double cost = 1.0 + Math.abs(to.elevation() - from.elevation()) / map.cellSize() * 10.0;
        if (flooded != null && flooded[to.row()][to.col()]) {
            cost += FLOOD_PENALTY;
        }
        return cost;
    }

    public static Result run(LandMap map, boolean[][] flooded, Cell start) {
        int cols = map.cols();
        int n = map.rows() * cols;
        double[] dist = new double[n];
        int[] prev = new int[n];
        Arrays.fill(dist, Double.POSITIVE_INFINITY);
        Arrays.fill(prev, -1);
        int s = start.row() * cols + start.col();
        dist[s] = 0;
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        pq.add(new double[]{0, s});
        while (!pq.isEmpty()) {
            double[] top = pq.poll();
            int u = (int) top[1];
            if (top[0] > dist[u]) {
                continue;
            }
            Cell cu = map.cell(u / cols, u % cols);
            for (int k = 0; k < 4; k++) {
                int nr = cu.row() + DR[k];
                int nc = cu.col() + DC[k];
                if (!map.inBounds(nr, nc)) {
                    continue;
                }
                int v = nr * cols + nc;
                double nd = dist[u] + stepCost(map, flooded, cu, map.cell(nr, nc));
                if (nd < dist[v]) {
                    dist[v] = nd;
                    prev[v] = u;
                    pq.add(new double[]{nd, v});
                }
            }
        }
        return new Result(map, dist, prev, s);
    }
}

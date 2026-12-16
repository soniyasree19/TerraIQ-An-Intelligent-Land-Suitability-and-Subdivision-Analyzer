package com.terraiq.analysis;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;
import com.terraiq.model.SoilType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Rain simulation in three steps.
 * <ol>
 *   <li><b>Priority-flood</b> (min-heap): water can leave the map over any border cell, so we grow inwards from
 *       the border, always visiting the lowest cell first. The "spill level" of a cell is the level water must
 *       reach before it can escape. Cells whose spill level is above their ground level lie in a depression.</li>
 *   <li><b>Catchment</b>: every cell sends its rain to its lowest neighbour (steepest descent) until a cell with
 *       no lower neighbour is reached. Rain that ends in a depression fills it; the rest drains away.</li>
 *   <li><b>Filling</b>: runoff (rain x soil runoff coefficient) is compared with the depression's capacity to find
 *       the water line. Cells below the water line are flooded.</li>
 * </ol>
 * Assumption: simplified model, not a hydrological forecast.
 */
public final class FloodSimulator {
    private static final double EPS = 1e-9;
    private static final int[] DR = {-1, 1, 0, 0};
    private static final int[] DC = {0, 0, -1, 1};

    public static double runoffCoefficient(SoilType soil) {
        return switch (soil) {
            case CLAY -> 0.80;
            case BLACK -> 0.70;
            case LOAM, RED -> 0.50;
            case SAND -> 0.25;
        };
    }

    public FloodResult simulate(LandMap map, double rainMm) {
        int rows = map.rows();
        int cols = map.cols();
        int n = rows * cols;

        // 1. priority-flood: spill level of every cell
        double[][] spill = new double[rows][cols];
        boolean[][] seen = new boolean[rows][cols];
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (r == 0 || c == 0 || r == rows - 1 || c == cols - 1) {
                    spill[r][c] = map.cell(r, c).elevation();
                    seen[r][c] = true;
                    pq.add(new double[]{spill[r][c], r * cols + c});
                }
            }
        }
        while (!pq.isEmpty()) {
            double[] top = pq.poll();
            int idx = (int) top[1];
            int r = idx / cols;
            int c = idx % cols;
            for (int k = 0; k < 4; k++) {
                int nr = r + DR[k];
                int nc = c + DC[k];
                if (map.inBounds(nr, nc) && !seen[nr][nc]) {
                    seen[nr][nc] = true;
                    spill[nr][nc] = Math.max(map.cell(nr, nc).elevation(), top[0]);
                    pq.add(new double[]{spill[nr][nc], nr * cols + nc});
                }
            }
        }

        // depressions -> pools (BFS over connected depression cells with the same spill level)
        boolean[][] prone = new boolean[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                prone[r][c] = spill[r][c] - map.cell(r, c).elevation() > EPS;
            }
        }
        int[][] poolOf = new int[rows][cols];
        for (int[] row : poolOf) {
            java.util.Arrays.fill(row, -1);
        }
        List<List<Cell>> poolCells = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (prone[r][c] && poolOf[r][c] < 0) {
                    int id = poolCells.size();
                    List<Cell> cells = new ArrayList<>();
                    Deque<int[]> queue = new ArrayDeque<>();
                    queue.add(new int[]{r, c});
                    poolOf[r][c] = id;
                    while (!queue.isEmpty()) {
                        int[] cur = queue.poll();
                        cells.add(map.cell(cur[0], cur[1]));
                        for (int k = 0; k < 4; k++) {
                            int nr = cur[0] + DR[k];
                            int nc = cur[1] + DC[k];
                            if (map.inBounds(nr, nc) && prone[nr][nc] && poolOf[nr][nc] < 0
                                    && Math.abs(spill[nr][nc] - spill[cur[0]][cur[1]]) < EPS) {
                                poolOf[nr][nc] = id;
                                queue.add(new int[]{nr, nc});
                            }
                        }
                    }
                    poolCells.add(cells);
                }
            }
        }

        // 2. catchment: steepest descent to a terminal cell
        int[] next = new int[n];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int best = r * cols + c;
                double bestElev = map.cell(r, c).elevation();
                for (int k = 0; k < 4; k++) {
                    int nr = r + DR[k];
                    int nc = c + DC[k];
                    if (map.inBounds(nr, nc) && map.cell(nr, nc).elevation() < bestElev) {
                        bestElev = map.cell(nr, nc).elevation();
                        best = nr * cols + nc;
                    }
                }
                next[r * cols + c] = best;
            }
        }
        int[] terminal = new int[n];
        java.util.Arrays.fill(terminal, -1);
        List<Integer> path = new ArrayList<>();
        for (int start = 0; start < n; start++) {
            path.clear();
            int cur = start;
            while (terminal[cur] == -1) {
                path.add(cur);
                if (next[cur] == cur) {
                    terminal[cur] = cur;
                    break;
                }
                cur = next[cur];
            }
            int root = terminal[cur];
            for (int p : path) {
                terminal[p] = root;
            }
        }
        int pc = poolCells.size();
        int[] catchment = new int[pc];
        double[] volume = new double[pc];
        for (int idx = 0; idx < n; idx++) {
            int t = terminal[idx];
            int pid = poolOf[t / cols][t % cols];
            if (pid >= 0) {
                catchment[pid]++;
                volume[pid] += rainMm * runoffCoefficient(map.cell(idx / cols, idx % cols).soil());
            }
        }

        // 3. filling
        boolean[][] flooded = new boolean[rows][cols];
        List<FloodResult.Pool> pools = new ArrayList<>();
        for (int id = 0; id < pc; id++) {
            List<Cell> cells = poolCells.get(id);
            Cell first = cells.get(0);
            double spillLevel = spill[first.row()][first.col()];
            double minElev = Double.MAX_VALUE;
            double capacity = 0;
            double maxDepth = 0;
            for (Cell c : cells) {
                minElev = Math.min(minElev, c.elevation());
                double depth = spillLevel - c.elevation();
                capacity += depth * 1000.0; // metres -> millimetres of water over one cell
                maxDepth = Math.max(maxDepth, depth);
            }
            double fraction = capacity > 0 ? Math.min(1.0, volume[id] / capacity) : 0;
            double waterline = minElev + fraction * (spillLevel - minElev);
            int floodedCells = 0;
            for (Cell c : cells) {
                if (c.elevation() < waterline - EPS) {
                    flooded[c.row()][c.col()] = true;
                    floodedCells++;
                }
            }
            pools.add(new FloodResult.Pool(id + 1, List.copyOf(cells), spillLevel, minElev, maxDepth, capacity,
                    volume[id], fraction, waterline, catchment[id], floodedCells));
        }
        return new FloodResult(rainMm, pools, flooded, prone);
    }
}

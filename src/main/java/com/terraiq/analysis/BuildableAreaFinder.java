package com.terraiq.analysis;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** Finds the biggest flat, dry rectangle (largest rectangle of true cells, histogram + stack). */
public final class BuildableAreaFinder {

    public record Rect(int r1, int c1, int r2, int c2) {
        public int rows() {
            return r2 - r1 + 1;
        }

        public int cols() {
            return c2 - c1 + 1;
        }

        public int area() {
            return rows() * cols();
        }

        public String describe() {
            return rows() + " x " + cols() + " = " + area() + " cells";
        }
    }

    /** Result for one parcel. */
    public record Result(Optional<Rect> rect, int buildableCells, int parcelCells, double avgSlopeInRect,
                         boolean[][] mask) {
        public int rectCells() {
            return rect.map(Rect::area).orElse(0);
        }

        public double shareOfParcel() {
            return parcelCells == 0 ? 0 : rectCells() * 100.0 / parcelCells;
        }
    }

    /** A cell is buildable if it is in the parcel, not road, not flooded and not steeper than maxSlopePct. */
    public boolean[][] mask(LandMap map, FloodResult flood, Parcel parcel, double[][] slope, double maxSlopePct) {
        boolean[][] ok = new boolean[map.rows()][map.cols()];
        for (Cell c : parcel.cells()) {
            ok[c.row()][c.col()] = !c.isRoad() && !flood.isFlooded(c.row(), c.col())
                    && slope[c.row()][c.col()] <= maxSlopePct;
        }
        return ok;
    }

    public Result analyze(LandMap map, FloodResult flood, Parcel parcel, double[][] slope, double maxSlopePct) {
        boolean[][] mask = mask(map, flood, parcel, slope, maxSlopePct);
        int count = 0;
        for (boolean[] row : mask) {
            for (boolean b : row) {
                if (b) {
                    count++;
                }
            }
        }
        Optional<Rect> rect = largestRectangle(mask);
        double avg = 0;
        if (rect.isPresent()) {
            Rect r = rect.get();
            avg = new PrefixSum2D(slope).average(r.r1(), r.c1(), r.r2(), r.c2());
        }
        return new Result(rect, count, parcel.area(), avg, mask);
    }

    /** Largest all-true rectangle. O(rows x cols). */
    public Optional<Rect> largestRectangle(boolean[][] ok) {
        int rows = ok.length;
        if (rows == 0) {
            return Optional.empty();
        }
        int cols = ok[0].length;
        int[] height = new int[cols];
        int bestArea = 0;
        Rect best = null;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                height[c] = ok[r][c] ? height[c] + 1 : 0;
            }
            // largest rectangle in histogram using a stack of column indexes with rising heights
            Deque<Integer> stack = new ArrayDeque<>();
            for (int c = 0; c <= cols; c++) {
                int h = c == cols ? 0 : height[c];
                while (!stack.isEmpty() && height[stack.peek()] >= h) {
                    int top = stack.pop();
                    int hh = height[top];
                    int left = stack.isEmpty() ? 0 : stack.peek() + 1;
                    int width = c - left;
                    int area = hh * width;
                    if (area > bestArea) {
                        bestArea = area;
                        best = new Rect(r - hh + 1, left, r, c - 1);
                    }
                }
                stack.push(c);
            }
        }
        return Optional.ofNullable(best);
    }
}

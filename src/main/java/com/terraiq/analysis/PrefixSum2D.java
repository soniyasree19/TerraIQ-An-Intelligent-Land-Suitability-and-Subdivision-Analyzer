package com.terraiq.analysis;

/** 2D prefix sums: the sum or average of any rectangle in O(1). */
public final class PrefixSum2D {
    private final double[][] p;
    private final int rows;
    private final int cols;

    public PrefixSum2D(double[][] values) {
        rows = values.length;
        cols = values[0].length;
        p = new double[rows + 1][cols + 1];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                p[r + 1][c + 1] = values[r][c] + p[r][c + 1] + p[r + 1][c] - p[r][c];
            }
        }
    }

    /** Sum over rows r1..r2 and columns c1..c2 (inclusive). */
    public double sum(int r1, int c1, int r2, int c2) {
        if (r1 > r2 || c1 > c2 || r1 < 0 || c1 < 0 || r2 >= rows || c2 >= cols) {
            throw new IllegalArgumentException("Region outside the map");
        }
        return p[r2 + 1][c2 + 1] - p[r1][c2 + 1] - p[r2 + 1][c1] + p[r1][c1];
    }

    public double average(int r1, int c1, int r2, int c2) {
        return sum(r1, c1, r2, c2) / ((r2 - r1 + 1) * (c2 - c1 + 1));
    }
}

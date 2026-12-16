package com.terraiq.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** A land map: a grid of cells plus metadata (owners and survey claims). */
public final class LandMap {
    public static final double SQ_METRES_PER_ACRE = 4046.8564224;

    private final String name;
    private final String district;
    private final double cellSize;
    private final Cell[][] grid;
    private final Map<Integer, String> owners;
    private final List<Claim> claims;

    public LandMap(String name, String district, double cellSize, Cell[][] grid,
                   Map<Integer, String> owners, List<Claim> claims) {
        this.name = name;
        this.district = district;
        this.cellSize = cellSize;
        this.grid = grid;
        this.owners = Collections.unmodifiableMap(owners);
        this.claims = Collections.unmodifiableList(claims);
    }

    public String name() {
        return name;
    }

    public String district() {
        return district;
    }

    public double cellSize() {
        return cellSize;
    }

    public int rows() {
        return grid.length;
    }

    public int cols() {
        return grid[0].length;
    }

    public Cell cell(int r, int c) {
        return grid[r][c];
    }

    public boolean inBounds(int r, int c) {
        return r >= 0 && c >= 0 && r < rows() && c < cols();
    }

    public Map<Integer, String> owners() {
        return owners;
    }

    public List<Claim> claims() {
        return claims;
    }

    public String ownerName(int id) {
        return owners.getOrDefault(id, "Owner-" + id);
    }

    public Stream<Cell> cells() {
        return java.util.Arrays.stream(grid).flatMap(java.util.Arrays::stream);
    }

    /** Area of one cell in acres. */
    public double cellAcres() {
        return cellSize * cellSize / SQ_METRES_PER_ACRE;
    }

    /** Slope of a cell in percent: the steepest drop/rise to a 4-neighbour. */
    public double slopePercent(int r, int c) {
        double max = 0;
        double e = grid[r][c].elevation();
        int[] dr = {-1, 1, 0, 0};
        int[] dc = {0, 0, -1, 1};
        for (int k = 0; k < 4; k++) {
            int nr = r + dr[k];
            int nc = c + dc[k];
            if (inBounds(nr, nc)) {
                max = Math.max(max, Math.abs(grid[nr][nc].elevation() - e));
            }
        }
        return max / cellSize * 100.0;
    }

    public double[][] slopeGrid() {
        double[][] s = new double[rows()][cols()];
        for (int r = 0; r < rows(); r++) {
            for (int c = 0; c < cols(); c++) {
                s[r][c] = slopePercent(r, c);
            }
        }
        return s;
    }
}

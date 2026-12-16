package com.terraiq.data;

import com.terraiq.exception.InvalidMapException;
import com.terraiq.model.Cell;
import com.terraiq.model.Claim;
import com.terraiq.model.LandMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds a LandMap from rows read from the database, and rejects maps that are incomplete or inconsistent. */
public final class MapAssembler {
    private MapAssembler() {
    }

    public static LandMap assemble(String name, String district, double cellSize, List<Cell> cells,
                                   Map<Integer, String> owners, List<Claim> claims) {
        if (cellSize <= 0) {
            throw new InvalidMapException("cell_size must be positive");
        }
        if (cells.isEmpty()) {
            throw new InvalidMapException("The map has no cells");
        }
        int maxR = -1;
        int maxC = -1;
        for (Cell c : cells) {
            if (c.row() < 0 || c.col() < 0) {
                throw new InvalidMapException("Cell " + c.pos() + ": row and column must be 0 or more");
            }
            if (c.waterDist() < 0 || c.roadDist() < 0) {
                throw new InvalidMapException("Cell " + c.pos() + ": distances cannot be negative");
            }
            if (c.ownerId() < 0) {
                throw new InvalidMapException("Cell " + c.pos() + ": owner_id cannot be negative");
            }
            if (Double.isNaN(c.elevation()) || Double.isInfinite(c.elevation())) {
                throw new InvalidMapException("Cell " + c.pos() + ": elevation is not a valid number");
            }
            maxR = Math.max(maxR, c.row());
            maxC = Math.max(maxC, c.col());
        }
        int nr = maxR + 1;
        int nc = maxC + 1;
        Cell[][] grid = new Cell[nr][nc];
        for (Cell cell : cells) {
            if (grid[cell.row()][cell.col()] != null) {
                throw new InvalidMapException("Duplicate cell at " + cell.pos());
            }
            grid[cell.row()][cell.col()] = cell;
        }
        List<String> missing = new ArrayList<>();
        int missingCount = 0;
        for (int r = 0; r < nr; r++) {
            for (int c = 0; c < nc; c++) {
                if (grid[r][c] == null) {
                    missingCount++;
                    if (missing.size() < 5) {
                        missing.add("(r" + r + ",c" + c + ")");
                    }
                }
            }
        }
        if (missingCount > 0) {
            throw new InvalidMapException("The map is " + nr + " x " + nc + " but " + missingCount
                    + " cells are missing, for example " + String.join(", ", missing));
        }
        for (Claim cl : claims) {
            if (cl.r1() < 0 || cl.c1() < 0 || cl.r2() >= nr || cl.c2() >= nc) {
                throw new InvalidMapException("Claim " + cl.surveyNo() + " lies outside the " + nr + " x " + nc + " map");
            }
        }
        return new LandMap(name, district, cellSize, grid, owners, claims);
    }
}

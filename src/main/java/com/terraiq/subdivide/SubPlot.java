package com.terraiq.subdivide;

import com.terraiq.model.Cell;

import java.util.List;

/** One part of a subdivided parcel. */
public record SubPlot(String id, List<Cell> cells, double value, int floodCells, int accessCells) {

    public int area() {
        return cells.size();
    }

    public double avgValue() {
        return cells.isEmpty() ? 0 : value / cells.size();
    }
}

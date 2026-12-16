package com.terraiq.subdivide;

import com.terraiq.model.Cell;
import com.terraiq.model.Parcel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Orders the cells of a parcel so that cutting the list gives bands (strips) of land. */
final class CellOrder {
    private CellOrder() {
    }

    /** Horizontal bands: sorted by row, then column. */
    static List<Cell> byRows(Parcel p) {
        List<Cell> l = new ArrayList<>(p.cells());
        l.sort(Comparator.comparingInt(Cell::row).thenComparingInt(Cell::col));
        return l;
    }

    /** Vertical bands: sorted by column, then row. */
    static List<Cell> byCols(Parcel p) {
        List<Cell> l = new ArrayList<>(p.cells());
        l.sort(Comparator.comparingInt(Cell::col).thenComparingInt(Cell::row));
        return l;
    }

    /** Cut across the longer side of the bounding box. */
    static List<Cell> alongLongerSide(Parcel p) {
        int r1 = Integer.MAX_VALUE;
        int r2 = -1;
        int c1 = Integer.MAX_VALUE;
        int c2 = -1;
        for (Cell c : p.cells()) {
            r1 = Math.min(r1, c.row());
            r2 = Math.max(r2, c.row());
            c1 = Math.min(c1, c.col());
            c2 = Math.max(c2, c.col());
        }
        return (c2 - c1) >= (r2 - r1) ? byCols(p) : byRows(p);
    }

    /** Splits an ordered list into n groups with sizes that differ by at most one. */
    static List<List<Cell>> equalCounts(List<Cell> ordered, int n) {
        List<List<Cell>> groups = new ArrayList<>();
        int base = ordered.size() / n;
        int extra = ordered.size() % n;
        int pos = 0;
        for (int i = 0; i < n; i++) {
            int size = base + (i < extra ? 1 : 0);
            groups.add(new ArrayList<>(ordered.subList(pos, pos + size)));
            pos += size;
        }
        return groups;
    }
}

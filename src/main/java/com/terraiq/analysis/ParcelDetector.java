package com.terraiq.analysis;

import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.util.UnionFind;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Finds parcels: connected cells (4-neighbour) that have the same owner. Uses Union-Find. */
public final class ParcelDetector {

    public List<Parcel> detect(LandMap map) {
        int rows = map.rows();
        int cols = map.cols();
        UnionFind uf = new UnionFind(rows * cols);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int owner = map.cell(r, c).ownerId();
                if (owner <= 0) {
                    continue;
                }
                if (c + 1 < cols && map.cell(r, c + 1).ownerId() == owner) {
                    uf.union(r * cols + c, r * cols + c + 1);
                }
                if (r + 1 < rows && map.cell(r + 1, c).ownerId() == owner) {
                    uf.union(r * cols + c, (r + 1) * cols + c);
                }
            }
        }
        // group in row-major order, so parcel numbers follow the map from top-left
        Map<Integer, List<Cell>> groups = new LinkedHashMap<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Cell cell = map.cell(r, c);
                if (cell.ownerId() > 0) {
                    groups.computeIfAbsent(uf.find(r * cols + c), k -> new ArrayList<>()).add(cell);
                }
            }
        }
        List<Parcel> parcels = new ArrayList<>();
        int index = 1;
        for (List<Cell> cells : groups.values()) {
            int owner = cells.get(0).ownerId();
            parcels.add(new Parcel(index++, owner, map.ownerName(owner), List.copyOf(cells)));
        }
        return parcels;
    }
}

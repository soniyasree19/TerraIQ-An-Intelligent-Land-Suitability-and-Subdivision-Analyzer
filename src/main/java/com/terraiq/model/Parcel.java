package com.terraiq.model;

import java.util.List;

/** A connected group of cells that belong to the same owner. */
public record Parcel(int index, int ownerId, String ownerName, List<Cell> cells) {

    public String label() {
        return String.format("P-%02d", index);
    }

    public int area() {
        return cells.size();
    }
}

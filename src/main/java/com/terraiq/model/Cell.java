package com.terraiq.model;

/**
 * One square cell of the land grid.
 *
 * @param waterDist metres to the nearest water source
 * @param roadDist  metres to the nearest road (0 means the cell itself is road)
 * @param ownerId   0 means unowned / common land
 */
public record Cell(int row, int col, double elevation, SoilType soil, double waterDist,
                   double roadDist, Zone zone, int ownerId) {

    public boolean isRoad() {
        return roadDist == 0.0;
    }

    public String pos() {
        return "(r" + row + ",c" + col + ")";
    }
}

package com.terraiq.network;

import com.terraiq.model.Cell;

import java.util.List;

/**
 * The cheapest road network joining all sub-plot entrances and the existing road.
 *
 * @param entrances entrance cell of each sub-plot, in the order of the plots
 */
public record RoadPlan(List<Edge> edges, List<Cell> entrances, int newRoadCells, double totalCost,
                       boolean connected) {

    /** A road section. to == -1 means the existing main road. */
    public record Edge(int from, int to, double cost, List<Cell> cells) {
    }
}

package com.terraiq.network;

import com.terraiq.model.Cell;

import java.util.List;

public record PathResult(List<Cell> path, double cost) {
}

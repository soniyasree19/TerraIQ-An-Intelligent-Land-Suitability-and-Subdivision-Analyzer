package com.terraiq.report;

import com.terraiq.analysis.BuildableAreaFinder;
import com.terraiq.engine.MapAnalysis;
import com.terraiq.model.Cell;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;
import com.terraiq.network.RoadPlan;
import com.terraiq.subdivide.SubPlot;
import com.terraiq.subdivide.SubdivisionResult;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Draws maps as ASCII text. */
public final class ConsoleRenderer {
    private ConsoleRenderer() {
    }

    public static final List<String> LAYERS = List.of("owner", "elevation", "soil", "zone", "flood");

    public static String grid(LandMap map, Function<Cell, Character> symbol) {
        StringBuilder sb = new StringBuilder();
        sb.append("     ");
        for (int c = 0; c < map.cols(); c++) {
            sb.append(c % 10).append(' ');
        }
        sb.append('\n');
        for (int r = 0; r < map.rows(); r++) {
            sb.append(String.format("%3d  ", r));
            for (int c = 0; c < map.cols(); c++) {
                sb.append(symbol.apply(map.cell(r, c))).append(' ');
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private static char ownerChar(int id) {
        if (id <= 0) {
            return '.';
        }
        return id < 10 ? (char) ('0' + id) : (char) ('A' + (id - 10) % 26);
    }

    public static String layer(MapAnalysis a, String layer) {
        LandMap map = a.map();
        switch (layer.toLowerCase()) {
            case "owner": {
                java.util.Map<String, Character> letter = new java.util.HashMap<>();
                StringBuilder legend = new StringBuilder("Legend (each letter is one parcel):\n");
                char next = 'A';
                for (com.terraiq.model.Parcel p : a.parcels()) {
                    char ch = next <= 'Z' ? next++ : '?';
                    for (Cell cell : p.cells()) {
                        letter.put(cell.row() + "," + cell.col(), ch);
                    }
                    legend.append(String.format("  %c = %s  owner: %s, %d cells%n", ch, p.label(), p.ownerName(),
                            p.cells().size()));
                }
                legend.append("  = road     . unowned land\n");
                return grid(map, c -> c.isRoad() ? '=' : letter.getOrDefault(c.row() + "," + c.col(), '.'))
                        + legend;
            }
            case "elevation": {
                double min = map.cells().mapToDouble(Cell::elevation).min().orElse(0);
                double max = map.cells().mapToDouble(Cell::elevation).max().orElse(1);
                double range = Math.max(1e-9, max - min);
                return grid(map, c -> (char) ('0' + Math.min(9, (int) ((c.elevation() - min) / range * 10))))
                        + String.format("Legend: 0 = lowest (%.1f m) ... 9 = highest (%.1f m)%n", min, max);
            }
            case "soil": {
                Map<SoilType, Character> sym = Map.of(SoilType.LOAM, 'L', SoilType.CLAY, 'C', SoilType.SAND, 'S',
                        SoilType.BLACK, 'B', SoilType.RED, 'R');
                return grid(map, c -> sym.get(c.soil())) + "Legend: L loam, C clay, S sand, B black, R red\n";
            }
            case "zone": {
                Map<Zone, Character> sym = Map.of(Zone.AGRICULTURAL, 'a', Zone.RESIDENTIAL, 'r',
                        Zone.COMMERCIAL, 'c', Zone.INDUSTRIAL, 'i');
                return grid(map, c -> sym.get(c.zone()))
                        + "Legend: a agricultural, r residential, c commercial, i industrial\n";
            }
            case "flood":
                return grid(map, c -> c.isRoad() ? '=' : a.flood().isFlooded(c.row(), c.col()) ? '~'
                        : a.flood().isProne(c.row(), c.col()) ? '+' : '.')
                        + "Legend: . dry land, ~ flooded now, + low spot that is dry at this rainfall, = road\n";
            default:
                throw new IllegalArgumentException("Unknown layer '" + layer + "'. Use " + String.join(", ", LAYERS));
        }
    }

    /** The parcel is shown with '.', the largest buildable rectangle with '#', flooded cells with '~'. */
    public static String buildable(MapAnalysis a, Parcel parcel, BuildableAreaFinder.Result result) {
        Set<Cell> inParcel = new HashSet<>(parcel.cells());
        return grid(a.map(), c -> {
            if (!inParcel.contains(c)) {
                return ' ';
            }
            if (result.rect().isPresent()) {
                BuildableAreaFinder.Rect r = result.rect().get();
                if (c.row() >= r.r1() && c.row() <= r.r2() && c.col() >= r.c1() && c.col() <= r.c2()) {
                    return '#';
                }
            }
            return a.flood().isFlooded(c.row(), c.col()) ? '~' : '.';
        }) + "Legend: # largest buildable rectangle, . rest of the parcel, ~ flooded, blank = outside this parcel\n";
    }

    /** Sub-plots drawn as letters; new road cells as '='. */
    public static String subdivision(MapAnalysis a, SubdivisionResult result, RoadPlan roads) {
        Map<Cell, Character> plotOf = new HashMap<>();
        for (SubPlot p : result.plots()) {
            for (Cell c : p.cells()) {
                plotOf.put(c, p.id().charAt(0));
            }
        }
        Set<Cell> road = new HashSet<>();
        if (roads != null) {
            roads.edges().forEach(e -> road.addAll(e.cells()));
        }
        return grid(a.map(), c -> road.contains(c) && !c.isRoad() ? '=' : plotOf.getOrDefault(c, ' '))
                + "Legend: letters = sub-plots, blank = outside this parcel" + (roads != null ? ", = planned road" : "") + "\n";
    }

    public static String bar(double percent, int width) {
        int filled = (int) Math.round(Math.max(0, Math.min(100, percent)) / 100.0 * width);
        return "[" + "#".repeat(filled) + " ".repeat(width - filled) + "]";
    }
}

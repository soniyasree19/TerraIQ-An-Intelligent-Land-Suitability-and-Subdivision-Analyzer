package com.terraiq.report;

import com.terraiq.analysis.BuildableAreaFinder;
import com.terraiq.data.ListingData;
import com.terraiq.data.MapEntry;
import com.terraiq.data.QueryResult;
import com.terraiq.engine.MapAnalysis;
import com.terraiq.engine.PriceReport;
import com.terraiq.engine.ScoredParcel;
import com.terraiq.engine.TerraSession;
import com.terraiq.exception.InvalidMapException;
import com.terraiq.exception.OverlappingParcelException;
import com.terraiq.model.Claim;
import com.terraiq.model.Parcel;
import com.terraiq.model.ParcelStats;
import com.terraiq.network.PathResult;
import com.terraiq.network.RoadPlan;
import com.terraiq.registry.Overlap;
import com.terraiq.subdivide.SubPlot;
import com.terraiq.subdivide.SubdivisionResult;
import com.terraiq.usage.CropMatch;
import com.terraiq.usage.Finding;
import com.terraiq.usage.Score;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * The menu-driven console interface. It only reads from {@code in} and writes to {@code out}, so it can be run by
 * Spring Boot (CommandLineRunner), from a plain main method, or by a test with scripted input.
 */
public final class ConsoleMenu {
    private static final String LINE = "=".repeat(64);

    private final TerraSession session;
    private final BufferedReader in;
    private final PrintStream out;
    private final ReportGenerator reports;
    private long mapId = -1;
    private double rainMm;
    private boolean eof;

    public ConsoleMenu(TerraSession session, BufferedReader in, PrintStream out) {
        this.session = session;
        this.in = in;
        this.out = out;
        this.reports = new ReportGenerator(session.engine());
        this.rainMm = session.defaultRainMm();
    }

    public void run() {
        out.println(LINE);
        out.println("  TerraIQ: Land Suitability, Flood Risk and Subdivision Analyzer");
        out.println(LINE);
        if (!session.maps().isEmpty()) {
            mapId = session.maps().get(0).id();
        }
        while (!eof) {
            printMenu();
            String choice = ask("Choose an option");
            if (choice == null) {
                break;
            }
            try {
                if (!dispatch(choice.trim())) {
                    break;
                }
            } catch (InvalidMapException | OverlappingParcelException | IllegalArgumentException
                     | NoSuchElementException | UnsupportedOperationException e) {
                out.println("[ERROR] " + e.getMessage());
            }
        }
        out.println("Goodbye!");
    }

    private void printMenu() {
        String current = mapId < 0 ? "none" : session.mapEntry(mapId).name();
        out.println();
        out.println("===== TERRAIQ MAIN MENU  (map: " + current + ", rain: " + fmt(rainMm) + " mm) =====");
        out.println("   1. Load / select a map");
        out.println("   2. Show map (ASCII)");
        out.println("   3. Suitability analysis");
        out.println("   4. Crop suitability");
        out.println("   5. Flood simulation");
        out.println("   6. Largest buildable area");
        out.println("   7. Subdivide a plot");
        out.println("   8. Plan internal roads");
        out.println("   9. Price check");
        out.println("  10. Boundary overlap check");
        out.println("  11. Search by survey number");
        out.println("  12. Reports");
        out.println("  13. Undo last action");
        out.println("  14. SQL analysis (queries on the database)");
        out.println("   0. Exit");
    }

    private boolean dispatch(String choice) {
        switch (choice) {
            case "0":
                return false;
            case "1":
                loadOrSelect();
                break;
            case "2":
                showMap();
                break;
            case "3":
                suitability();
                break;
            case "4":
                crops();
                break;
            case "5":
                flood();
                break;
            case "6":
                buildable();
                break;
            case "7":
                subdivide();
                break;
            case "8":
                roads();
                break;
            case "9":
                priceCheck();
                break;
            case "10":
                boundaries();
                break;
            case "11":
                search();
                break;
            case "12":
                report();
                break;
            case "14":
                sqlAnalysis();
                break;
            case "13":
                undo();
                break;
            default:
                out.println("Please enter a number from 0 to 13.");
        }
        return true;
    }

    // ------------------------------------------------------------------ helpers

    private String ask(String prompt) {
        out.print(prompt + " > ");
        out.flush();
        try {
            String line = in.readLine();
            if (line == null) {
                eof = true;
            } else {
                out.println(); // keep scripted runs readable
            }
            return line;
        } catch (IOException e) {
            eof = true;
            return null;
        }
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.1f", v);
    }

    private MapAnalysis analysis() {
        if (mapId < 0) {
            throw new IllegalArgumentException("No map is selected. Use option 1 first.");
        }
        return session.analysis(mapId, rainMm);
    }

    private Parcel askParcel(MapAnalysis a) {
        out.println("Parcels: " + a.parcels().stream().map(Parcel::label).toList());
        String text = ask("Parcel (e.g. P-03 or 3)");
        if (text == null) {
            throw new IllegalArgumentException("No input");
        }
        return a.parcel(text).orElseThrow(() -> new IllegalArgumentException("No parcel '" + text.trim() + "'"));
    }

    // ------------------------------------------------------------------ 1. load / select

    private void loadOrSelect() {
        List<MapEntry> maps = session.maps();
        if (maps.isEmpty()) {
            throw new IllegalArgumentException("The database has no maps. Check that data.sql ran.");
        }
        out.println("Maps stored in the database:");
        for (int i = 0; i < maps.size(); i++) {
            MapEntry m = maps.get(i);
            out.printf("  %d. %s (%s)%s%n", i + 1, m.name(), m.district(), m.id() == mapId ? "  <- current" : "");
        }
        String text = ask("Number of the map to select");
        if (text == null || text.isBlank()) {
            return;
        }
        text = text.trim();
        if (!text.matches("\\d+")) {
            throw new IllegalArgumentException("Type a number from 1 to " + maps.size());
        }
        int n = Integer.parseInt(text);
        if (n < 1 || n > maps.size()) {
            throw new IllegalArgumentException("Choose a number from 1 to " + maps.size());
        }
        mapId = maps.get(n - 1).id();
        MapAnalysis a = analysis();
        long soilTop = a.map().cells().count();
        out.printf("[LOADED]   %d cells | %d parcels | elevation %.1fm to %.1fm | district %s%n", soilTop,
                a.parcels().size(), a.map().cells().mapToDouble(c -> c.elevation()).min().orElse(0),
                a.map().cells().mapToDouble(c -> c.elevation()).max().orElse(0), a.map().district());
        out.print(ConsoleRenderer.layer(a, "owner"));
    }

    // ------------------------------------------------------------------ 2. map

    private void showMap() {
        MapAnalysis a = analysis();
        String layer = ask("Layer (" + String.join(", ", ConsoleRenderer.LAYERS) + ") [owner]");
        out.print(ConsoleRenderer.layer(a, layer == null || layer.isBlank() ? "owner" : layer.trim()));
    }

    // ------------------------------------------------------------------ 3. suitability

    private void suitability() {
        MapAnalysis a = analysis();
        Parcel p = askParcel(a);
        ParcelStats s = a.statsOf(p);
        out.printf("%nParcel %s (Owner: %s, %d cells = %.2f acres)%n", p.label(), p.ownerName(), s.cells(), s.acres());
        out.printf("Soil %s | slope %.1f%% | road %.0fm | water %.0fm | flood %s%n", s.dominantSoil(), s.avgSlope(),
                s.minRoadDist(), s.minWaterDist(), s.floodRisk());
        out.println("SUITABILITY");
        List<Score> scores = session.engine().scores(a, p);
        Score best = scores.stream().max(Comparator.comparingInt(Score::total)).orElseThrow();
        for (Score sc : scores) {
            out.printf("  %-10s %3d / 100%s%n", sc.use(), sc.total(), sc == best ? "   <- best" : "");
            for (Finding f : sc.findings()) {
                out.println("      " + f.format());
            }
        }
    }

    // ------------------------------------------------------------------ 4. crops

    private void crops() {
        MapAnalysis a = analysis();
        Parcel p = askParcel(a);
        Double ph = askOptionalNumber("Soil pH (blank to skip)");
        Double rain = askOptionalNumber("Annual rainfall in mm (blank to skip)");
        List<CropMatch> matches = session.engine().crops(a, p, session.crops(), ph, rain);
        out.println("CROP SUITABILITY for " + p.label() + " (sample crop requirements, verify before use)");
        for (CropMatch m : matches) {
            out.printf("  %-13s %3d%%  %-11s%n", m.crop().name(), m.percent(), m.verdict());
        }
        CropMatch top = matches.get(0);
        out.println("[WHY] " + top.crop().name() + ": " + top.findings().stream().map(Finding::format)
                .reduce((x, y) -> x + "; " + y).orElse(""));
    }

    private Double askOptionalNumber(String prompt) {
        String t = ask(prompt);
        if (t == null || t.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(t.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + t.trim() + "' is not a number");
        }
    }

    // ------------------------------------------------------------------ 5. flood

    private void flood() {
        String t = ask("Rainfall in mm [" + fmt(rainMm) + "]");
        if (t != null && !t.isBlank()) {
            double mm;
            try {
                mm = Double.parseDouble(t.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("'" + t.trim() + "' is not a number");
            }
            if (mm < 0) {
                throw new IllegalArgumentException("Rainfall cannot be negative");
            }
            rainMm = mm;
        }
        MapAnalysis a = analysis();
        out.printf("[RAIN]     Simulated %s mm: %d low spots, %d cells flooded%n", fmt(rainMm), a.flood().pools().size(),
                a.flood().floodedCount());
        for (var pool : a.flood().pools()) {
            out.printf("           pool %d at %s: %d cells, filled %.0f%%, catchment %d cells, %d flooded%n",
                    pool.id(), pool.bounds(), pool.cells().size(), pool.fillFraction() * 100, pool.catchmentCells(),
                    pool.floodedCells());
        }
        out.println("Parcel flood risk:");
        for (Parcel p : a.parcels()) {
            ParcelStats s = a.statsOf(p);
            out.printf("  %s %-14s %-6s (%d of %d cells under water)%n", p.label(), p.ownerName(), s.floodRisk(),
                    s.floodedCells(), s.cells());
        }
        out.print(ConsoleRenderer.layer(a, "flood"));
    }

    // ------------------------------------------------------------------ 6. buildable

    private void buildable() {
        MapAnalysis a = analysis();
        Parcel p = askParcel(a);
        BuildableAreaFinder.Result r = session.engine().buildable(a, p);
        if (r.rect().isEmpty()) {
            out.println("[BUILDABLE] No flat, dry rectangle found in " + p.label() + ".");
        } else {
            out.printf("[BUILDABLE] Largest dry flat rectangle: %s (%.0f%% of the parcel), average slope %.1f%%%n",
                    r.rect().get().describe(), r.shareOfParcel(), r.avgSlopeInRect());
            out.printf("            %d of %d cells are individually buildable (slope up to %.0f%%, not flooded)%n",
                    r.buildableCells(), r.parcelCells(), com.terraiq.engine.TerraEngine.MAX_BUILDABLE_SLOPE);
        }
        out.print(ConsoleRenderer.buildable(a, p, r));
    }

    // ------------------------------------------------------------------ 7. subdivide

    private void subdivide() {
        MapAnalysis a = analysis();
        Parcel p = askParcel(a);
        String nText = ask("Number of plots (2-" + Math.min(26, p.area()) + ")");
        int n;
        try {
            n = Integer.parseInt(nText == null ? "" : nText.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Please enter a whole number");
        }
        List<SubdivisionResult> results = session.engine().subdivide(a, p, n);
        SubdivisionResult best = session.engine().fairest(results);
        out.println();
        out.printf("SUBDIVIDE %s into %d plots%n", p.label(), n);
        out.printf("%-14s %-12s %-13s %-9s %s%n", "Strategy", "Area spread", "Value spread", "Fairness", "Road access");
        for (SubdivisionResult r : results) {
            out.printf("%-14s %9.0f%%   %10.0f%%   %-9s %d of %d plots%s%n", r.strategy(), r.areaSpread(),
                    r.valueSpread(), r.fairness(), r.accessParts(), r.parts(), r == best ? "   <- fairest" : "");
        }
        out.println("[WHY]      " + best.strategy() + ": " + best.why());
        out.print(ConsoleRenderer.subdivision(a, best, null));
        String apply = ask("Apply a strategy? (name, 'best', or blank to skip)");
        if (apply != null && !apply.isBlank()) {
            SubdivisionResult chosen = apply.trim().equalsIgnoreCase("best") ? best
                    : results.stream().filter(r -> r.strategy().equalsIgnoreCase(apply.trim())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown strategy '" + apply.trim() + "'"));
            session.applySubdivision(mapId, p.label(), chosen);
            out.println("[APPLIED]  " + chosen.strategy() + " subdivision saved for " + p.label()
                    + ". Use option 13 to undo.");
        }
    }

    // ------------------------------------------------------------------ 8. roads

    private void roads() {
        MapAnalysis a = analysis();
        Parcel p = askParcel(a);
        Optional<SubdivisionResult> applied = session.appliedSubdivision(mapId, p.label());
        if (applied.isEmpty()) {
            throw new IllegalArgumentException("Parcel " + p.label() + " has no applied subdivision. Use option 7 first.");
        }
        SubdivisionResult sub = applied.get();
        RoadPlan plan = session.engine().roads(a, sub);
        out.printf("[ROADS]    Kruskal MST connects %d plots%s with %d new road cells (cost %.1f)%n", sub.parts(),
                " and the main road", plan.newRoadCells(), plan.totalCost());
        for (RoadPlan.Edge e : plan.edges()) {
            String from = "Plot " + sub.plots().get(e.from()).id();
            String to = e.to() < 0 ? "main road" : "plot " + sub.plots().get(e.to()).id();
            out.printf("           %s -> %s : %d cells, cost %.1f%n", from, to, e.cells().size(), e.cost());
        }
        if (!plan.connected()) {
            out.println("           (warning: some plots cannot be connected)");
        }
        out.print(ConsoleRenderer.subdivision(a, sub, plan));
        for (int i = 0; i < sub.plots().size(); i++) {
            SubPlot sp = sub.plots().get(i);
            Optional<PathResult> path = session.engine().accessPathFinder()
                    .toNearestRoad(a.map(), a.flood().floodedMask(), plan.entrances().get(i));
            path.ifPresent(pr -> out.printf("           Plot %s entrance %s: cheapest access to a road costs %.1f (%d cells)%n",
                    sp.id(), plan.entrances().get(sub.plots().indexOf(sp)).pos(), pr.cost(), pr.path().size()));
        }
    }

    // ------------------------------------------------------------------ 9. price check

    private void priceCheck() {
        List<ListingData> listings = session.listings();
        out.println("Listings: " + listings.stream().map(ListingData::surveyNo).toList());
        String survey = ask("Survey number");
        if (survey == null) {
            return;
        }
        ListingData l = listings.stream().filter(x -> x.surveyNo().equalsIgnoreCase(survey.trim())).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No listing '" + survey.trim() + "'"));
        PriceReport r = session.priceReport(l);
        out.printf("%nListing %s | %s | %s soil | %.1f acres%s%n", l.surveyNo(), l.district(), l.soil().pretty(),
                l.areaAcres(), r.mapName() == null ? "" : " | " + r.mapName() + " " + l.parcelLabel());
        out.printf("Asking: Rs %,.0f total = Rs %,.0f per acre%n", l.askingPrice(), l.pricePerAcre());
        switch (r.verdict().level()) {
            case INSUFFICIENT_DATA -> out.printf("[PRICE]    Only %d similar listings: not enough to judge.%n",
                    r.verdict().comparables());
            default -> out.printf("[PRICE]    %s: %+.0f%% vs the average of %d similar plots (Rs %,.0f/acre), Z = %.2f%n",
                    r.verdict().level(), r.verdict().percentDiff(), r.verdict().comparables(),
                    r.verdict().meanPerAcre(), r.verdict().zScore());
        }
        r.fairValue().ifPresentOrElse(fv -> out.printf(
                "[VALUE]    Best crop %s: net income Rs %,.0f/acre/year, income-based value Rs %,.0f/acre (8%% cap rate, assumption), payback %.0f years%n",
                fv.crop(), fv.netIncomePerAcre(), fv.fairValuePerAcre(), fv.paybackYears()),
                () -> out.println("[VALUE]    No profitable suitable crop found."));
        out.printf("[RISK]     %s (%d / 100)%n", r.risk().level(), r.risk().score());
        for (Finding f : r.risk().findings()) {
            out.println("           " + f.format());
        }
        if (r.history().size() >= 2) {
            out.printf("[HISTORY]  %d points, %+.0f%% since %s%n", r.history().size(), r.trendPercent(),
                    r.history().get(0).date());
        }
    }

    // ------------------------------------------------------------------ 10. boundaries

    private void boundaries() {
        MapAnalysis a = analysis();
        List<Overlap> overlaps = a.overlaps();
        if (overlaps.isEmpty()) {
            out.println("[OVERLAP]  No overlapping survey claims.");
        }
        for (Overlap o : overlaps) {
            out.printf("[OVERLAP]  %s (%s) and %s (%s) overlap on %d cells, rows %d-%d, cols %d-%d -> dispute flagged%n",
                    o.a().surveyNo(), o.a().owner(), o.b().surveyNo(), o.b().owner(), o.cells(), o.r1(), o.r2(),
                    o.c1(), o.c2());
        }
        String text = ask("Register a new claim? Format: survey,owner,r1,c1,r2,c2 (blank to skip)");
        if (text != null && !text.isBlank()) {
            String[] f = text.split(",");
            if (f.length != 6) {
                throw new IllegalArgumentException("Expected 6 comma-separated values");
            }
            try {
                Claim c = new Claim(f[0].trim(), f[1].trim(), Integer.parseInt(f[2].trim()),
                        Integer.parseInt(f[3].trim()), Integer.parseInt(f[4].trim()), Integer.parseInt(f[5].trim()));
                a.registry().register(c);
                out.println("[CLAIM]    Registered " + c.surveyNo() + " (not saved to the database).");
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Row and column values must be whole numbers");
            }
        }
    }

    // ------------------------------------------------------------------ 11. search

    private void search() {
        MapAnalysis a = analysis();
        out.println();
        out.println("Survey numbers in this map:");
        for (Claim c : a.registry().claims()) {
            out.printf("  %-7s %-16s rows %d-%d, cols %d-%d | %d cells%n", c.surveyNo(), c.owner(), c.r1(), c.r2(),
                    c.c1(), c.c2(), c.area());
        }
        String prefix = ask("Type a survey number or its first letters (e.g. S-2), or press Enter to go back");
        if (prefix == null || prefix.isBlank()) {
            return;
        }
        List<Claim> found = a.registry().search(prefix);
        if (found.isEmpty()) {
            out.println("[SEARCH]   No survey number starts with '" + prefix.trim() + "'. Choose one from the list above.");
        }
        for (Claim c : found) {
            out.printf("[SEARCH]   %s | %s | rows %d-%d, cols %d-%d | %d cells%n", c.surveyNo(), c.owner(), c.r1(),
                    c.r2(), c.c1(), c.c2(), c.area());
        }
    }

    // ------------------------------------------------------------------ 12. report

    private void report() {
        MapAnalysis a = analysis();
        ReportGenerator.Summary s = reports.summarize(a);
        out.println();
        out.printf("===== TerraIQ | Map: %s (%d x %d cells) | Parcels: %d =====%n", s.mapName(), s.rows(), s.cols(),
                s.parcels());
        out.printf("Total parcel area: %.1f acres | largest buildable rectangles: %.1f acres%n", s.totalAcres(),
                s.buildableAcres());
        out.printf("Flood risk: %s | low spots: %d | boundary disputes: %d%n", s.riskCounts(), s.pools(),
                s.overlaps());
        out.println("Soil: " + s.soilPercent().entrySet().stream()
                .map(e -> e.getKey().pretty() + " " + Math.round(e.getValue()) + "%")
                .reduce((x, y) -> x + ", " + y).orElse(""));
        out.println("Best use: " + s.bestUseCounts());
        out.printf("%n%-5s %-14s %5s %-6s %-6s %-9s %4s %4s %4s %4s%n", "Parcel", "Owner", "Cells", "Soil", "Flood",
                "Best use", "Farm", "Hous", "Sola", "Ware");
        for (ReportGenerator.Row r : s.parcelRows()) {
            out.printf("%-5s %-14s %5d %-6s %-6s %-9s %4d %4d %4d %4d%n", r.label(), r.owner(), r.cells(),
                    r.soil().pretty(), r.flood(), r.bestUse(), r.scores().get("Farming"), r.scores().get("Housing"),
                    r.scores().get("Solar"), r.scores().get("Warehouse"));
        }
        for (Map.Entry<String, List<ScoredParcel>> e : reports.topPerUse(a, 3).entrySet()) {
            out.println("[TOP 3]    " + e.getKey() + ": " + e.getValue().stream()
                    .map(sp -> sp.parcel().label() + " (" + sp.score().total() + ")")
                    .reduce((x, y) -> x + ", " + y).orElse("-"));
        }
    }

    // ------------------------------------------------------------------ 14. SQL analysis

    private void sqlAnalysis() {
        List<String> titles = session.store().analyticsTitles();
        if (titles.isEmpty()) {
            out.println("[SQL]      Not available: there is no SQL database in this run.");
            return;
        }
        out.println("SQL analysis queries:");
        for (int i = 0; i < titles.size(); i++) {
            out.printf("  %2d. %s%n", i + 1, titles.get(i));
        }
        String text = ask("Query number (Enter to go back)");
        if (text == null || text.isBlank()) {
            return;
        }
        if (!text.trim().matches("\\d+")) {
            throw new IllegalArgumentException("Type a number from 1 to " + titles.size());
        }
        int n = Integer.parseInt(text.trim());
        if (n < 1 || n > titles.size()) {
            throw new IllegalArgumentException("Choose a number from 1 to " + titles.size());
        }
        QueryResult r = session.store().runAnalytics(n - 1);
        out.println();
        out.println("[SQL]      " + r.title());
        out.println(r.sql());
        out.println();
        printTable(r);
    }

    private void printTable(QueryResult r) {
        int cols = r.columns().size();
        int[] width = new int[cols];
        for (int c = 0; c < cols; c++) {
            width[c] = r.columns().get(c).length();
            for (List<String> row : r.rows()) {
                width[c] = Math.max(width[c], row.get(c).length());
            }
        }
        StringBuilder head = new StringBuilder();
        StringBuilder line = new StringBuilder();
        for (int c = 0; c < cols; c++) {
            head.append(String.format("%-" + width[c] + "s  ", r.columns().get(c)));
            line.append("-".repeat(width[c])).append("  ");
        }
        out.println(head.toString().stripTrailing());
        out.println(line.toString().stripTrailing());
        for (List<String> row : r.rows()) {
            StringBuilder sb = new StringBuilder();
            for (int c = 0; c < cols; c++) {
                sb.append(String.format("%-" + width[c] + "s  ", row.get(c)));
            }
            out.println(sb.toString().stripTrailing());
        }
        out.println("(" + r.rows().size() + " rows)");
    }

    // ------------------------------------------------------------------ 13. undo

    private void undo() {
        Optional<String> what = session.undo();
        out.println(what.map(w -> "[UNDO]     Reverted: " + w).orElse("[UNDO]     Nothing to undo."));
    }

}

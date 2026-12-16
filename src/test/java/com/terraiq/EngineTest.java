package com.terraiq;

import com.terraiq.engine.MapAnalysis;
import com.terraiq.engine.TerraEngine;
import com.terraiq.engine.TerraSession;
import com.terraiq.model.Claim;
import com.terraiq.model.Parcel;
import com.terraiq.model.RiskLevel;
import com.terraiq.price.PriceAnalyzer;
import com.terraiq.price.PriceVerdict;
import com.terraiq.price.RiskResult;
import com.terraiq.price.RiskScorer;
import com.terraiq.registry.Overlap;
import com.terraiq.registry.OverlapDetector;
import com.terraiq.registry.SurveyTrie;
import com.terraiq.report.ConsoleMenu;
import com.terraiq.subdivide.Fairness;
import com.terraiq.subdivide.SubdivisionResult;
import com.terraiq.usage.ScoringConfig;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngineTest {

    private static TerraSession session() {
        return new TerraSession(MemoryLandStore.withSamples(), new TerraEngine(ScoringConfig.defaults()), 100);
    }

    // ------------------------------------------------------------ registry

    @Test
    void overlappingClaimsAreFoundWithCellCount() {
        List<Claim> claims = List.of(new Claim("A", "x", 0, 0, 3, 3), new Claim("B", "y", 2, 2, 5, 5),
                new Claim("C", "z", 8, 8, 9, 9));
        List<Overlap> o = new OverlapDetector().detect(claims);
        assertEquals(1, o.size());
        assertEquals(4, o.get(0).cells()); // rows 2-3 x cols 2-3
    }

    @Test
    void touchingButNotOverlappingClaimsAreIgnored() {
        List<Claim> claims = List.of(new Claim("A", "x", 0, 0, 1, 1), new Claim("B", "y", 2, 0, 3, 1));
        assertEquals(0, new OverlapDetector().detect(claims).size());
    }

    @Test
    void greenfieldSampleHasTheTwoKnownDisputes() {
        TerraSession s = session();
        MapAnalysis a = s.analysis(s.maps().get(0).id());
        assertEquals(2, a.overlaps().size());
        assertTrue(a.overlaps().stream().allMatch(o -> o.cells() == 10));
    }

    @Test
    void trieFindsSurveyNumbersByPrefix() {
        SurveyTrie t = new SurveyTrie();
        t.insert(new Claim("S-101", "a", 0, 0, 0, 0));
        t.insert(new Claim("S-102", "b", 0, 0, 0, 0));
        t.insert(new Claim("K-203", "c", 0, 0, 0, 0));
        assertEquals(2, t.startsWith("S-10").size());
        assertEquals(1, t.startsWith("K").size());
        assertEquals(0, t.startsWith("Z").size());
    }

    // ------------------------------------------------------------ subdivision

    @Test
    void everySubdivisionCoversEachCellOnceAndHasTheRequestedParts() {
        TerraSession s = session();
        MapAnalysis a = s.analysis(s.maps().get(0).id());
        Parcel p = a.parcels().stream().max((x, y) -> Integer.compare(x.area(), y.area())).orElseThrow();
        List<SubdivisionResult> results = s.engine().subdivide(a, p, 3);
        assertEquals(3, results.size());
        for (SubdivisionResult r : results) {
            assertEquals(3, r.parts());
            int total = r.plots().stream().mapToInt(x -> x.area()).sum();
            assertEquals(p.area(), total);
            assertTrue(r.plots().stream().allMatch(x -> x.area() > 0));
        }
    }

    @Test
    void valueEqualIsFairerThanAreaEqualOnUnevenLand() {
        TerraSession s = session();
        MapAnalysis a = s.analysis(s.maps().get(0).id());
        Parcel p = a.parcel("P-04").orElseThrow();
        List<SubdivisionResult> results = s.engine().subdivide(a, p, 3);
        SubdivisionResult best = s.engine().fairest(results);
        double worst = results.stream().mapToDouble(SubdivisionResult::valueSpread).max().orElse(0);
        assertTrue(best.valueSpread() <= worst);
        assertTrue(best.valueSpread() < 10.0);
        assertEquals(Fairness.HIGH, best.fairness());
    }

    @Test
    void fairnessThresholds() {
        assertEquals(Fairness.HIGH, Fairness.fromValueSpread(10));
        assertEquals(Fairness.MEDIUM, Fairness.fromValueSpread(25));
        assertEquals(Fairness.LOW, Fairness.fromValueSpread(25.1));
    }

    @Test
    void applyThenUndoRestoresTheState() {
        TerraSession s = session();
        long id = s.maps().get(0).id();
        MapAnalysis a = s.analysis(id);
        Parcel p = a.parcel("P-04").orElseThrow();
        SubdivisionResult best = s.engine().fairest(s.engine().subdivide(a, p, 3));
        assertTrue(s.appliedFor(id).isEmpty());
        s.applySubdivision(id, "P-04", best);
        assertTrue(s.appliedSubdivision(id, "P-04").isPresent());
        assertTrue(s.undo().isPresent());
        assertTrue(s.appliedSubdivision(id, "P-04").isEmpty());
        assertTrue(s.undo().isEmpty());
    }

    @Test
    void mergeCanBeUndone() {
        TerraSession s = session();
        long id = s.maps().get(0).id();
        MapAnalysis a = s.analysis(id);
        Parcel p = a.parcel("P-04").orElseThrow();
        s.applySubdivision(id, "P-04", s.engine().fairest(s.engine().subdivide(a, p, 2)));
        assertTrue(s.mergeSubdivision(id, "P-04"));
        assertFalse(s.mergeSubdivision(id, "P-04"));
        assertTrue(s.appliedSubdivision(id, "P-04").isEmpty());
        s.undo(); // undo the merge
        assertTrue(s.appliedSubdivision(id, "P-04").isPresent());
    }

    @Test
    void roadPlanConnectsAllSubPlots() {
        TerraSession s = session();
        MapAnalysis a = s.analysis(s.maps().get(0).id());
        Parcel p = a.parcel("P-04").orElseThrow();
        SubdivisionResult r = s.engine().fairest(s.engine().subdivide(a, p, 3));
        var plan = s.engine().roads(a, r);
        assertNotNull(plan);
        assertTrue(plan.edges().size() >= 1);
        assertTrue(plan.totalCost() > 0);
    }

    // ------------------------------------------------------------ price + risk

    @Test
    void zScoreIsCalculatedByHand() {
        // comparables 100, 110, 90, 100, 100 -> mean 100, population sd = sqrt(200/5) = sqrt(40) = 6.32 (1.58 z at +10)
        List<Double> comps = List.of(100.0, 110.0, 90.0, 100.0, 100.0);
        PriceVerdict v = new PriceAnalyzer().analyze(110, comps);
        assertEquals(100.0, v.meanPerAcre(), 1e-9);
        assertEquals(Math.sqrt(40), v.stdDev(), 1e-9);
        assertEquals(10 / Math.sqrt(40), v.zScore(), 1e-9);
        assertEquals(PriceVerdict.Level.HIGH, v.level());
        assertEquals(10.0, v.percentDiff(), 1e-9);
        assertEquals(PriceVerdict.Level.FAIR, new PriceAnalyzer().analyze(102, comps).level());
        assertEquals(PriceVerdict.Level.LOW, new PriceAnalyzer().analyze(80, comps).level());
    }

    @Test
    void tooFewComparablesGivesNoVerdict() {
        PriceVerdict v = new PriceAnalyzer().analyze(100, List.of(90.0, 95.0));
        assertEquals(PriceVerdict.Level.INSUFFICIENT_DATA, v.level());
    }

    @Test
    void riskLevelsFollowTheScore() {
        RiskScorer scorer = new RiskScorer();
        RiskResult safe = scorer.score(new RiskScorer.Input(RiskLevel.LOW, 0, PriceVerdict.Level.FAIR, false, 50.0));
        assertTrue(safe instanceof RiskResult.Low);
        assertEquals(0, safe.score());
        RiskResult bad = scorer.score(new RiskScorer.Input(RiskLevel.HIGH, 3, PriceVerdict.Level.HIGH, true, 500.0));
        assertTrue(bad instanceof RiskResult.High);
        assertEquals(100, bad.score()); // 30 flood + 30 documents + 20 price + 25 dispute + 15 water, capped at 100
    }

    // ------------------------------------------------------------ session + console

    @Test
    void suitabilityScoresStayInRangeAndAreExplained() {
        TerraSession s = session();
        MapAnalysis a = s.analysis(s.maps().get(0).id());
        for (var e : s.engine().scoreAll(a).entrySet()) {
            for (var score : e.getValue()) {
                assertTrue(score.total() >= 0 && score.total() <= 100);
                assertFalse(score.findings().isEmpty());
            }
        }
    }

    @Test
    void consoleMenuRunsAScriptedSession() {
        TerraSession s = session();
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buf);
        String script = "2\n3\n5\n13\n0\n";
        new ConsoleMenu(s, new BufferedReader(new StringReader(script)), out).run();
        String text = buf.toString();
        assertTrue(text.contains("TerraIQ"));
        assertTrue(text.contains("Goodbye!"));
    }

    @Test
    void consoleMenuSurvivesEndOfInput() {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        new ConsoleMenu(session(), new BufferedReader(new StringReader("")), new PrintStream(buf)).run();
        assertTrue(buf.toString().contains("Goodbye!"));
    }

    private static String run(TerraSession s, String script) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        new ConsoleMenu(s, new BufferedReader(new StringReader(script)), new PrintStream(buf)).run();
        return buf.toString();
    }

    @Test
    void consoleSelectsAnotherMap() {
        String text = run(session(), "1\n2\n0\n");
        assertTrue(text.contains("Maps stored in the database"));
        assertTrue(text.contains("Kavali Farms"));
        assertTrue(text.contains("[LOADED]"));
        assertTrue(run(session(), "1\n9\n0\n").contains("[ERROR] Choose a number from 1 to 3"));
        assertTrue(run(session(), "1\nabc\n0\n").contains("[ERROR] Type a number"));
    }

    @Test
    void consoleSurveySearchListsTheSurveyNumbersFirst() {
        String text = run(session(), "11\nS-10\n0\n");
        assertTrue(text.contains("Survey numbers in this map"));
        assertTrue(text.contains("S-101"));
        assertTrue(text.contains("[SEARCH]   S-102"));
    }

    @Test
    void sqlAnalysisSaysItIsUnavailableWithoutADatabase() {
        assertTrue(run(session(), "14\n0\n").contains("Not available"));
    }

    @Test
    void reportMenuPrintsTheParcelTable() {
        String text = run(session(), "12\n0\n");
        assertTrue(text.contains("P-01"));
        assertTrue(text.contains("[TOP 3]"));
    }
}

package com.terraiq;

import com.terraiq.analysis.BuildableAreaFinder;
import com.terraiq.analysis.FloodResult;
import com.terraiq.analysis.FloodSimulator;
import com.terraiq.analysis.ParcelDetector;
import com.terraiq.analysis.PrefixSum2D;
import com.terraiq.model.LandMap;
import com.terraiq.model.Parcel;
import com.terraiq.model.SoilType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalysisTest {

    // ---------------------------------------------------------------- parcels

    @Test
    void sameOwnerInTwoSeparateAreasGivesTwoParcels() {
        int[][] owners = {{1, 1, 0, 1}, {1, 1, 0, 1}, {0, 0, 0, 2}, {2, 2, 2, 2}};
        LandMap map = TestMaps.build(TestMaps.flat(4, 4, 10), (r, c) -> owners[r][c], (r, c) -> SoilType.LOAM,
                (r, c) -> 50);
        List<Parcel> parcels = new ParcelDetector().detect(map);
        assertEquals(3, parcels.size());
        assertEquals("P-01", parcels.get(0).label());
        assertEquals(4, parcels.get(0).area());
        assertEquals(2, parcels.get(1).area());
        assertEquals(1, parcels.get(1).ownerId());
        assertEquals(5, parcels.get(2).area());
        assertEquals(2, parcels.get(2).ownerId());
    }

    @Test
    void diagonalCellsAreNotConnected() {
        int[][] owners = {{1, 0}, {0, 1}};
        LandMap map = TestMaps.build(TestMaps.flat(2, 2, 10), (r, c) -> owners[r][c], (r, c) -> SoilType.LOAM,
                (r, c) -> 50);
        assertEquals(2, new ParcelDetector().detect(map).size());
    }

    // ---------------------------------------------------------------- flood

    private static double[][] bowl() {
        double[][] e = TestMaps.flat(5, 5, 10);
        e[2][2] = 5;
        return e;
    }

    @Test
    void closedBowlHoldsWaterUpToItsRim() {
        LandMap map = TestMaps.withElevation(bowl());
        FloodResult r = new FloodSimulator().simulate(map, 100);
        assertEquals(1, r.pools().size());
        FloodResult.Pool pool = r.pools().get(0);
        assertEquals(1, pool.cells().size());
        assertEquals(10.0, pool.spillLevel(), 1e-9);
        assertEquals(5.0, pool.maxDepth(), 1e-9);
        assertEquals(5000.0, pool.capacity(), 1e-6);   // 5 m of water over one cell = 5000 mm
        assertEquals(5, pool.catchmentCells());        // the bowl and its 4 neighbours drain into it
        assertEquals(250.0, pool.volume(), 1e-6);      // 100 mm x 0.5 (loam runoff) x 5 cells
        assertEquals(0.05, pool.fillFraction(), 1e-9);
        assertEquals(5.25, pool.waterline(), 1e-9);
        assertTrue(r.isFlooded(2, 2));
        assertEquals(1, r.floodedCount());
    }

    @Test
    void heavyRainFillsTheBowlToTheRim() {
        FloodResult r = new FloodSimulator().simulate(TestMaps.withElevation(bowl()), 100000);
        assertEquals(1.0, r.pools().get(0).fillFraction(), 1e-9);
        assertEquals(10.0, r.pools().get(0).waterline(), 1e-9);
        assertEquals(1, r.floodedCount()); // only cells below the rim are under water
    }

    @Test
    void noRainMeansNoFloodButTheLowSpotIsStillKnown() {
        FloodResult r = new FloodSimulator().simulate(TestMaps.withElevation(bowl()), 0);
        assertEquals(0, r.floodedCount());
        assertEquals(1, r.proneCount());
    }

    @Test
    void waterThatCanLeaveTheMapDoesNotPool() {
        double[][] e = TestMaps.flat(3, 3, 10);
        e[1][1] = 5;
        e[2][1] = 5; // a channel to the border
        FloodResult r = new FloodSimulator().simulate(TestMaps.withElevation(e), 500);
        assertEquals(0, r.pools().size());
        assertEquals(0, r.floodedCount());
    }

    @Test
    void flatLandHasNoPools() {
        FloodResult r = new FloodSimulator().simulate(TestMaps.withElevation(TestMaps.flat(6, 6, 3)), 200);
        assertEquals(0, r.pools().size());
        assertEquals(0, r.proneCount());
    }

    @Test
    void riskLevelsFollowTheFloodedShare() {
        assertEquals(com.terraiq.model.RiskLevel.LOW, FloodResult.riskOf(0.0));
        assertEquals(com.terraiq.model.RiskLevel.MEDIUM, FloodResult.riskOf(0.05));
        assertEquals(com.terraiq.model.RiskLevel.HIGH, FloodResult.riskOf(0.15));
    }

    // ---------------------------------------------------------------- prefix sums

    @Test
    void prefixSumsGiveRegionSumsAndAverages() {
        PrefixSum2D p = new PrefixSum2D(new double[][]{{1, 2, 3}, {4, 5, 6}, {7, 8, 9}});
        assertEquals(45.0, p.sum(0, 0, 2, 2), 1e-9);
        assertEquals(28.0, p.sum(1, 1, 2, 2), 1e-9);
        assertEquals(3.0, p.average(0, 0, 1, 1), 1e-9);
        assertEquals(8.0, p.sum(2, 1, 2, 1), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> p.sum(0, 0, 3, 3));
    }

    // ---------------------------------------------------------------- largest rectangle

    private static boolean[][] mask(String... rows) {
        boolean[][] m = new boolean[rows.length][rows[0].length()];
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[0].length(); c++) {
                m[r][c] = rows[r].charAt(c) == '1';
            }
        }
        return m;
    }

    @Test
    void largestRectangleOfAMixedMask() {
        Optional<BuildableAreaFinder.Rect> r = new BuildableAreaFinder()
                .largestRectangle(mask("1101", "1111", "1110"));
        assertTrue(r.isPresent());
        assertEquals(6, r.get().area()); // 3 x 2 or 2 x 3, both are valid
    }

    @Test
    void largestRectangleWhenEverythingIsFree() {
        BuildableAreaFinder.Rect r = new BuildableAreaFinder()
                .largestRectangle(mask("1111", "1111", "1111")).orElseThrow();
        assertEquals(new BuildableAreaFinder.Rect(0, 0, 2, 3), r);
        assertEquals(12, r.area());
    }

    @Test
    void largestRectangleHasAUniqueBestShape() {
        BuildableAreaFinder.Rect r = new BuildableAreaFinder()
                .largestRectangle(mask("00000", "01110", "01110", "01110", "00010")).orElseThrow();
        assertEquals(9, r.area());
        assertEquals(1, r.r1());
        assertEquals(3, r.r2());
        assertEquals(1, r.c1());
        assertEquals(3, r.c2());
    }

    @Test
    void noFreeCellsMeansNoRectangle() {
        assertTrue(new BuildableAreaFinder().largestRectangle(mask("000", "000")).isEmpty());
    }

    @Test
    void buildableAreaSkipsFloodedAndSteepCells() {
        double[][] e = TestMaps.flat(5, 5, 10);
        e[2][2] = 5; // bowl in the middle, flooded at 100000 mm rain
        LandMap map = TestMaps.withElevation(e);
        FloodResult flood = new FloodSimulator().simulate(map, 100000);
        Parcel parcel = new ParcelDetector().detect(map).get(0);
        BuildableAreaFinder.Result res = new BuildableAreaFinder().analyze(map, flood, parcel, map.slopeGrid(), 5.0);
        // the bowl cell is flooded, and its four neighbours are steep (5 m drop over 10 m = 50 %)
        assertTrue(!res.mask()[2][2]);
        assertTrue(!res.mask()[1][2]);
        assertTrue(res.rectCells() > 0);
        assertTrue(res.buildableCells() < 25);
    }
}

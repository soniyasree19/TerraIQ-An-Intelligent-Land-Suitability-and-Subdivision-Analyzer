package com.terraiq;

import com.terraiq.data.MapAssembler;
import com.terraiq.exception.InvalidMapException;
import com.terraiq.model.Cell;
import com.terraiq.model.Claim;
import com.terraiq.model.LandMap;
import com.terraiq.model.SoilType;
import com.terraiq.model.Zone;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapAssemblerTest {

    private static Cell cell(int r, int c) {
        return new Cell(r, c, 10, SoilType.LOAM, 5, 0, Zone.AGRICULTURAL, 1);
    }

    private static List<Cell> cells(int rows, int cols) {
        List<Cell> list = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                list.add(cell(r, c));
            }
        }
        return list;
    }

    @Test
    void buildsAGridWithOwnersAndClaims() {
        LandMap m = MapAssembler.assemble("Demo", "Nellore", 25, cells(2, 3), Map.of(1, "R. Kumar"),
                List.of(new Claim("S-1", "R. Kumar", 0, 0, 1, 2)));
        assertEquals("Demo", m.name());
        assertEquals("Nellore", m.district());
        assertEquals(25.0, m.cellSize(), 1e-9);
        assertEquals(2, m.rows());
        assertEquals(3, m.cols());
        assertEquals("R. Kumar", m.ownerName(1));
        assertEquals("Owner-7", m.ownerName(7));
        assertEquals(1, m.claims().size());
    }

    @Test
    void rejectsMissingCells() {
        List<Cell> list = cells(2, 2);
        list.remove(3);
        list.remove(0);
        InvalidMapException e = assertThrows(InvalidMapException.class,
                () -> MapAssembler.assemble("x", "y", 10, list, Map.of(), List.of()));
        assertTrue(e.getMessage().contains("2 cells are missing"));
    }

    @Test
    void rejectsDuplicateCells() {
        List<Cell> list = cells(1, 2);
        list.add(cell(0, 0));
        assertThrows(InvalidMapException.class, () -> MapAssembler.assemble("x", "y", 10, list, Map.of(), List.of()));
    }

    @Test
    void rejectsNegativeDistancesOwnersAndBadNumbers() {
        assertThrows(InvalidMapException.class, () -> MapAssembler.assemble("x", "y", 10,
                List.of(new Cell(0, 0, 1, SoilType.SAND, -5, 0, Zone.AGRICULTURAL, 0)), Map.of(), List.of()));
        assertThrows(InvalidMapException.class, () -> MapAssembler.assemble("x", "y", 10,
                List.of(new Cell(0, 0, 1, SoilType.SAND, 5, 0, Zone.AGRICULTURAL, -1)), Map.of(), List.of()));
        assertThrows(InvalidMapException.class, () -> MapAssembler.assemble("x", "y", 10,
                List.of(new Cell(0, 0, Double.NaN, SoilType.SAND, 5, 0, Zone.AGRICULTURAL, 0)), Map.of(), List.of()));
    }

    @Test
    void rejectsEmptyMapAndBadCellSize() {
        assertThrows(InvalidMapException.class, () -> MapAssembler.assemble("x", "y", 10, List.of(), Map.of(), List.of()));
        assertThrows(InvalidMapException.class,
                () -> MapAssembler.assemble("x", "y", 0, cells(1, 1), Map.of(), List.of()));
    }

    @Test
    void rejectsClaimOutsideTheMap() {
        assertThrows(InvalidMapException.class, () -> MapAssembler.assemble("x", "y", 10, cells(2, 2), Map.of(),
                List.of(new Claim("S-1", "A", 0, 0, 5, 5))));
    }
}

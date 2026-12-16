package com.terraiq;

import com.terraiq.data.QueryScript;
import com.terraiq.model.LandMap;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the SQL files themselves: data.sql (sample data) and queries.sql (analysis queries). */
class SqlDataTest {

    private static String resource(String name) throws Exception {
        try (InputStream in = SqlDataTest.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void dataSqlHasTheExpectedRowCounts() {
        Map<String, List<Map<String, String>>> t = SqlSeed.load();
        assertEquals(3, t.get("land_map").size());
        assertEquals(1925, t.get("land_cell").size());
        assertEquals(19, t.get("land_claim").size());
        assertEquals(10, t.get("crop").size());
        assertEquals(33, t.get("listing").size());
        assertEquals(165, t.get("price_history").size());
    }

    @Test
    void everyMapInTheDatabaseIsCompleteAndValid() {
        MemoryLandStore store = MemoryLandStore.withSamples();
        for (var entry : store.maps()) {
            LandMap m = store.loadMap(entry.id());
            assertEquals(entry.name(), m.name());
            assertEquals((long) m.rows() * m.cols(), m.cells().count());
        }
        assertEquals(20, store.loadMap(1).rows());
        assertEquals(20, store.loadMap(1).cols());
    }

    @Test
    void listingsKeepTheirNullsAndLinks() {
        MemoryLandStore store = MemoryLandStore.withSamples();
        assertEquals(33, store.listings().size());
        var linked = store.listings().stream().filter(l -> l.linked()).count();
        assertTrue(linked > 0);
        assertTrue(store.listings().stream().anyMatch(l -> !l.linked()));
        assertTrue(store.history(1).size() > 0);
    }

    @Test
    void queriesSqlIsReadAsElevenNumberedQueries() throws Exception {
        List<QueryScript.Query> q = QueryScript.parse(resource("/queries.sql"));
        assertEquals(11, q.size());
        for (int i = 0; i < q.size(); i++) {
            assertEquals(i + 1, q.get(i).number());
            assertFalse(q.get(i).title().isBlank());
            assertTrue(q.get(i).sql().startsWith("SELECT"));
            assertFalse(q.get(i).sql().endsWith(";"));
        }
        assertTrue(q.get(4).sql().contains("N-B1"));
    }

    @Test
    void queryScriptIgnoresCommentsAndHandlesMultiLineQueries() {
        String script = "-- some comment; with a semicolon\n-- Q1: First\nSELECT 1\nFROM t;\n\n-- Q2: Second\nSELECT 2;\n";
        List<QueryScript.Query> q = QueryScript.parse(script);
        assertEquals(2, q.size());
        assertEquals("SELECT 1\nFROM t", q.get(0).sql());
        assertEquals("Second", q.get(1).title());
    }

    @Test
    void schemaSqlHasAllSevenTables() throws Exception {
        String s = resource("/schema.sql");
        for (String table : List.of("land_map", "land_owner", "land_claim", "land_cell", "crop", "listing",
                "price_history")) {
            assertTrue(s.contains("CREATE TABLE IF NOT EXISTS " + table + " "));
        }
    }
}

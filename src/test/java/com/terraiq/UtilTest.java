package com.terraiq;

import com.terraiq.util.TopK;
import com.terraiq.util.UndoManager;
import com.terraiq.util.UnionFind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilTest {

    @Test
    void unionFindMergesAndCountsComponents() {
        UnionFind uf = new UnionFind(6);
        assertEquals(6, uf.components());
        assertTrue(uf.union(0, 1));
        assertTrue(uf.union(1, 2));
        assertFalse(uf.union(0, 2)); // already together
        assertTrue(uf.connected(0, 2));
        assertFalse(uf.connected(0, 5));
        assertEquals(4, uf.components());
    }

    @Test
    void topKKeepsTheBestInOrder() {
        TopK<Integer> top = new TopK<Integer>(3, Comparator.<Integer>naturalOrder());
        List<Integer> numbers = new ArrayList<>(List.of(5, 1, 9, 3, 7, 2, 10, 4, 8, 6));
        Collections.shuffle(numbers, new java.util.Random(1));
        numbers.forEach(top::add);
        assertEquals(List.of(10, 9, 8), top.result());
    }

    @Test
    void topKWithFewerItemsThanK() {
        TopK<Integer> top = new TopK<Integer>(5, Comparator.<Integer>naturalOrder());
        top.add(2);
        top.add(7);
        assertEquals(List.of(7, 2), top.result());
    }

    @Test
    void undoRunsLastActionFirst() {
        UndoManager undo = new UndoManager();
        List<String> log = new ArrayList<>();
        undo.push("first", () -> log.add("first"));
        undo.push("second", () -> log.add("second"));
        assertEquals("second", undo.undo().orElse(""));
        assertEquals("first", undo.undo().orElse(""));
        assertTrue(undo.undo().isEmpty());
        assertEquals(List.of("second", "first"), log);
    }
}

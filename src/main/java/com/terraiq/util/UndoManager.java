package com.terraiq.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/** Stack of undo actions (last in, first out). */
public final class UndoManager {
    private record Entry(String description, Runnable undo) {
    }

    private final Deque<Entry> stack = new ArrayDeque<>();

    public void push(String description, Runnable undo) {
        stack.push(new Entry(description, undo));
    }

    /** Runs the latest undo action; returns its description, or empty if nothing to undo. */
    public Optional<String> undo() {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        Entry e = stack.pop();
        e.undo().run();
        return Optional.of(e.description());
    }

    public int size() {
        return stack.size();
    }

    public Optional<String> peek() {
        return stack.isEmpty() ? Optional.empty() : Optional.of(stack.peek().description());
    }
}

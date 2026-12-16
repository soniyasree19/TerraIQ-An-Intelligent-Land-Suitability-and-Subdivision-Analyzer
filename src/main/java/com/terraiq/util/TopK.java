package com.terraiq.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** Keeps the K best items using a min-heap of size K (O(n log k)). */
public final class TopK<T> {
    private final int k;
    private final Comparator<T> order;
    private final PriorityQueue<T> heap;

    /** @param order larger means better */
    public TopK(int k, Comparator<T> order) {
        this.k = k;
        this.order = order;
        this.heap = new PriorityQueue<>(Math.max(1, k), order);
    }

    public void add(T item) {
        if (k <= 0) {
            return;
        }
        if (heap.size() < k) {
            heap.add(item);
        } else if (order.compare(item, heap.peek()) > 0) {
            heap.poll();
            heap.add(item);
        }
    }

    /** Best first. */
    public List<T> result() {
        List<T> list = new ArrayList<>(heap);
        list.sort(order.reversed());
        return Collections.unmodifiableList(list);
    }
}

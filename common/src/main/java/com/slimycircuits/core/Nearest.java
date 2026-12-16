package com.slimycircuits.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Picks the closest few of a list; kept free of game classes so plain tests can load it. */
public final class Nearest {
    private Nearest() {}

    /** The {@code max} items with the smallest distance, nearest first. */
    public static <T> List<T> pick(List<T> items, ToDoubleFunction<T> dist2, int max) {
        List<T> sorted = new ArrayList<>(items);
        sorted.sort(Comparator.comparingDouble(dist2));
        return sorted.size() > max ? new ArrayList<>(sorted.subList(0, max)) : sorted;
    }
}

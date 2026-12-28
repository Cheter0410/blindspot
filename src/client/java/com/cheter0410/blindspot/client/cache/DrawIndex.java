package com.cheter0410.blindspot.client.cache;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Answers {@link List#indexOf} for a list that only grows, without comparing every element. Catches up with
 * elements added to the list since the last lookup, so it needs no hook where the list is changed.
 */
public final class DrawIndex {

    /** Below this size comparing the few elements directly is at least as fast as hashing. */
    private static final int MIN_SIZE = 8;

    private final Map<Object, Integer> firstIndex = new HashMap<>();
    private int indexed;

    public int indexOf(List<?> list, Object element) {
        int size = list.size();
        if (size < MIN_SIZE) {
            return list.indexOf(element);
        }
        if (indexed > size) {
            firstIndex.clear();
            indexed = 0;
        }
        while (indexed < size) {
            // Equal elements can be in the list more than once, indexOf returns the first one.
            firstIndex.putIfAbsent(list.get(indexed), indexed);
            indexed++;
        }
        Integer index = firstIndex.get(element);
        return index == null ? -1 : index;
    }
}

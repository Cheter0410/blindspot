package com.cheter0410.blindspot.client.cache;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Picks the first {@code limit} elements of a stream in the order a stable sort would put them, without
 * sorting the whole stream.
 * <p>
 * Equal elements keep their encounter order, exactly like {@link Stream#sorted(Comparator)} on an ordered
 * stream, because ties are broken by the position in the stream. Taking the first {@code limit} elements of
 * the result therefore gives the same list as {@code sorted(comparator).limit(limit)}, in
 * {@code O(n log limit)} instead of {@code O(n log n)} comparisons.
 */
public final class TopEntries {

    private TopEntries() {
    }

    public static <T> List<T> select(Stream<T> stream, Comparator<? super T> comparator, int limit) {
        List<T> items = stream.toList();
        int size = items.size();
        if (size <= limit) {
            List<T> sorted = new ArrayList<>(items);
            // List.sort is a stable merge sort.
            sorted.sort(comparator);
            return sorted;
        }
        if (limit <= 0) {
            return List.of();
        }

        // Max-heap of item indices: the worst of the best elements found so far sits at the root.
        int[] heap = new int[limit];
        for (int i = 0; i < limit; i++) {
            heap[i] = i;
            siftUp(heap, i, items, comparator);
        }
        for (int i = limit; i < size; i++) {
            if (compare(items, comparator, i, heap[0]) < 0) {
                heap[0] = i;
                siftDown(heap, limit, items, comparator);
            }
        }

        Integer[] order = new Integer[limit];
        for (int i = 0; i < limit; i++) {
            order[i] = heap[i];
        }
        Arrays.sort(order, (a, b) -> compare(items, comparator, a, b));
        List<T> result = new ArrayList<>(limit);
        for (Integer index : order) {
            result.add(items.get(index));
        }
        return result;
    }

    private static <T> int compare(List<T> items, Comparator<? super T> comparator, int a, int b) {
        int result = comparator.compare(items.get(a), items.get(b));
        return result != 0 ? result : Integer.compare(a, b);
    }

    private static <T> void siftUp(int[] heap, int index, List<T> items, Comparator<? super T> comparator) {
        int value = heap[index];
        while (index > 0) {
            int parent = (index - 1) >>> 1;
            if (compare(items, comparator, value, heap[parent]) <= 0) {
                break;
            }
            heap[index] = heap[parent];
            index = parent;
        }
        heap[index] = value;
    }

    private static <T> void siftDown(int[] heap, int size, List<T> items, Comparator<? super T> comparator) {
        int index = 0;
        int value = heap[0];
        while (true) {
            int child = 2 * index + 1;
            if (child >= size) {
                break;
            }
            if (child + 1 < size && compare(items, comparator, heap[child + 1], heap[child]) > 0) {
                child++;
            }
            if (compare(items, comparator, value, heap[child]) >= 0) {
                break;
            }
            heap[index] = heap[child];
            index = child;
        }
        heap[index] = value;
    }
}

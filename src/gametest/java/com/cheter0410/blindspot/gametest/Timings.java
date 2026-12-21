package com.cheter0410.blindspot.gametest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Wall-clock time spent in a few client methods, sampled per call. Only touched on the client main thread.
 */
public final class Timings {

    private static final Logger LOGGER = LoggerFactory.getLogger("blindspot-gametest");
    private static final Map<String, Series> SERIES = new TreeMap<>();
    private static final long[] STARTS = new long[8];

    private static boolean recording;

    private Timings() {
    }

    public static void start(int slot) {
        STARTS[slot] = System.nanoTime();
    }

    public static void stop(int slot, String name) {
        long elapsed = System.nanoTime() - STARTS[slot];
        if (recording) {
            SERIES.computeIfAbsent(name, n -> new Series()).add(elapsed);
        }
    }

    public static void begin() {
        SERIES.clear();
        recording = true;
    }

    public static void end(String phase) {
        recording = false;
        SERIES.forEach((name, series) -> LOGGER.info("[bench] {} {} {}", phase, name, series.summary()));
        SERIES.clear();
    }

    private static final class Series {
        private long[] samples = new long[1024];
        private int count;

        void add(long value) {
            if (count == samples.length) {
                samples = Arrays.copyOf(samples, count * 2);
            }
            samples[count++] = value;
        }

        String summary() {
            long[] sorted = Arrays.copyOf(samples, count);
            Arrays.sort(sorted);
            double mean = Arrays.stream(sorted).average().orElse(0);
            return String.format(Locale.ROOT, "calls=%d mean_us=%.2f p50_us=%.2f p95_us=%.2f",
                    count, mean / 1000.0, sorted[count / 2] / 1000.0, sorted[(int) (count * 0.95)] / 1000.0);
        }
    }
}

package com.cheter0410.blindspot.client.cache;

/**
 * Changes whenever the loaded fonts or the font options change, and with them the width of a text.
 */
public final class FontVersion {

    private static int version;

    private FontVersion() {
    }

    public static int get() {
        return version;
    }

    public static void increment() {
        version++;
    }
}

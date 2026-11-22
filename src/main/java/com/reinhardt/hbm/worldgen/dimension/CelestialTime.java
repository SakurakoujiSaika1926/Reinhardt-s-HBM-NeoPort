package com.reinhardt.hbm.worldgen.dimension;

/**
 * Process-local counterpart of 1.7.10 {@code AstronomyUtil.TIME_MULTIPLIER}.
 *
 * <p>The old creative time wand deliberately did not persist this value and
 * warned that it probably would not work on dedicated servers.  This is kept
 * process-local for the same reason: an integrated server and its client see
 * the same multiplier, while a remote client is not given invented sync
 * behaviour.</p>
 */
public final class CelestialTime {
    private static long multiplier = 1L;

    private CelestialTime() {
    }

    public static long multiplier() {
        return multiplier;
    }

    public static void halve() {
        multiplier /= 2L;
        if (multiplier < 1L) {
            multiplier = 1L;
        }
    }

    public static void doubleTime() {
        // Deliberately preserve the old unbounded long multiplication.
        multiplier *= 2L;
    }

    public static double scale(long ticks) {
        return (double) ticks * (double) multiplier;
    }

    public static double scale(double ticks) {
        return ticks * (double) multiplier;
    }
}

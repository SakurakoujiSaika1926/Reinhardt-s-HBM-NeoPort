package com.reinhardt.hbm.util;

import java.util.Random;

/** Standalone deterministic reference-vector audit; no test framework required. */
public final class LegacyNoiseGeneratorPerlinVerification {
    private static final double EPSILON = 1.0E-12D;

    private LegacyNoiseGeneratorPerlinVerification() {
    }

    public static void main(String[] args) {
        verify(0L, 4, 0.0D, 0.0D, 0.0D);
        verify(0L, 4, 1.25D, -3.5D, 1.2849583511190226D);
        verify(123456789L, 4, 2.56D, 7.68D, 1.2374837108676555D);
        verify(-17L, 2, -0.01D, -0.01D, 0.04368004198880117D);
        verify(61L, 2, 10.24D, -20.48D, 1.2490484791763774D);
        verify(2082127L, 4, 0.32D, 0.64D, -3.9604383178913043D);
        verify(2114043L, 4, -12.34D, 56.78D, 2.0051370452471167D);

        // Fixed seed-0 selection counts cover the exact thresholds, scales,
        // construction-order ids and the effective 1.7.10 cacheX/cacheX field.
        verifyLayerSelections(0, 0.04D, 0.25D, 230.0D, 19_916);
        verifyLayerSelections(1, 0.03D, 0.15D, 300.0D, 29_855);
        verifyLayerSelections(2, 0.10D, 0.15D, 275.0D, 18_892);

        // Sulfur uses seed + 0 * 31 + 30; asbestos uses seed + 1 * 31 + 25.
        verifyCaveSelections(30L, 1.5D, -64, 1536, 3_591);
        verifyCaveSelections(56L, 1.75D, -464, 136, 3_333);
    }

    private static void verify(long seed, int octaves, double x, double z, double expected) {
        double actual = new LegacyNoiseGeneratorPerlin(new Random(seed), octaves).noise(x, z);
        if (Math.abs(actual - expected) > EPSILON) {
            throw new AssertionError("Legacy noise mismatch for seed=" + seed
                    + ", octaves=" + octaves + ", x=" + x + ", z=" + z
                    + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void verifyLayerSelections(int legacyId, double scaleH, double scaleV,
                                              double threshold, int expected) {
        LegacyNoiseGeneratorPerlin noiseX = new LegacyNoiseGeneratorPerlin(new Random(101L + legacyId), 4);
        LegacyNoiseGeneratorPerlin noiseY = new LegacyNoiseGeneratorPerlin(new Random(102L + legacyId), 4);
        // Construct noiseZ because the old feature consumed and retained it,
        // even though its effective condition accidentally reads cacheX twice.
        new LegacyNoiseGeneratorPerlin(new Random(103L + legacyId), 4);
        int selected = 0;
        for (int x = 8; x <= 263; x++) {
            for (int z = 8; z <= 263; z++) {
                double yNoise = noiseY.noise(x * scaleH, z * scaleH);
                for (int y = 64; y > 5; y--) {
                    double xNoise = noiseX.noise(y * scaleV, z * scaleH);
                    double zNoise = noiseX.noise(y * scaleV, x * scaleH);
                    if (xNoise * yNoise * zNoise > threshold) {
                        selected++;
                    }
                }
            }
        }
        if (selected != expected) {
            throw new AssertionError("Legacy resource-layer selection count changed for id="
                    + legacyId + ": expected=" + expected + ", actual=" + selected);
        }
    }

    private static void verifyCaveSelections(long noiseSeed, double threshold,
                                             int minX, int minZ, int expected) {
        LegacyNoiseGeneratorPerlin noise = new LegacyNoiseGeneratorPerlin(new Random(noiseSeed), 2);
        int selected = 0;
        for (int x = minX; x < minX + 64; x++) {
            for (int z = minZ; z < minZ + 64; z++) {
                if (noise.noise(x * 0.01D, z * 0.01D) > threshold) {
                    selected++;
                }
            }
        }
        if (selected != expected) {
            throw new AssertionError("Legacy cave selection count changed for seed="
                    + noiseSeed + ": expected=" + expected + ", actual=" + selected);
        }
    }
}

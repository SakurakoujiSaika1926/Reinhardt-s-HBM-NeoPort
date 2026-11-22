package com.reinhardt.hbm.worldgen.dimension;

import java.util.Random;

/** Standalone regression vectors for shared octave-noise samples at chunk edges. */
public final class LegacyOctaveNoiseSeamVerification {
    private static final double EPSILON = 1.0E-7D;

    private LegacyOctaveNoiseSeamVerification() {
    }

    public static void main(String[] args) {
        verify3dEdge(-12, 8);
        verify3dEdge(28, -36);
        verify3dEdge(1_048_572, -1_048_588);
        verify2dEdge(-12, 8);
        verify2dEdge(28, -36);
        verify2dEdge(1_048_572, -1_048_588);
    }

    private static void verify3dEdge(int startX, int startZ) {
        LegacyOctaveNoise noise = new LegacyOctaveNoise(new Random(0x51EA5EEDL), 16);
        double[] current = noise.sample3d(null, startX, 0, startZ, 5, 33, 5,
                684.412D, 684.412D, 684.412D);
        double[] nextX = noise.sample3d(null, startX + 4, 0, startZ, 5, 33, 5,
                684.412D, 684.412D, 684.412D);
        double[] nextZ = noise.sample3d(null, startX, 0, startZ + 4, 5, 33, 5,
                684.412D, 684.412D, 684.412D);

        for (int gridZ = 0; gridZ < 5; gridZ++) {
            for (int gridY = 0; gridY < 33; gridY++) {
                verifyClose("3D X edge", current[index(4, gridZ, gridY)], nextX[index(0, gridZ, gridY)]);
            }
        }
        for (int gridX = 0; gridX < 5; gridX++) {
            for (int gridY = 0; gridY < 33; gridY++) {
                verifyClose("3D Z edge", current[index(gridX, 4, gridY)], nextZ[index(gridX, 0, gridY)]);
            }
        }
    }

    private static void verify2dEdge(int startX, int startZ) {
        LegacyOctaveNoise noise = new LegacyOctaveNoise(new Random(0x51EA5EEDL), 16);
        double[] current = noise.sample2d(null, startX, startZ, 5, 5, 200.0D, 200.0D, 0.5D);
        double[] nextX = noise.sample2d(null, startX + 4, startZ, 5, 5, 200.0D, 200.0D, 0.5D);
        double[] nextZ = noise.sample2d(null, startX, startZ + 4, 5, 5, 200.0D, 200.0D, 0.5D);

        for (int grid = 0; grid < 5; grid++) {
            verifyClose("2D X edge", current[4 * 5 + grid], nextX[grid]);
            verifyClose("2D Z edge", current[grid * 5 + 4], nextZ[grid * 5]);
        }
    }

    private static int index(int gridX, int gridZ, int gridY) {
        return (gridX * 5 + gridZ) * 33 + gridY;
    }

    private static void verifyClose(String edge, double expected, double actual) {
        if (Math.abs(expected - actual) > EPSILON) {
            throw new AssertionError(edge + " noise sample mismatch: expected=" + expected + ", actual=" + actual);
        }
    }
}

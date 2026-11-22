package com.reinhardt.hbm.item;

import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Verifies 1.7.10 bedrock abundance values and its chunk-centered sampling rule. */
public final class BedrockOreAbundanceVerification {
    private static final double EPSILON = 1.0E-12D;
    private static final double SCALE = 0.01D;
    private static final int[] LEGACY_CELESTIAL_SALTS = {
            0, 413_015, 413_016, 413_017, 413_018, 413_019, 413_020, 413_021, 413_022, 413_024
    };
    private static final Map<Long, LegacyNoiseGeneratorPerlin> REFERENCE_NOISE = new HashMap<>();

    private BedrockOreAbundanceVerification() {
    }

    public static void main(String[] args) {
        verifyMainlineSamples();
        verifyCelestialSamples();
    }

    private static void verifyMainlineSamples() {
        int[][] coordinates = {
                {0, 0}, {1, 1}, {-1, -1}, {-15, -16}, {-16, -17}, {-100, 200},
                {100, -200}, {1_600, -1_600}, {-10_000, 20_025}
        };
        for (int[] coordinate : coordinates) {
            double sum = 0.0D;
            for (int channel = 0; channel < LegacyBedrockOreSampler.CHANNEL_COUNT; channel++) {
                double expected = mainlineReference(coordinate[0], coordinate[1], channel);
                double actual = LegacyBedrockOreSampler.amount(coordinate[0], coordinate[1], channel);
                verifyClose("mainline channel " + channel + " @ " + coordinate[0] + "," + coordinate[1],
                        expected, actual);
                int sameChunkX = coordinate[0] | 15;
                int sameChunkZ = coordinate[1] | 15;
                double otherPointInChunk = LegacyBedrockOreSampler.amount(sameChunkX, sameChunkZ, channel);
                verifyClose("mainline chunk constancy channel " + channel + " @ "
                                + coordinate[0] + "," + coordinate[1],
                        actual, otherPointInChunk);
                sum += expected;
            }
            verifyClose("mainline average @ " + coordinate[0] + "," + coordinate[1],
                    sum / LegacyBedrockOreSampler.CHANNEL_COUNT,
                    LegacyBedrockOreSampler.average(coordinate[0], coordinate[1]));
        }
    }

    private static void verifyCelestialSamples() {
        long[] worldSeeds = {-8_765_432_101L, 0L, 987_654_321L};
        int[][] coordinates = {
                {0, 0}, {15, 15}, {16, 16}, {-1, -1}, {-16, -16}, {-17, -17},
                {-1_048_576, 1_048_560}
        };
        // Include every global ore index represented by the legacy celestial definitions.
        for (long worldSeed : worldSeeds) {
            for (int salt : LEGACY_CELESTIAL_SALTS) {
                for (int oreIndex = 0; oreIndex < 64; oreIndex++) {
                    for (int[] coordinate : coordinates) {
                        double expected = celestialReference(worldSeed, salt, oreIndex,
                                coordinate[0], coordinate[1]);
                        double actual = CelestialBedrockOreSampler.amount(worldSeed, salt, oreIndex,
                                coordinate[0], coordinate[1]);
                        verifyClose("celestial salt " + salt + " index " + oreIndex + " @ "
                                        + coordinate[0] + "," + coordinate[1],
                                expected, actual);

                        int sameChunkX = coordinate[0] >= 0 ? coordinate[0] | 15 : coordinate[0] & ~15;
                        int sameChunkZ = coordinate[1] >= 0 ? coordinate[1] | 15 : coordinate[1] & ~15;
                        double otherPointInChunk = CelestialBedrockOreSampler.amount(worldSeed, salt,
                                oreIndex, sameChunkX, sameChunkZ);
                        verifyClose("celestial chunk constancy salt " + salt + " index " + oreIndex,
                                actual, otherPointInChunk);
                    }
                }
            }
        }
    }

    private static double mainlineReference(int x, int z, int channel) {
        // Independent copy of ItemBedrockOreBase#getOreLevel's 1.7.10
        // coordinate normalization, including Java's arithmetic shift for
        // negative world coordinates.
        int centeredX = ((x >> 4) << 4) + 8;
        int centeredZ = ((z >> 4) << 4) + 8;
        double sampleX = centeredX * SCALE;
        double sampleZ = centeredZ * SCALE;
        double abundance = Math.abs(referenceNoise(2_114_043L).noise(sampleX, sampleZ)
                * referenceNoise(2_082_127L + channel).noise(sampleX, sampleZ)) * 0.05D;
        return Math.max(0.0D, Math.min(2.0D, abundance));
    }

    private static double celestialReference(long worldSeed, int dimensionSalt, int oreIndex, int x, int z) {
        long seed = worldSeed + dimensionSalt;
        double sampleX = legacyChunkSampleCoordinate(x) * SCALE;
        double sampleZ = legacyChunkSampleCoordinate(z) * SCALE;
        double abundance = Math.abs(referenceNoise(seed).noise(sampleX, sampleZ)
                * referenceNoise(seed - 4_096L + oreIndex).noise(sampleX, sampleZ)) * 0.05D;
        return Math.max(0.0D, Math.min(2.0D, abundance));
    }

    private static int legacyChunkSampleCoordinate(int coordinate) {
        return ((coordinate >> 4) << 4) + 8;
    }

    private static LegacyNoiseGeneratorPerlin referenceNoise(long seed) {
        return REFERENCE_NOISE.computeIfAbsent(seed,
                key -> new LegacyNoiseGeneratorPerlin(new Random(key), 4));
    }

    private static void verifyClose(String sample, double expected, double actual) {
        if (Math.abs(expected - actual) > EPSILON) {
            throw new AssertionError(sample + " differs from 1.7.10: expected=" + expected
                    + ", actual=" + actual);
        }
    }
}

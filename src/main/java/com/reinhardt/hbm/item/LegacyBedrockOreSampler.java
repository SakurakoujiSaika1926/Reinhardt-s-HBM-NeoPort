package com.reinhardt.hbm.item;

import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;

import java.util.Random;

/** Pure coordinate sampler for the six-channel, non-space HBM 1.7.10 system. */
public final class LegacyBedrockOreSampler {
    public static final int CHANNEL_COUNT = 6;

    private static final double SCALE = 0.01D;
    private static final LegacyNoiseGeneratorPerlin LEVEL =
            new LegacyNoiseGeneratorPerlin(new Random(2_114_043L), 4);
    private static final LegacyNoiseGeneratorPerlin[] ORES = createOreGenerators();

    private LegacyBedrockOreSampler() {
    }

    public static double amount(int x, int z, int channel) {
        if (channel < 0 || channel >= ORES.length) {
            throw new IllegalArgumentException("Unknown legacy bedrock ore channel: " + channel);
        }
        // ItemBedrockOreBase#getOreLevel in 1.7.10 rounded every query to
        // the center of its 16x16 chunk before sampling. Keep scanner,
        // generated deposit tier, and excavated stack data constant per chunk.
        int centeredX = legacyChunkSampleCoordinate(x);
        int centeredZ = legacyChunkSampleCoordinate(z);
        double xSample = centeredX * SCALE;
        double zSample = centeredZ * SCALE;
        double abundance = Math.abs(LEVEL.noise(xSample, zSample)
                * ORES[channel].noise(xSample, zSample)) * 0.05D;
        return Math.max(0.0D, Math.min(2.0D, abundance));
    }

    public static double average(int x, int z) {
        double total = 0.0D;
        for (int channel = 0; channel < ORES.length; channel++) {
            total += amount(x, z, channel);
        }
        return total / ORES.length;
    }

    private static int legacyChunkSampleCoordinate(int coordinate) {
        return ((coordinate >> 4) << 4) + 8;
    }

    private static LegacyNoiseGeneratorPerlin[] createOreGenerators() {
        LegacyNoiseGeneratorPerlin[] generators = new LegacyNoiseGeneratorPerlin[CHANNEL_COUNT];
        for (int channel = 0; channel < generators.length; channel++) {
            generators[channel] = new LegacyNoiseGeneratorPerlin(
                    new Random(2_082_127L + channel), 4);
        }
        return generators;
    }
}

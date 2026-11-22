package com.reinhardt.hbm.item;

import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Pure coordinate sampler for the space-travel HBM 1.7.10 abundance field. */
public final class CelestialBedrockOreSampler {
    private static final double SCALE = 0.01D;
    private static final Map<Long, LegacyNoiseGeneratorPerlin> NOISE = new HashMap<>();

    private CelestialBedrockOreSampler() {
    }

    public static double amount(long worldSeed, int legacyDimensionSalt, int globalTypeIndex, int x, int z) {
        long seed = worldSeed + legacyDimensionSalt;
        LegacyNoiseGeneratorPerlin level = generator(seed);
        LegacyNoiseGeneratorPerlin ore = generator(seed - 4_096L + globalTypeIndex);
        int centeredX = legacyChunkSampleCoordinate(x);
        int centeredZ = legacyChunkSampleCoordinate(z);
        double sampleX = centeredX * SCALE;
        double sampleZ = centeredZ * SCALE;
        double abundance = Math.abs(level.noise(sampleX, sampleZ)
                * ore.noise(sampleX, sampleZ)) * 0.05D;
        return Math.max(0.0D, Math.min(2.0D, abundance));
    }

    /** The legacy space branch sampled one value at chunk origin + 8. */
    public static int legacyChunkSampleCoordinate(int blockCoordinate) {
        return ((blockCoordinate >> 4) << 4) + 8;
    }

    private static LegacyNoiseGeneratorPerlin generator(long seed) {
        synchronized (NOISE) {
            return NOISE.computeIfAbsent(seed, key -> new LegacyNoiseGeneratorPerlin(new Random(key), 4));
        }
    }
}

package com.reinhardt.hbm.worldgen.dimension;

import java.util.Random;

/** Exact algorithm port of the space branch's {@code NoiseCaveGenerator}. */
final class LegacyNoiseCaveGenerator {
    private final LegacyDoublePerlinNoise terrainAdditionNoise;
    private final LegacyDoublePerlinNoise pillarNoise;
    private final LegacyDoublePerlinNoise pillarFalloffNoise;
    private final LegacyDoublePerlinNoise pillarScaleNoise;
    private final LegacyDoublePerlinNoise caveNoise;
    private final LegacyDoublePerlinNoise horizontalCaveNoise;
    private final LegacyDoublePerlinNoise caveScaleNoise;
    private final LegacyDoublePerlinNoise caveFalloffNoise;
    private final LegacyDoublePerlinNoise tunnelNoise1;
    private final LegacyDoublePerlinNoise tunnelNoise2;
    private final LegacyDoublePerlinNoise tunnelScaleNoise;
    private final LegacyDoublePerlinNoise tunnelFalloffNoise;
    private final LegacyDoublePerlinNoise offsetNoise;
    private final LegacyDoublePerlinNoise offsetScaleNoise;
    private final LegacyDoublePerlinNoise caveDensityNoise;

    LegacyNoiseCaveGenerator(Random random) {
        pillarNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -7, 1.0D, 1.0D);
        pillarFalloffNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8, 1.0D);
        pillarScaleNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8, 1.0D);
        caveNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -7, 1.0D);
        horizontalCaveNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8, 1.0D);
        caveScaleNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -11, 1.0D);
        caveFalloffNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -11, 1.0D);
        tunnelNoise1 = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -7, 1.0D);
        tunnelNoise2 = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -7, 1.0D);
        tunnelScaleNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -11, 1.0D);
        tunnelFalloffNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8, 1.0D);
        offsetNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -5, 1.0D);
        offsetScaleNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8, 1.0D);
        terrainAdditionNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8, 1.0D);
        caveDensityNoise = LegacyDoublePerlinNoise.create(new Random(random.nextLong()), -8,
                0.5D, 1.0D, 2.0D, 1.0D, 2.0D, 1.0D, 0.0D, 2.0D, 0.0D);
    }

    double sample(double noise, int y, int z, int x) {
        boolean limited = noise < 170.0D;
        double tunnelOffset = tunnelOffset(x, y, z);
        double tunnel = tunnel(x, y, z);
        if (limited) {
            return Math.min(noise, (tunnel + tunnelOffset) * 128.0D * 5.0D);
        }

        double density = caveDensityNoise.sample(x, y / 1.5D, z);
        double scaledDensity = clamp(density + 0.25D, -1.0D, 1.0D);
        double yScale = (float) (30 - y) / 8.0F;
        double caveOffset = scaledDensity + clampedLerp(0.5D, 0.0D, yScale);
        double offset = caveOffset + terrainAddition(x, y, z);
        double smallerNoise = Math.min(offset, Math.min(tunnel, cave(x, y, z)) + tunnelOffset);
        return 128.0D * clamp(Math.max(smallerNoise, pillar(x, y, z)), -1.0D, 1.0D);
    }

    private double pillar(int x, int y, int z) {
        double falloff = lerpFromProgress(pillarFalloffNoise, x, y, z, 0.0D, 2.0D);
        double scale = lerpFromProgress(pillarScaleNoise, x, y, z, 0.0D, 1.1D);
        scale = Math.pow(scale, 3.0D);
        double value = pillarNoise.sample(x * 25.0D, y * 0.3D, z * 25.0D);
        value = scale * (value * 2.0D - falloff);
        return value > 0.03D ? value : Double.NEGATIVE_INFINITY;
    }

    private double terrainAddition(int x, int y, int z) {
        double value = terrainAdditionNoise.sample(x, y * 8.0D, z);
        return value * value * 4.0D;
    }

    private double tunnel(int x, int y, int z) {
        double scale = scaleTunnels(tunnelScaleNoise.sample(x * 2.0D, y, z * 2.0D));
        double falloff = lerpFromProgress(tunnelFalloffNoise, x, y, z, 0.065D, 0.088D);
        double one = Math.abs(scale * scaledSample(tunnelNoise1, x, y, z, scale)) - falloff;
        double two = Math.abs(scale * scaledSample(tunnelNoise2, x, y, z, scale)) - falloff;
        return clamp(Math.max(one, two), -1.0D, 1.0D);
    }

    private double cave(int x, int y, int z) {
        double scale = scaleCaves(caveScaleNoise.sample(x * 2.0D, y, z * 2.0D));
        double falloff = lerpFromProgress(caveFalloffNoise, x * 2.0D, y, z * 2.0D, 0.6D, 1.3D);
        double scaled = Math.abs(scale * scaledSample(caveNoise, x, y, z, scale)) - 0.083D * falloff;
        double horizontal = lerpFromProgress(horizontalCaveNoise, x, 0.0D, z, -4.0D, 4.0D) + 4.0D;
        double horizontalFalloff = Math.abs(horizontal - y / 8.0D) - 2.0D * falloff;
        horizontalFalloff = horizontalFalloff * horizontalFalloff * horizontalFalloff;
        return clamp(Math.max(horizontalFalloff, scaled), -1.0D, 1.0D);
    }

    private double tunnelOffset(int x, int y, int z) {
        double scale = lerpFromProgress(offsetScaleNoise, x, y, z, 0.0D, 0.1D);
        return (0.4D - Math.abs(offsetNoise.sample(x, y, z))) * scale;
    }

    private static double scaledSample(LegacyDoublePerlinNoise sampler, double x, double y, double z, double scale) {
        return sampler.sample(x / scale, y / scale, z / scale);
    }

    private static double lerpFromProgress(LegacyDoublePerlinNoise sampler, double x, double y, double z,
                                           double start, double end) {
        return lerp((sampler.sample(x, y, z) + 1.0D) / 2.0D, start, end);
    }

    private static double scaleCaves(double value) {
        if (value < -0.75D) return 0.5D;
        if (value < -0.5D) return 0.75D;
        if (value < 0.5D) return 1.0D;
        return value < 0.75D ? 2.0D : 3.0D;
    }

    private static double scaleTunnels(double value) {
        if (value < -0.5D) return 0.75D;
        if (value < 0.0D) return 1.0D;
        return value < 0.5D ? 1.5D : 2.0D;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double clampedLerp(double start, double end, double delta) {
        if (delta < 0.0D) return start;
        if (delta > 1.0D) return end;
        return lerp(delta, start, end);
    }

    private static double lerp(double amount, double start, double end) {
        return start + amount * (end - start);
    }
}

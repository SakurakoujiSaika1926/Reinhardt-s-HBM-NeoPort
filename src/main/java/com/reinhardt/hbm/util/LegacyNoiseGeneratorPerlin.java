package com.reinhardt.hbm.util;

import java.util.Random;

/**
 * Exact scalar-noise port of Minecraft 1.7.10's {@code NoiseGeneratorPerlin}.
 *
 * <p>Despite its name, the 1.7.10 class combines two-dimensional simplex
 * generators.  Replacing it with improved Perlin noise changes both the
 * output range and the locations selected by HBM's legacy world generation.</p>
 */
public final class LegacyNoiseGeneratorPerlin {
    private final LegacyNoiseGeneratorSimplex[] generators;

    public LegacyNoiseGeneratorPerlin(Random random, int octaves) {
        this.generators = new LegacyNoiseGeneratorSimplex[octaves];
        for (int index = 0; index < octaves; index++) {
            this.generators[index] = new LegacyNoiseGeneratorSimplex(random);
        }
    }

    /** Equivalent to 1.7.10 {@code NoiseGeneratorPerlin#func_151601_a}. */
    public double noise(double x, double z) {
        double result = 0.0D;
        double divisor = 1.0D;

        for (LegacyNoiseGeneratorSimplex generator : this.generators) {
            result += generator.noise(x * divisor, z * divisor) / divisor;
            divisor /= 2.0D;
        }

        return result;
    }

    /** Scalar subset of 1.7.10 {@code NoiseGeneratorSimplex}. */
    private static final class LegacyNoiseGeneratorSimplex {
        private static final int[][] GRADIENTS = {
                {1, 1, 0}, {-1, 1, 0}, {1, -1, 0}, {-1, -1, 0},
                {1, 0, 1}, {-1, 0, 1}, {1, 0, -1}, {-1, 0, -1},
                {0, 1, 1}, {0, -1, 1}, {0, 1, -1}, {0, -1, -1}
        };
        private static final double SQRT_3 = Math.sqrt(3.0D);
        private static final double SKEW = 0.5D * (SQRT_3 - 1.0D);
        private static final double UNSKEW = (3.0D - SQRT_3) / 6.0D;

        private final int[] permutations = new int[512];

        private LegacyNoiseGeneratorSimplex(Random random) {
            // The direct 1.7.10 scalar sampler does not use these offsets, but
            // its constructor consumes the three values before shuffling.
            random.nextDouble();
            random.nextDouble();
            random.nextDouble();

            for (int index = 0; index < 256; this.permutations[index] = index++) {
            }

            for (int index = 0; index < 256; index++) {
                int swapIndex = random.nextInt(256 - index) + index;
                int value = this.permutations[index];
                this.permutations[index] = this.permutations[swapIndex];
                this.permutations[swapIndex] = value;
                this.permutations[index + 256] = this.permutations[index];
            }
        }

        private double noise(double x, double z) {
            double skew = (x + z) * SKEW;
            int cellX = fastFloor(x + skew);
            int cellZ = fastFloor(z + skew);
            double unskew = (cellX + cellZ) * UNSKEW;
            double originX = cellX - unskew;
            double originZ = cellZ - unskew;
            double relativeX = x - originX;
            double relativeZ = z - originZ;

            int stepX;
            int stepZ;
            if (relativeX > relativeZ) {
                stepX = 1;
                stepZ = 0;
            } else {
                stepX = 0;
                stepZ = 1;
            }

            double middleX = relativeX - stepX + UNSKEW;
            double middleZ = relativeZ - stepZ + UNSKEW;
            double farX = relativeX - 1.0D + 2.0D * UNSKEW;
            double farZ = relativeZ - 1.0D + 2.0D * UNSKEW;
            int wrappedX = cellX & 255;
            int wrappedZ = cellZ & 255;
            int nearGradient = this.permutations[wrappedX + this.permutations[wrappedZ]] % 12;
            int middleGradient = this.permutations[wrappedX + stepX + this.permutations[wrappedZ + stepZ]] % 12;
            int farGradient = this.permutations[wrappedX + 1 + this.permutations[wrappedZ + 1]] % 12;

            double near = contribution(nearGradient, relativeX, relativeZ);
            double middle = contribution(middleGradient, middleX, middleZ);
            double far = contribution(farGradient, farX, farZ);
            return 70.0D * (near + middle + far);
        }

        // Preserve the original implementation exactly, including its result
        // for zero and negative integer coordinates.
        private static int fastFloor(double value) {
            return value > 0.0D ? (int) value : (int) value - 1;
        }

        private static double contribution(int gradientIndex, double x, double z) {
            double attenuation = 0.5D - x * x - z * z;
            if (attenuation < 0.0D) {
                return 0.0D;
            }
            attenuation *= attenuation;
            return attenuation * attenuation * dot(GRADIENTS[gradientIndex], x, z);
        }

        private static double dot(int[] gradient, double x, double z) {
            return gradient[0] * x + gradient[1] * z;
        }
    }
}

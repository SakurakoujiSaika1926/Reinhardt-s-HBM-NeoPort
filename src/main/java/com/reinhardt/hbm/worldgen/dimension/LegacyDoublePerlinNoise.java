package com.reinhardt.hbm.worldgen.dimension;

import java.util.Random;

/**
 * Exact, small-scope port of the 1.7.10 DoublePerlin/OctavePerlin pair used
 * by {@code MapGenTiltedSpires}.  It intentionally does not delegate to the
 * modern noise router: the old generator's random consumption and 33,554,432
 * coordinate wrapping are part of where the spires appear.
 */
final class LegacyDoublePerlinNoise {
    private static final int[][] GRADIENTS = {
            {1, 1, 0}, {-1, 1, 0}, {1, -1, 0}, {-1, -1, 0},
            {1, 0, 1}, {-1, 0, 1}, {1, 0, -1}, {-1, 0, -1},
            {0, 1, 1}, {0, -1, 1}, {0, 1, -1}, {0, -1, -1},
            {1, 1, 0}, {0, -1, 1}, {-1, 1, 0}, {0, -1, -1}
    };

    private final Octaves first;
    private final Octaves second;
    private final double amplitude;

    static LegacyDoublePerlinNoise create(Random random, int offset, double... amplitudes) {
        return new LegacyDoublePerlinNoise(random, offset, amplitudes);
    }

    private LegacyDoublePerlinNoise(Random random, int offset, double[] amplitudes) {
        this.first = new Octaves(random, offset, amplitudes);
        this.second = new Octaves(random, offset, amplitudes);

        int firstNonZero = Integer.MAX_VALUE;
        int lastNonZero = Integer.MIN_VALUE;
        for (int index = 0; index < amplitudes.length; index++) {
            if (amplitudes[index] != 0.0D) {
                firstNonZero = Math.min(firstNonZero, index);
                lastNonZero = Math.max(lastNonZero, index);
            }
        }
        this.amplitude = 0.16666666666666666D / (0.1D * (1.0D + 1.0D / (lastNonZero - firstNonZero + 1)));
    }

    double sample(double x, double y, double z) {
        double scaledX = x * 1.0181268882175227D;
        double scaledY = y * 1.0181268882175227D;
        double scaledZ = z * 1.0181268882175227D;
        return (first.sample(x, y, z) + second.sample(scaledX, scaledY, scaledZ)) * amplitude;
    }

    private static final class Octaves {
        private final Perlin[] samplers;
        private final double[] amplitudes;
        private final double lacunarity;
        private final double persistence;

        private Octaves(Random random, int offset, double[] amplitudes) {
            this.amplitudes = amplitudes.clone();
            Perlin initialSampler = new Perlin(random);
            int count = this.amplitudes.length;
            int originIndex = -offset;
            this.samplers = new Perlin[count];

            if (originIndex >= 0 && originIndex < count && this.amplitudes[originIndex] != 0.0D) {
                this.samplers[originIndex] = initialSampler;
            }

            for (int index = originIndex - 1; index >= 0; --index) {
                if (index < count && this.amplitudes[index] != 0.0D) {
                    this.samplers[index] = new Perlin(random);
                }
                // The old skipCalls implementation was deliberately empty.
            }

            if (originIndex < count - 1) {
                throw new IllegalArgumentException("Positive octaves are temporarily disabled");
            }
            this.lacunarity = Math.pow(2.0D, -originIndex);
            this.persistence = Math.pow(2.0D, count - 1) / (Math.pow(2.0D, count) - 1.0D);
        }

        private double sample(double x, double y, double z) {
            double result = 0.0D;
            double scale = lacunarity;
            double weight = persistence;
            for (int index = 0; index < samplers.length; ++index) {
                Perlin sampler = samplers[index];
                if (sampler != null) {
                    result += amplitudes[index] * sampler.sample(
                            maintainPrecision(x * scale),
                            maintainPrecision(y * scale),
                            maintainPrecision(z * scale)) * weight;
                }
                scale *= 2.0D;
                weight /= 2.0D;
            }
            return result;
        }

        private static double maintainPrecision(double value) {
            return value - (double) floorLong(value / 3.3554432E7D + 0.5D) * 3.3554432E7D;
        }
    }

    private static final class Perlin {
        private final byte[] permutations = new byte[256];
        private final double originX;
        private final double originY;
        private final double originZ;

        private Perlin(Random random) {
            originX = random.nextDouble() * 256.0D;
            originY = random.nextDouble() * 256.0D;
            originZ = random.nextDouble() * 256.0D;
            for (int index = 0; index < 256; index++) {
                permutations[index] = (byte) index;
            }
            for (int index = 0; index < 256; index++) {
                int swap = random.nextInt(256 - index);
                byte value = permutations[index];
                permutations[index] = permutations[index + swap];
                permutations[index + swap] = value;
            }
        }

        private double sample(double x, double y, double z) {
            double shiftedX = x + originX;
            double shiftedY = y + originY;
            double shiftedZ = z + originZ;
            int sectionX = floor(shiftedX);
            int sectionY = floor(shiftedY);
            int sectionZ = floor(shiftedZ);
            double localX = shiftedX - sectionX;
            double localY = shiftedY - sectionY;
            double localZ = shiftedZ - sectionZ;

            int x0 = gradient(sectionX);
            int x1 = gradient(sectionX + 1);
            int x0y0 = gradient(x0 + sectionY);
            int x0y1 = gradient(x0 + sectionY + 1);
            int x1y0 = gradient(x1 + sectionY);
            int x1y1 = gradient(x1 + sectionY + 1);

            double a = grad(gradient(x0y0 + sectionZ), localX, localY, localZ);
            double b = grad(gradient(x1y0 + sectionZ), localX - 1.0D, localY, localZ);
            double c = grad(gradient(x0y1 + sectionZ), localX, localY - 1.0D, localZ);
            double d = grad(gradient(x1y1 + sectionZ), localX - 1.0D, localY - 1.0D, localZ);
            double e = grad(gradient(x0y0 + sectionZ + 1), localX, localY, localZ - 1.0D);
            double f = grad(gradient(x1y0 + sectionZ + 1), localX - 1.0D, localY, localZ - 1.0D);
            double g = grad(gradient(x0y1 + sectionZ + 1), localX, localY - 1.0D, localZ - 1.0D);
            double h = grad(gradient(x1y1 + sectionZ + 1), localX - 1.0D, localY - 1.0D, localZ - 1.0D);

            return lerp(fade(localZ),
                    lerp2(fade(localX), fade(localY), a, b, c, d),
                    lerp2(fade(localX), fade(localY), e, f, g, h));
        }

        private int gradient(int hash) {
            return permutations[hash & 255] & 255;
        }
    }

    private static int floor(double value) {
        int result = (int) value;
        return value < result ? result - 1 : result;
    }

    private static long floorLong(double value) {
        long result = (long) value;
        return value < result ? result - 1L : result;
    }

    private static double fade(double value) {
        return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
    }

    private static double grad(int hash, double x, double y, double z) {
        int[] gradient = GRADIENTS[hash & 15];
        return gradient[0] * x + gradient[1] * y + gradient[2] * z;
    }

    private static double lerp(double amount, double first, double second) {
        return first + amount * (second - first);
    }

    private static double lerp2(double x, double y, double x0y0, double x1y0, double x0y1, double x1y1) {
        return lerp(y, lerp(x, x0y0, x1y0), lerp(x, x0y1, x1y1));
    }
}

package com.reinhardt.hbm.worldgen.dimension;

import java.util.Random;

/**
 * Byte-for-byte algorithm port of the 1.7.10 NoiseGeneratorOctaves and
 * NoiseGeneratorImproved sample paths.  The class is deliberately separate
 * from modern worldgen noise: MapGenGreg uses the old array order (X, Z, Y),
 * the old 16,777,216 coordinate wrap, and a special two-dimensional branch.
 */
final class LegacyNoiseGeneratorOctaves {
    private final Improved[] generators;

    LegacyNoiseGeneratorOctaves(Random random, int octaves) {
        generators = new Improved[octaves];
        for (int index = 0; index < octaves; index++) {
            generators[index] = new Improved(random);
        }
    }

    double[] generate(double[] target, int x, int y, int z, int xSize, int ySize, int zSize,
                      double xScale, double yScale, double zScale) {
        int length = xSize * ySize * zSize;
        if (target == null || target.length != length) {
            target = new double[length];
        } else {
            java.util.Arrays.fill(target, 0.0D);
        }

        double octaveScale = 1.0D;
        for (Improved generator : generators) {
            double sampleX = x * octaveScale * xScale;
            double sampleY = y * octaveScale * yScale;
            double sampleZ = z * octaveScale * zScale;
            long wrappedX = floorLong(sampleX);
            long wrappedZ = floorLong(sampleZ);
            sampleX -= wrappedX;
            sampleZ -= wrappedZ;
            wrappedX %= 16_777_216L;
            wrappedZ %= 16_777_216L;
            sampleX += wrappedX;
            sampleZ += wrappedZ;
            generator.populate(target, sampleX, sampleY, sampleZ, xSize, ySize, zSize,
                    xScale * octaveScale, yScale * octaveScale, zScale * octaveScale, octaveScale);
            octaveScale /= 2.0D;
        }
        return target;
    }

    double[] generate2d(double[] target, int x, int z, int xSize, int zSize,
                        double xScale, double zScale, double outputScale) {
        return generate(target, x, 10, z, xSize, 1, zSize, xScale, 1.0D, zScale);
    }

    private static long floorLong(double value) {
        long result = (long) value;
        return value < result ? result - 1L : result;
    }

    private static final class Improved {
        private static final double[] GRADIENT_X = {1, -1, 1, -1, 1, -1, 1, -1, 0, 0, 0, 0, 1, 0, -1, 0};
        private static final double[] GRADIENT_Y = {1, 1, -1, -1, 0, 0, 0, 0, 1, -1, 1, -1, 1, -1, 1, -1};
        private static final double[] GRADIENT_Z = {0, 0, 0, 0, 1, 1, -1, -1, 1, 1, -1, -1, 0, 1, 0, -1};

        private final int[] permutations = new int[512];
        private final double originX;
        private final double originY;
        private final double originZ;

        private Improved(Random random) {
            originX = random.nextDouble() * 256.0D;
            originY = random.nextDouble() * 256.0D;
            originZ = random.nextDouble() * 256.0D;
            for (int index = 0; index < 256; index++) {
                permutations[index] = index;
            }
            for (int index = 0; index < 256; index++) {
                int swap = random.nextInt(256 - index) + index;
                int value = permutations[index];
                permutations[index] = permutations[swap];
                permutations[swap] = value;
                permutations[index + 256] = permutations[index];
            }
        }

        private void populate(double[] target, double x, double y, double z, int xSize, int ySize, int zSize,
                              double xScale, double yScale, double zScale, double amplitude) {
            if (ySize == 1) {
                int output = 0;
                double inverseAmplitude = 1.0D / amplitude;
                for (int localX = 0; localX < xSize; localX++) {
                    double sampleX = x + localX * xScale + originX;
                    int sectionX = floor(sampleX);
                    int hashX = sectionX & 255;
                    sampleX -= sectionX;
                    double fadeX = fade(sampleX);
                    for (int localZ = 0; localZ < zSize; localZ++) {
                        double sampleZ = z + localZ * zScale + originZ;
                        int sectionZ = floor(sampleZ);
                        int hashZ = sectionZ & 255;
                        sampleZ -= sectionZ;
                        double fadeZ = fade(sampleZ);
                        int a = permutations[hashX];
                        int aa = permutations[a] + hashZ;
                        int b = permutations[hashX + 1];
                        int ba = permutations[b] + hashZ;
                        double lower = lerp(fadeX, grad2(permutations[aa], sampleX, sampleZ),
                                grad(permutations[ba], sampleX - 1.0D, 0.0D, sampleZ));
                        double upper = lerp(fadeX, grad(permutations[aa + 1], sampleX, 0.0D, sampleZ - 1.0D),
                                grad(permutations[ba + 1], sampleX - 1.0D, 0.0D, sampleZ - 1.0D));
                        target[output++] += lerp(fadeZ, lower, upper) * inverseAmplitude;
                    }
                }
                return;
            }

            int output = 0;
            double inverseAmplitude = 1.0D / amplitude;
            int previousYSection = -1;
            double x0y0z0 = 0.0D;
            double x1y0z0 = 0.0D;
            double x0y1z0 = 0.0D;
            double x1y1z0 = 0.0D;

            for (int localX = 0; localX < xSize; localX++) {
                double sampleX = x + localX * xScale + originX;
                int sectionX = floor(sampleX);
                int hashX = sectionX & 255;
                sampleX -= sectionX;
                double fadeX = fade(sampleX);
                for (int localZ = 0; localZ < zSize; localZ++) {
                    double sampleZ = z + localZ * zScale + originZ;
                    int sectionZ = floor(sampleZ);
                    int hashZ = sectionZ & 255;
                    sampleZ -= sectionZ;
                    double fadeZ = fade(sampleZ);
                    for (int localY = 0; localY < ySize; localY++) {
                        double sampleY = y + localY * yScale + originY;
                        int sectionY = floor(sampleY);
                        int hashY = sectionY & 255;
                        sampleY -= sectionY;
                        double fadeY = fade(sampleY);
                        if (localY == 0 || hashY != previousYSection) {
                            previousYSection = hashY;
                            int a = permutations[hashX] + hashY;
                            int aa = permutations[a] + hashZ;
                            int ab = permutations[a + 1] + hashZ;
                            int b = permutations[hashX + 1] + hashY;
                            int ba = permutations[b] + hashZ;
                            int bb = permutations[b + 1] + hashZ;
                            x0y0z0 = lerp(fadeX, grad(permutations[aa], sampleX, sampleY, sampleZ),
                                    grad(permutations[ba], sampleX - 1.0D, sampleY, sampleZ));
                            x1y0z0 = lerp(fadeX, grad(permutations[ab], sampleX, sampleY - 1.0D, sampleZ),
                                    grad(permutations[bb], sampleX - 1.0D, sampleY - 1.0D, sampleZ));
                            x0y1z0 = lerp(fadeX, grad(permutations[aa + 1], sampleX, sampleY, sampleZ - 1.0D),
                                    grad(permutations[ba + 1], sampleX - 1.0D, sampleY, sampleZ - 1.0D));
                            x1y1z0 = lerp(fadeX, grad(permutations[ab + 1], sampleX, sampleY - 1.0D, sampleZ - 1.0D),
                                    grad(permutations[bb + 1], sampleX - 1.0D, sampleY - 1.0D, sampleZ - 1.0D));
                        }
                        double lower = lerp(fadeY, x0y0z0, x1y0z0);
                        double upper = lerp(fadeY, x0y1z0, x1y1z0);
                        target[output++] += lerp(fadeZ, lower, upper) * inverseAmplitude;
                    }
                }
            }
        }

        private static int floor(double value) {
            int result = (int) value;
            return value < result ? result - 1 : result;
        }

        private static double fade(double value) {
            return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
        }

        private static double lerp(double amount, double first, double second) {
            return first + amount * (second - first);
        }

        private static double grad2(int hash, double x, double z) {
            int index = hash & 15;
            return GRADIENT_X[index] * x + GRADIENT_Z[index] * z;
        }

        private static double grad(int hash, double x, double y, double z) {
            int index = hash & 15;
            return GRADIENT_X[index] * x + GRADIENT_Y[index] * y + GRADIENT_Z[index] * z;
        }
    }
}

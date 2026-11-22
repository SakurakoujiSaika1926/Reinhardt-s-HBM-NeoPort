package com.reinhardt.hbm.worldgen.dimension;

import java.util.Random;

/**
 * Isolated, allocation-free port of the 1.7.10 ImprovedNoise/NoiseGeneratorOctaves
 * sample path used by {@code ChunkProviderCelestial}.  It uses {@link Random}, not
 * modern noise classes, because the old provider seeded five octave groups in this
 * precise order.
 */
final class LegacyOctaveNoise {
    private final Improved[] octaves;

    LegacyOctaveNoise(Random random, int octaveCount) {
        this.octaves = new Improved[octaveCount];
        for (int index = 0; index < octaveCount; index++) {
            this.octaves[index] = new Improved(random);
        }
    }

    double[] sample3d(double[] target, int x, int y, int z, int xSize, int ySize, int zSize,
                      double xScale, double yScale, double zScale) {
        int size = xSize * ySize * zSize;
        if (target == null || target.length != size) {
            target = new double[size];
        } else {
            java.util.Arrays.fill(target, 0.0D);
        }

        double octaveScale = 1.0D;
        for (Improved octave : octaves) {
            // NoiseGeneratorOctaves scales the absolute grid origin as well
            // as the distance between samples.  Scaling only the per-sample
            // step makes the last point in one chunk differ from the first
            // point in the next chunk (for example, x + 4 * 684.412 vs
            // (x + 4) * 684.412), producing visible vertical chunk tears.
            double sampleX = wrapCoordinate(x * xScale * octaveScale);
            double sampleY = y * yScale * octaveScale;
            double sampleZ = wrapCoordinate(z * zScale * octaveScale);
            octave.add3d(target, sampleX, sampleY, sampleZ, xSize, ySize, zSize,
                    xScale * octaveScale, yScale * octaveScale, zScale * octaveScale,
                    octaveScale);
            octaveScale *= 0.5D;
        }
        return target;
    }

    double[] sample2d(double[] target, int x, int z, int xSize, int zSize,
                      double xScale, double zScale, double outputScale) {
        int size = xSize * zSize;
        if (target == null || target.length != size) {
            target = new double[size];
        } else {
            java.util.Arrays.fill(target, 0.0D);
        }

        double octaveScale = 1.0D;
        for (Improved octave : octaves) {
            double sampleX = wrapCoordinate(x * xScale * octaveScale);
            double sampleY = 10.0D * octaveScale;
            double sampleZ = wrapCoordinate(z * zScale * octaveScale);
            octave.add3d(target, sampleX, sampleY, sampleZ, xSize, 1, zSize,
                    xScale * octaveScale, 1.0D, zScale * octaveScale,
                    outputScale * octaveScale);
            octaveScale *= 0.5D;
        }
        return target;
    }

    /** Matches the old octave sampler's 2^24 block-coordinate wrap. */
    private static double wrapCoordinate(double coordinate) {
        long floor = (long) coordinate;
        if (coordinate < floor) {
            floor--;
        }
        double fraction = coordinate - floor;
        return fraction + floor % 16_777_216L;
    }

    private static final class Improved {
        private final int[] permutations = new int[512];
        private final double xOffset;
        private final double yOffset;
        private final double zOffset;

        private Improved(Random random) {
            this.xOffset = random.nextDouble() * 256.0D;
            this.yOffset = random.nextDouble() * 256.0D;
            this.zOffset = random.nextDouble() * 256.0D;
            for (int index = 0; index < 256; index++) {
                this.permutations[index] = index;
            }
            for (int index = 0; index < 256; index++) {
                int swap = random.nextInt(256 - index) + index;
                int value = this.permutations[index];
                this.permutations[index] = this.permutations[swap];
                this.permutations[swap] = value;
                this.permutations[index + 256] = this.permutations[index];
            }
        }

        private void add3d(double[] target, double x, double y, double z, int xSize, int ySize, int zSize,
                           double xScale, double yScale, double zScale, double octaveScale) {
            int index = 0;
            double amplitude = 1.0D / octaveScale;
            for (int localX = 0; localX < xSize; localX++) {
                double sampleX = x + localX * xScale + this.xOffset;
                for (int localZ = 0; localZ < zSize; localZ++) {
                    double sampleZ = z + localZ * zScale + this.zOffset;
                    for (int localY = 0; localY < ySize; localY++) {
                        double sampleY = y + localY * yScale + this.yOffset;
                        target[index++] += sample(sampleX, sampleY, sampleZ) * amplitude;
                    }
                }
            }
        }

        private double sample(double x, double y, double z) {
            int blockX = floor(x);
            int blockY = floor(y);
            int blockZ = floor(z);
            int hashX = blockX & 255;
            int hashY = blockY & 255;
            int hashZ = blockZ & 255;
            x -= blockX;
            y -= blockY;
            z -= blockZ;
            double fadeX = fade(x);
            double fadeY = fade(y);
            double fadeZ = fade(z);
            int a = permutations[hashX] + hashY;
            int aa = permutations[a] + hashZ;
            int ab = permutations[a + 1] + hashZ;
            int b = permutations[hashX + 1] + hashY;
            int ba = permutations[b] + hashZ;
            int bb = permutations[b + 1] + hashZ;
            return lerp(fadeZ,
                    lerp(fadeY, lerp(fadeX, grad(permutations[aa], x, y, z), grad(permutations[ba], x - 1.0D, y, z)),
                            lerp(fadeX, grad(permutations[ab], x, y - 1.0D, z), grad(permutations[bb], x - 1.0D, y - 1.0D, z))),
                    lerp(fadeY, lerp(fadeX, grad(permutations[aa + 1], x, y, z - 1.0D), grad(permutations[ba + 1], x - 1.0D, y, z - 1.0D)),
                            lerp(fadeX, grad(permutations[ab + 1], x, y - 1.0D, z - 1.0D), grad(permutations[bb + 1], x - 1.0D, y - 1.0D, z - 1.0D))));
        }

        private static int floor(double value) {
            int integer = (int) value;
            return value < integer ? integer - 1 : integer;
        }

        private static double fade(double value) {
            return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D);
        }

        private static double lerp(double amount, double first, double second) {
            return first + amount * (second - first);
        }

        private static double grad(int hash, double x, double y, double z) {
            int selector = hash & 15;
            double first = selector < 8 ? x : y;
            double second = selector < 4 ? y : (selector == 12 || selector == 14 ? x : z);
            return ((selector & 1) == 0 ? first : -first) + ((selector & 2) == 0 ? second : -second);
        }
    }
}

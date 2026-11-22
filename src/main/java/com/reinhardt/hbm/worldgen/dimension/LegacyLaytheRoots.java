package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/** Literal buffer-level port of Laythe's {@code MapGenRoots}. */
final class LegacyLaytheRoots {
    private static final int RANGE = 8;

    private LegacyLaytheRoots() {
    }

    static void carve(ChunkAccess target, long worldSeed, CelestialBiomeSource biomeSource) {
        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();
        for (int sourceX = targetPos.x - RANGE; sourceX <= targetPos.x + RANGE; sourceX++) {
            for (int sourceZ = targetPos.z - RANGE; sourceZ <= targetPos.z + RANGE; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                generateSource(target, random, sourceX, sourceZ, biomeSource);
            }
        }
    }

    private static void generateSource(ChunkAccess target, Random random, int sourceX, int sourceZ,
                                       CelestialBiomeSource biomeSource) {
        int count = random.nextInt(random.nextInt(random.nextInt(15) + 1) + 1);
        if (random.nextInt(7) != 0) {
            count = 0;
        }
        for (int index = 0; index < count; index++) {
            double x = sourceX * 16.0D + random.nextInt(16);
            double y = random.nextInt(random.nextInt(120) + 8);
            double z = sourceZ * 16.0D + random.nextInt(16);
            int branches = 1;
            if (random.nextInt(4) == 0) {
                build(target, random.nextLong(), x, y, z, 1.0F + random.nextFloat() * 6.0F,
                        0.0F, 0.0F, -1, -1, 0.5D, biomeSource);
                branches += random.nextInt(4);
            }
            for (int branch = 0; branch < branches; branch++) {
                float yaw = random.nextFloat() * (float) Math.PI * 2.0F;
                float pitch = (random.nextFloat() - 0.5F) * 2.0F / 16.0F;
                float size = random.nextFloat() * 0.5F + random.nextFloat();
                if (random.nextInt(10) == 0) {
                    size *= random.nextFloat() * random.nextFloat() * 2.5F + 1.0F;
                }
                build(target, random.nextLong(), x, y, z, size, yaw, pitch, 0, 0, 2.25D, biomeSource);
            }
        }
    }

    private static void build(ChunkAccess target, long seed, double x, double y, double z, float size,
                              float yaw, float pitch, int currentStep, int totalSteps, double verticalScale,
                              CelestialBiomeSource biomeSource) {
        ChunkPos chunkPos = target.getPos();
        double centerX = chunkPos.getMinBlockX() + 8.0D;
        double centerZ = chunkPos.getMinBlockZ() + 8.0D;
        float yawVelocity = 0.0F;
        float pitchVelocity = 0.0F;
        Random random = new Random(seed);
        if (totalSteps <= 0) {
            int span = RANGE * 16 - 16;
            totalSteps = span - random.nextInt(span / 4);
        }
        boolean terminal = false;
        if (currentStep == -1) {
            currentStep = totalSteps / 2;
            terminal = true;
        }
        int splitAt = random.nextInt(totalSteps / 2) + totalSteps / 4;
        boolean smoothPitch = random.nextInt(6) == 0;

        for (; currentStep < totalSteps; currentStep++) {
            double horizontalRadius = 1.5D + Math.sin((double) currentStep * Math.PI / totalSteps) * size;
            double verticalRadius = horizontalRadius * verticalScale;
            float cosine = (float) Math.cos(pitch);
            float sine = (float) Math.sin(pitch);
            x += Math.cos(yaw) * cosine;
            y += sine;
            z += Math.sin(yaw) * cosine;
            pitch *= smoothPitch ? 0.92F : 0.7F;
            pitch += pitchVelocity * 0.1F;
            yaw += yawVelocity * 0.1F;
            pitchVelocity *= 0.9F;
            yawVelocity *= 0.75F;
            pitchVelocity += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
            yawVelocity += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;

            if (!terminal && currentStep == splitAt && size > 1.0F && totalSteps > 0) {
                build(target, random.nextLong(), x, y, z, random.nextFloat() * 0.25F + 0.5F,
                        yaw - (float) Math.PI / 2.0F, pitch / 3.0F, currentStep, totalSteps, 1.0D, biomeSource);
                build(target, random.nextLong(), x, y, z, random.nextFloat() * 0.25F + 0.5F,
                        yaw + (float) Math.PI / 2.0F, pitch / 3.0F, currentStep, totalSteps, 1.0D, biomeSource);
                return;
            }
            if (!terminal && random.nextInt(4) == 0) {
                continue;
            }

            double deltaX = x - centerX;
            double deltaZ = z - centerZ;
            double remaining = totalSteps - currentStep;
            double maximum = size + 18.0F;
            if (deltaX * deltaX + deltaZ * deltaZ - remaining * remaining > maximum * maximum) {
                return;
            }
            if (x < centerX - 16.0D - horizontalRadius * 2.0D || z < centerZ - 16.0D - horizontalRadius * 2.0D
                    || x > centerX + 16.0D + horizontalRadius * 2.0D || z > centerZ + 16.0D + horizontalRadius * 2.0D) {
                continue;
            }

            int minX = Math.max(0, floor(x - horizontalRadius) - chunkPos.getMinBlockX() - 1);
            int maxX = Math.min(16, floor(x + horizontalRadius) - chunkPos.getMinBlockX() + 1);
            int minY = Math.max(1, floor(y - verticalRadius) - 1);
            int maxY = Math.min(248, floor(y + verticalRadius) + 1);
            int minZ = Math.max(0, floor(z - horizontalRadius) - chunkPos.getMinBlockZ() - 1);
            int maxZ = Math.min(16, floor(z + horizontalRadius) - chunkPos.getMinBlockZ() + 1);
            if (containsWater(target, chunkPos, minX, maxX, minY, maxY, minZ, maxZ)) {
                continue;
            }

            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int localX = minX; localX < maxX; localX++) {
                double normalizedX = (chunkPos.getMinBlockX() + localX + 0.5D - x) / horizontalRadius;
                for (int localZ = minZ; localZ < maxZ; localZ++) {
                    double normalizedZ = (chunkPos.getMinBlockZ() + localZ + 0.5D - z) / horizontalRadius;
                    if (normalizedX * normalizedX + normalizedZ * normalizedZ >= 1.0D) {
                        continue;
                    }
                    boolean foundTop = false;
                    for (int sourceY = maxY - 1; sourceY >= minY; sourceY--) {
                        double normalizedY = (sourceY + 0.5D - y) / verticalRadius;
                        if (normalizedY <= -0.7D || normalizedX * normalizedX + normalizedY * normalizedY + normalizedZ * normalizedZ >= 1.0D) {
                            continue;
                        }
                        int worldX = chunkPos.getMinBlockX() + localX;
                        int worldZ = chunkPos.getMinBlockZ() + localZ;
                        // The source's block index begins one Y above l3.
                        int actualY = sourceY + 1;
                        BlockState state = target.getBlockState(pos.set(worldX, actualY, worldZ));
                        if (state.is(top(biomeSource, worldX, worldZ).getBlock())) {
                            foundTop = true;
                        }
                        if (state.is(Blocks.STONE)) {
                            if (sourceY < 10) {
                                target.setBlockState(pos, Blocks.OBSIDIAN.defaultBlockState(), false);
                            } else {
                                target.setBlockState(pos, HbmBlocks.LAYTHE_ROOT.get().defaultBlockState(), false);
                                // MapGenRoots checks index + 1 (above the
                                // current source index), not the normal cave
                                // generator's index - 1.
                                if (foundTop && target.getBlockState(pos.set(worldX, actualY + 1, worldZ))
                                        .is(filler(biomeSource, worldX, worldZ).getBlock())) {
                                    target.setBlockState(pos, Blocks.GRASS_BLOCK.defaultBlockState(), false);
                                }
                            }
                        }
                    }
                }
            }
            if (terminal) {
                break;
            }
        }
    }

    private static boolean containsWater(ChunkAccess chunk, ChunkPos pos, int minX, int maxX, int minY, int maxY,
                                         int minZ, int maxZ) {
        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        for (int localX = minX; localX < maxX; localX++) {
            for (int localZ = minZ; localZ < maxZ; localZ++) {
                for (int y = maxY + 1; y >= minY - 1; y--) {
                    if (chunk.getBlockState(blockPos.set(pos.getMinBlockX() + localX, y, pos.getMinBlockZ() + localZ)).is(Blocks.WATER)) {
                        return true;
                    }
                    if (y != minY - 1 && localX != minX && localX != maxX - 1 && localZ != minZ && localZ != maxZ - 1) {
                        y = minY;
                    }
                }
            }
        }
        return false;
    }

    private static BlockState top(CelestialBiomeSource source, int x, int z) {
        return source != null && source.legacyDetailBiomeIndex(x, z) == 2
                ? Blocks.SNOW_BLOCK.defaultBlockState() : HbmBlocks.LAYTHE_SILT.get().defaultBlockState();
    }

    private static BlockState filler(CelestialBiomeSource source, int x, int z) {
        return source != null && source.legacyDetailBiomeIndex(x, z) == 2
                ? Blocks.ICE.defaultBlockState() : HbmBlocks.LAYTHE_SILT.get().defaultBlockState();
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}

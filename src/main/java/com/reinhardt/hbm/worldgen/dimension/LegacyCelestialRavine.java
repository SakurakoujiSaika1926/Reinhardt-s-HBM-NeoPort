package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/** Literal port of the space branch's {@code MapgenRavineButBased}. */
final class LegacyCelestialRavine {
    private static final int RANGE = 8;

    private LegacyCelestialRavine() {
    }

    static void carve(ChunkAccess target, long worldSeed, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource) {
        RavineConfig config = RavineConfig.forProfile(profile);
        if (config == null) {
            return;
        }
        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();
        for (int sourceX = targetPos.x - RANGE; sourceX <= targetPos.x + RANGE; sourceX++) {
            for (int sourceZ = targetPos.z - RANGE; sourceZ <= targetPos.z + RANGE; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                generateSource(target, random, sourceX, sourceZ, profile, biomeSource, config);
            }
        }
    }

    private static void generateSource(ChunkAccess target, Random random, int sourceX, int sourceZ,
                                       CelestialTerrainProfile profile, CelestialBiomeSource biomeSource,
                                       RavineConfig config) {
        if (random.nextInt(config.frequency) != 0) {
            return;
        }
        double x = sourceX * 16.0D + random.nextInt(16);
        double y = random.nextInt(random.nextInt(config.yMin) + 8) + 20;
        double z = sourceZ * 16.0D + random.nextInt(16);
        float rotation = random.nextFloat() * (float) Math.PI * 2.0F;
        float smallRandom = (random.nextFloat() - 0.5F) * 2.0F / 8.0F;
        float bigRandom = (random.nextFloat() * 2.0F + random.nextFloat()) * 2.0F;
        build(target, random.nextLong(), x, y, z, bigRandom, rotation, smallRandom, profile, biomeSource, config);
    }

    private static void build(ChunkAccess target, long seed, double x, double y, double z, float breadth, float rotation,
                              float slope, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource,
                              RavineConfig config) {
        Random random = new Random(seed);
        ChunkPos chunkPos = target.getPos();
        double centerX = chunkPos.getMinBlockX() + 8.0D;
        double centerZ = chunkPos.getMinBlockZ() + 8.0D;
        int totalSteps = RANGE * 16 - 16;
        totalSteps -= random.nextInt(totalSteps / 4);
        // MapgenRavineButBased invokes its builder with from = 0, to = 0.
        // The old -1 sentinel branch is therefore never taken for these
        // celestial ravines: start at the first step and keep progressing.
        int currentStep = 0;
        float rotationVelocity = 0.0F;
        float slopeVelocity = 0.0F;
        float[] strata = new float[256];
        float stratum = 1.0F;
        for (int index = 0; index < 256; index++) {
            if (index == 0 || random.nextInt(config.strataFrequency) == 0) {
                stratum = 1.0F + random.nextFloat() * random.nextFloat() * config.strataScale;
            }
            strata[index] = stratum * stratum;
        }

        for (; currentStep < totalSteps; currentStep++) {
            double horizontalRadius = 1.5D + Math.sin(currentStep * Math.PI / totalSteps) * breadth;
            double verticalRadius = horizontalRadius * config.height;
            horizontalRadius *= random.nextFloat() * 0.25D + 0.75D;
            verticalRadius *= random.nextFloat() * 0.25D + 0.75D;
            float cosine = (float) Math.cos(slope);
            float sine = (float) Math.sin(slope);
            x += Math.cos(rotation) * cosine;
            y += sine;
            z += Math.sin(rotation) * cosine;
            slope *= 0.7F;
            slope += slopeVelocity * 0.05F;
            rotation += rotationVelocity * 0.05F;
            slopeVelocity *= 0.8F;
            rotationVelocity *= 0.5F;
            slopeVelocity += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
            rotationVelocity += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;

            // Preserve the legacy 75% per-step carving branch.  This random
            // call is deliberately made after motion has advanced.
            if (random.nextInt(4) == 0) {
                continue;
            }
            double deltaX = x - centerX;
            double deltaZ = z - centerZ;
            double remaining = totalSteps - currentStep;
            double maximum = breadth + 18.0F;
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

            boolean underwater = containsVanillaWater(target, chunkPos, minX, maxX, minY, maxY, minZ, maxZ);
            if (underwater && !config.allowUnderwater) {
                continue;
            }
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int localX = minX; localX < maxX; localX++) {
                double normalizedX = (chunkPos.getMinBlockX() + localX + 0.5D - x) / horizontalRadius;
                for (int localZ = minZ; localZ < maxZ; localZ++) {
                    double normalizedZ = (chunkPos.getMinBlockZ() + localZ + 0.5D - z) / horizontalRadius;
                    if (normalizedX * normalizedX + normalizedZ * normalizedZ >= config.width) {
                        continue;
                    }
                    boolean foundTop = false;
                    for (int sourceY = maxY - 1; sourceY >= minY; sourceY--) {
                        double normalizedY = (sourceY + 0.5D - y) / verticalRadius;
                        if ((normalizedX * normalizedX + normalizedZ * normalizedZ) * strata[sourceY]
                                + normalizedY * normalizedY / config.taper < config.width) {
                            // The legacy array index begins at maxY while the
                            // passed y begins at maxY-1. Preserve that one-Y
                            // offset rather than normalising the loop.
                            int actualY = sourceY + 1;
                            int worldX = chunkPos.getMinBlockX() + localX;
                            int worldZ = chunkPos.getMinBlockZ() + localZ;
                            BlockState current = target.getBlockState(pos.set(worldX, actualY, worldZ));
                            if (isTop(current, profile, biomeSource, worldX, worldZ)) {
                                foundTop = true;
                            }
                            if (isDiggable(current, profile, biomeSource, worldX, worldZ)) {
                                if (sourceY < 10) {
                                    target.setBlockState(pos, underwater ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.LAVA.defaultBlockState(), false);
                                } else {
                                    target.setBlockState(pos, underwater && sourceY < 62
                                            ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), false);
                                    if (foundTop && isFiller(target.getBlockState(pos.set(worldX, actualY - 1, worldZ)), profile, biomeSource, worldX, worldZ)) {
                                        target.setBlockState(pos, top(profile, biomeSource, worldX, worldZ), false);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean containsVanillaWater(ChunkAccess chunk, ChunkPos chunkPos, int minX, int maxX, int minY, int maxY,
                                                int minZ, int maxZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = minX; localX < maxX; localX++) {
            for (int localZ = minZ; localZ < maxZ; localZ++) {
                for (int y = maxY + 1; y >= minY - 1; y--) {
                    if (chunk.getBlockState(pos.set(chunkPos.getMinBlockX() + localX, y, chunkPos.getMinBlockZ() + localZ)).is(Blocks.WATER)) {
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

    private static boolean isDiggable(BlockState state, CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        return switch (profile) {
            case MUN -> state.is(HbmBlocks.MOON_ROCK.get()) || state.is(HbmBlocks.MOON_TURF.get());
            case MOHO -> state.is(HbmBlocks.MOHO_STONE.get()) || state.is(HbmBlocks.MOHO_REGOLITH.get()) || state.is(HbmBlocks.BASALT.get());
            case LAYTHE -> state.is(Blocks.STONE) || state.is(HbmBlocks.LAYTHE_SILT.get())
                    || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.ICE);
            case THATMO -> state.is(HbmBlocks.SELLAFIELD_SLAKED.get()) || state.is(Blocks.SNOW_BLOCK);
            default -> false;
        };
    }

    private static boolean isTop(BlockState state, CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        return state.is(top(profile, source, x, z).getBlock());
    }

    private static boolean isFiller(BlockState state, CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        return state.is(filler(profile, source, x, z).getBlock());
    }

    private static BlockState top(CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        return switch (profile) {
            case MUN -> HbmBlocks.MOON_TURF.get().defaultBlockState();
            case MOHO -> source != null && source.legacyDetailBiomeIndex(x, z) == 1
                    ? HbmBlocks.BASALT.get().defaultBlockState() : HbmBlocks.MOHO_REGOLITH.get().defaultBlockState();
            case LAYTHE -> source != null && source.legacyDetailBiomeIndex(x, z) == 2
                    ? Blocks.SNOW_BLOCK.defaultBlockState() : HbmBlocks.LAYTHE_SILT.get().defaultBlockState();
            case THATMO -> Blocks.SNOW_BLOCK.defaultBlockState();
            default -> Blocks.AIR.defaultBlockState();
        };
    }

    private static BlockState filler(CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        return switch (profile) {
            case MUN -> HbmBlocks.MOON_ROCK.get().defaultBlockState();
            case MOHO -> top(profile, source, x, z);
            case LAYTHE -> source != null && source.legacyDetailBiomeIndex(x, z) == 2
                    ? Blocks.ICE.defaultBlockState() : HbmBlocks.LAYTHE_SILT.get().defaultBlockState();
            case THATMO -> Blocks.SNOW_BLOCK.defaultBlockState();
            default -> Blocks.AIR.defaultBlockState();
        };
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private record RavineConfig(int yMin, int frequency, int strataFrequency, float strataScale,
                                double taper, double width, boolean allowUnderwater, double height) {
        private static final RavineConfig DEFAULT = new RavineConfig(40, 50, 3, 1.0F, 6.0D, 1.0D, false, 3.0D);
        private static final RavineConfig LAYTHE = new RavineConfig(32, 20, 3, 8.0F, 8.0D, 16.0D, true, 5.0D);

        private static RavineConfig forProfile(CelestialTerrainProfile profile) {
            return switch (profile) {
                case MUN, MOHO, THATMO -> DEFAULT;
                case LAYTHE -> LAYTHE;
                default -> null;
            };
        }
    }
}

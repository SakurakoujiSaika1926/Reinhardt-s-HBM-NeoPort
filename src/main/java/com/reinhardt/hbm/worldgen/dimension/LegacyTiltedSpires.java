package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/** Literal buffer-generation port of 1.7.10 {@code MapGenTiltedSpires}. */
final class LegacyTiltedSpires {
    private static final int RANGE = 4;

    private LegacyTiltedSpires() {
    }

    static void carve(ChunkAccess target, long worldSeed, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource) {
        SpireConfig config = configFor(target, profile, biomeSource);
        if (config == null) {
            return;
        }

        // MapGenTiltedSpires initializes this sampler once when its world
        // reference changes, before MapGenBase reseeds the mapgen stream.
        Random setup = new Random(worldSeed + 69L);
        LegacyDoublePerlinNoise noise = LegacyDoublePerlinNoise.create(new Random(setup.nextLong()), -8, 1.0D, 2.0D);
        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();

        for (int sourceX = targetPos.x - RANGE; sourceX <= targetPos.x + RANGE; sourceX++) {
            for (int sourceZ = targetPos.z - RANGE; sourceZ <= targetPos.z + RANGE; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                carveSource(target, targetPos, random, noise, sourceX, sourceZ, config);
            }
        }
    }

    private static void carveSource(ChunkAccess target, ChunkPos targetPos, Random random, LegacyDoublePerlinNoise noise,
                                    int sourceX, int sourceZ, SpireConfig config) {
        int chance = noise.sample(sourceX * 16.0D, 0.0D, sourceZ * 16.0D) > config.threshold
                ? config.chanceHigh : config.chanceLow;
        if (random.nextInt(chance) != Math.abs(sourceX) % chance
                || random.nextInt(chance) != Math.abs(sourceZ) % chance) {
            return;
        }

        float coneRadius = random.nextInt(config.maxSize - config.minSize) + config.minSize;
        float stretch = 1.0F / (random.nextFloat() * random.nextFloat() * (config.maxPoint - config.minPoint) + config.minPoint);
        float direction = random.nextFloat() * (float) Math.PI * 2.0F;
        float tilt = random.nextFloat() * (config.maxTilt - config.minTilt) + config.minTilt;
        if (config.curve) {
            tilt *= 0.01F;
        }

        int relativeChunkX = -sourceX + targetPos.x;
        int relativeChunkZ = -sourceZ + targetPos.z;
        float tiltX = (float) Math.cos(direction) * tilt;
        float tiltZ = (float) Math.sin(direction) * tilt;
        int offsetX = (int) (tiltX * (config.curve ? 800 : 8));
        int offsetZ = (int) (tiltZ * (config.curve ? 800 : 8));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int localX = 15; localX >= 0; localX--) {
            for (int localZ = 15; localZ >= 0; localZ--) {
                int placedDepth = 0;
                int worldX = targetPos.getMinBlockX() + localX;
                int worldZ = targetPos.getMinBlockZ() + localZ;
                for (int y = config.mid + 63; y >= 0; y--) {
                    BlockState existing = target.getBlockState(pos.set(worldX, y, worldZ));
                    // The 1.7.10 implementation continues through every
                    // non-opaque state, including water, then stops at the
                    // first opaque voxel.
                    if (existing.canOcclude()) {
                        break;
                    }

                    int x = relativeChunkX * 16 + localX - offsetX;
                    int z = relativeChunkZ * 16 + localZ - offsetZ;
                    int yOffset = y - config.mid;
                    float factor = yOffset;
                    if (config.curve) {
                        factor *= factor;
                    }
                    x += tiltX * factor;
                    z += tiltZ * factor;

                    float radiusSquared = coneRadius - yOffset * stretch;
                    float distanceSquared = x * x + z * z;
                    if (radiusSquared > 0.0F) {
                        radiusSquared *= radiusSquared;
                    }
                    if (distanceSquared < radiusSquared) {
                        target.setBlockState(pos.set(worldX, y, worldZ), config.rock, false);
                        if (placedDepth == 1) {
                            target.setBlockState(pos.set(worldX, y + 1, worldZ), config.regolith, false);
                        }
                        placedDepth++;
                    } else if (placedDepth > 0) {
                        break;
                    }
                }
            }
        }
    }

    private static SpireConfig configFor(ChunkAccess target, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource) {
        return switch (profile) {
            case IKE -> new SpireConfig(6, 6, -1.0F, 6, 16, 0.5F, 4.0F, 0.2F, 2.5F, false, 86,
                    HbmBlocks.IKE_STONE.get().defaultBlockState(), HbmBlocks.IKE_REGOLITH.get().defaultBlockState());
            case LAYTHE -> {
                boolean polar = biomeSource != null && biomeSource.legacyBiomeIndex(
                        target.getPos().getMinBlockX(), target.getPos().getMinBlockZ()) == 2;
                yield polar
                        ? new SpireConfig(2, 14, 0.5F, 6, 16, 0.5F, 6.0F, 0.2F, 3.5F, true, 64,
                        Blocks.PACKED_ICE.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState())
                        : new SpireConfig(2, 14, 0.5F, 6, 16, 0.5F, 6.0F, 0.2F, 3.5F, true, 64,
                        Blocks.STONE.defaultBlockState(), HbmBlocks.LAYTHE_SILT.get().defaultBlockState());
            }
            default -> null;
        };
    }

    private record SpireConfig(int chanceHigh, int chanceLow, float threshold, int minSize, int maxSize,
                               float minPoint, float maxPoint, float minTilt, float maxTilt, boolean curve, int mid,
                               BlockState rock, BlockState regolith) {
    }
}

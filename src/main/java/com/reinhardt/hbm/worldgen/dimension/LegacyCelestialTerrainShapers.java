package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/**
 * Direct ports of celestial primer shapers which are neither caves nor ore
 * decorators.  Duna's plateau runs before the biome surface pass; Moho and
 * Eve run after it, matching the source chunk providers' ordering.
 */
final class LegacyCelestialTerrainShapers {
    private LegacyCelestialTerrainShapers() {
    }

    static void beforeSurface(ChunkAccess chunk, long legacySeed, CelestialTerrainProfile profile,
                              CelestialBiomeSource biomeSource) {
        if (profile == CelestialTerrainProfile.DUNA && biomeSource != null) {
            plateau(chunk, legacySeed, biomeSource, 3,
                    HbmBlocks.DUNA_ROCK.get().defaultBlockState(),
                    HbmBlocks.DUNA_SANDS.get().defaultBlockState(),
                    HbmBlocks.DUNA_SANDS.get().defaultBlockState(),
                    0.05D, 12, 6, 2);
        }
    }

    static void afterSurface(ChunkAccess chunk, long worldSeed, CelestialTerrainProfile profile,
                             CelestialBiomeSource biomeSource) {
        if (biomeSource == null) {
            return;
        }
        switch (profile) {
            case EVE -> {
                // ChunkProviderEve: cracks first, then ocean plates.
                eveCracks(chunk, worldSeed, biomeSource);
                voronoiPlates(chunk, worldSeed, biomeSource, 1,
                        profile.sea(), HbmBlocks.EVE_ROCK.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(),
                        72, 2.0D, 57, 35, 2.0D);
            }
            case MOHO -> {
                // ChunkProviderMoho: lava-sea plates first, then plateaus.
                voronoiPlates(chunk, worldSeed, biomeSource, 2,
                        Blocks.LAVA.defaultBlockState(), HbmBlocks.MOHO_STONE.get().defaultBlockState(), HbmBlocks.MOHO_STONE.get().defaultBlockState(),
                        27, 0.5D, 62, 25, 2.0D);
                plateau(chunk, worldSeed, biomeSource, 3,
                        HbmBlocks.MOHO_STONE.get().defaultBlockState(),
                        HbmBlocks.MOHO_REGOLITH.get().defaultBlockState(), Blocks.LAVA.defaultBlockState(),
                        0.03D, 6, 2, 2);
            }
            default -> {
                // No non-carver shaper for this source provider.
            }
        }
    }

    /** Literal port of {@code MapGenPlateau}. */
    private static void plateau(ChunkAccess chunk, long worldSeed, CelestialBiomeSource biomeSource, int biomeId,
                                BlockState stone, BlockState surfaceRock, BlockState fill,
                                double noiseScale, int maxAddition, int stepHeight, int topsoilThickness) {
        LegacyNoiseGeneratorPerlin noise = new LegacyNoiseGeneratorPerlin(new Random(worldSeed), 4);
        ChunkPos chunkPos = chunk.getPos();
        int[][] tops = new int[16][16];
        int[][] bases = new int[16][16];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldX = chunkPos.getMinBlockX() + localX;
                int worldZ = chunkPos.getMinBlockZ() + localZ;
                int base = surfaceHeight(chunk, worldX, worldZ, pos);
                bases[localX][localZ] = base;
                int addition = (int) (((noise.noise(worldX * noiseScale, worldZ * noiseScale) + 1.0D) / 2.0D) * maxAddition);
                tops[localX][localZ] = base + (addition / stepHeight) * stepHeight;
            }
        }

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldX = chunkPos.getMinBlockX() + localX;
                int worldZ = chunkPos.getMinBlockZ() + localZ;
                if (biomeSource.legacyDetailBiomeIndex(worldX, worldZ) != biomeId) {
                    continue;
                }
                int base = bases[localX][localZ];
                int top = tops[localX][localZ];
                for (int y = base + 1; y < 256; y++) {
                    if (y < top - topsoilThickness) {
                        chunk.setBlockState(pos.set(worldX, y, worldZ), stone, false);
                    } else if (y < top) {
                        boolean sameLeft = localX - 1 < 0 || tops[localX - 1][localZ] == top;
                        boolean sameRight = localX + 1 >= 16 || tops[localX + 1][localZ] == top;
                        boolean sameFront = localZ - 1 < 0 || tops[localX][localZ - 1] == top;
                        boolean sameBack = localZ + 1 >= 16 || tops[localX][localZ + 1] == top;
                        BlockState selected = y == top - 1 && sameLeft && sameRight && sameFront && sameBack ? fill : surfaceRock;
                        chunk.setBlockState(pos.set(worldX, y, worldZ), selected, false);
                    } else {
                        chunk.setBlockState(pos.set(worldX, y, worldZ), Blocks.AIR.defaultBlockState(), false);
                    }
                }
            }
        }
    }

    /** Literal port of {@code MapGenVNoise}. */
    private static void voronoiPlates(ChunkAccess chunk, long worldSeed, CelestialBiomeSource biomeSource, int biomeId,
                                      BlockState fluid, BlockState rock, BlockState surface,
                                      int cellSize, double crackSize, int plateStartY, int plateThickness, double exponent) {
        ChunkPos chunkPos = chunk.getPos();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldX = chunkPos.getMinBlockX() + localX;
                int worldZ = chunkPos.getMinBlockZ() + localZ;
                if (biomeSource.legacyDetailBiomeIndex(worldX, worldZ) != biomeId) {
                    continue;
                }
                double nearest = Double.MAX_VALUE;
                double nextNearest = Double.MAX_VALUE;
                int cellX = worldX / cellSize;
                int cellZ = worldZ / cellSize;
                for (int offsetX = -2; offsetX <= 2; offsetX++) {
                    for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                        double[] center = cellCenter(cellX + offsetX, cellZ + offsetZ, worldSeed, cellSize);
                        double deltaX = worldX - center[0];
                        double deltaZ = worldZ - center[1];
                        double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
                        if (distance < nearest) {
                            nextNearest = nearest;
                            nearest = distance;
                        } else if (distance < nextNearest) {
                            nextNearest = distance;
                        }
                    }
                }
                double edge = nextNearest - nearest;
                if (edge <= crackSize) {
                    continue;
                }
                double alpha = Math.max(0.0D, Math.min(1.0D, (edge - crackSize) / (cellSize - crackSize)));
                int top = plateStartY + (int) (plateThickness * Math.pow(alpha, exponent));
                for (int y = plateStartY; y < top && y < 256; y++) {
                    BlockState previous = chunk.getBlockState(pos.set(worldX, y, worldZ));
                    if (previous.isAir() || previous.is(fluid.getBlock())) {
                        chunk.setBlockState(pos, rock, false);
                    }
                }
                if (top > plateStartY) {
                    chunk.setBlockState(pos.set(worldX, top - 1, worldZ), surface, false);
                }
            }
        }
    }

    /** Literal port of {@code ChunkProviderEve#generateCracks}. */
    private static void eveCracks(ChunkAccess chunk, long worldSeed, CelestialBiomeSource biomeSource) {
        LegacyNoiseGeneratorPerlin crackNoise = new LegacyNoiseGeneratorPerlin(new Random(worldSeed), 4);
        ChunkPos chunkPos = chunk.getPos();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldX = chunkPos.getMinBlockX() + localX;
                int worldZ = chunkPos.getMinBlockZ() + localZ;
                if (biomeSource.legacyDetailBiomeIndex(worldX, worldZ) != 3
                        || crackNoise.noise(worldX * 0.3D, worldZ * 0.3D) <= 0.9D) {
                    continue;
                }
                int bedrockY = -1;
                for (int y = 0; y < 256; y++) {
                    pos.set(worldX, y, worldZ);
                    if (chunk.getBlockState(pos).is(Blocks.BEDROCK)) {
                        if (bedrockY == -1) {
                            bedrockY = y;
                        }
                    } else {
                        chunk.setBlockState(pos, Blocks.AIR.defaultBlockState(), false);
                    }
                }
                if (bedrockY != -1) {
                    for (int y = bedrockY + 1; y < Math.min(bedrockY + 10, 256); y++) {
                        chunk.setBlockState(pos.set(worldX, y, worldZ), Blocks.LAVA.defaultBlockState(), false);
                    }
                }
            }
        }
    }

    private static int surfaceHeight(ChunkAccess chunk, int worldX, int worldZ, BlockPos.MutableBlockPos pos) {
        for (int y = 255; y >= 0; y--) {
            if (!chunk.getBlockState(pos.set(worldX, y, worldZ)).isAir()) {
                return y;
            }
        }
        return 0;
    }

    private static double[] cellCenter(int cellX, int cellZ, long worldSeed, int cellSize) {
        long hash = (long) cellX * 341873128712L + (long) cellZ * 132897987541L + worldSeed;
        Random random = new Random(hash);
        double centerX = cellX * (double) cellSize + cellSize / 2.0D + (random.nextDouble() - 0.5D) * cellSize;
        double centerZ = cellZ * (double) cellSize + cellSize / 2.0D + (random.nextDouble() - 0.5D) * cellSize;
        return new double[] {centerX, centerZ};
    }
}

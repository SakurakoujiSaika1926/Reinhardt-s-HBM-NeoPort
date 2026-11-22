package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/**
 * Block-buffer map generators used by the 1.7.10 celestial chunk providers.
 *
 * <p>These are deliberately invoked from the carving phase rather than from
 * decoration.  The old providers ran them after the biome surface pass and
 * before their Forge world-generator ore pass, so their results are part of
 * the chunk primer rather than ordinary placed features.</p>
 */
final class LegacyCelestialCarvers {
    private LegacyCelestialCarvers() {
    }

    static void carve(ChunkAccess chunk, long worldSeed, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource) {
        // Keep each provider's original order: surface-dependent shapers,
        // caves/ravines, then craters and volcanoes.
        switch (profile) {
            case EVE -> {
                LegacyCelestialTerrainShapers.afterSurface(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
            }
            case MUN -> {
                // ChunkProviderMoon: Greg's inherited cave pass and density
                // cave field precede ravines, craters and brine.
                LegacyGregCaves.carve(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialRavine.carve(chunk, worldSeed, profile, biomeSource);
                dimensionalCrater(chunk, worldSeed, 6, 8, 32,
                        HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.MOON_ROCK.get().defaultBlockState());
                dimensionalCrater(chunk, worldSeed, 64, 96, 128,
                        HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.MOON_ROCK.get().defaultBlockState());
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
            }
            case DUNA -> {
                LegacyExperimentalCaves.carveDuna(chunk, worldSeed, biomeSource);
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
            }
            case DRES -> {
                BlockState rock = HbmBlocks.DRES_ROCK.get().defaultBlockState();
                // MapGenVanillaCaves(DRES_ROCK) is deliberately before both
                // crater generators in ChunkProviderDres.
                LegacyVanillaCaves.carve(chunk, worldSeed, profile, biomeSource, rock,
                        Blocks.LAVA.defaultBlockState(), 10);
                dimensionalCrater(chunk, worldSeed, 6, 8, 32, rock, rock);
                dimensionalCrater(chunk, worldSeed, 64, 96, 128, rock, rock);
            }
            case IKE -> {
                // ChunkProviderIke: tilted spires, vanilla cave generator,
                // brine bubble, then the Sellafield terrain crater.  Vanilla
                // caves are audited independently because their 1.7 block
                // predicate only recognizes stone, not Ike's custom rock.
                LegacyTiltedSpires.carve(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
                terrainCrater(chunk, worldSeed, 500,
                        HbmBlocks.SELLAFIELD.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState());
            }
            case MOHO -> {
                LegacyCelestialTerrainShapers.afterSurface(chunk, worldSeed, profile, biomeSource);
                LegacyExperimentalCaves.carveMoho(chunk, worldSeed, biomeSource);
                LegacyCelestialRavine.carve(chunk, worldSeed, profile, biomeSource);
                dimensionalCrater(chunk, worldSeed, 6, 8, 32,
                        HbmBlocks.MOHO_REGOLITH.get().defaultBlockState(), HbmBlocks.MOHO_STONE.get().defaultBlockState());
                dimensionalCrater(chunk, worldSeed, 64, 96, 128,
                        HbmBlocks.MOHO_REGOLITH.get().defaultBlockState(), HbmBlocks.MOHO_STONE.get().defaultBlockState());
                volcano(chunk, worldSeed, 72, 64, 128,
                        HbmBlocks.VOLCANO_CORE.get().defaultBlockState(), HbmBlocks.BASALT.get().defaultBlockState());
            }
            case MINMUS -> {
                LegacyVanillaCaves.carve(chunk, worldSeed, profile, biomeSource,
                        HbmBlocks.MINMUS_STONE.get().defaultBlockState(),
                        HbmBlocks.MINMUS_SMOOTH.get().defaultBlockState(), 10);
                dimensionalCrater(chunk, worldSeed, 5, 6, 24,
                        HbmBlocks.MINMUS_REGOLITH.get().defaultBlockState(), HbmBlocks.MINMUS_STONE.get().defaultBlockState());
                dimensionalCrater(chunk, worldSeed, 96, 64, 128,
                        HbmBlocks.MINMUS_REGOLITH.get().defaultBlockState(), HbmBlocks.MINMUS_STONE.get().defaultBlockState());
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
            }
            case LAYTHE -> {
                // ChunkProviderLaythe: either polar ice spires or curved rock
                // spires, then roots, Greg caves, underwater ravine and oil.
                // Greg cave migration follows as its own exact pass.
                LegacyTiltedSpires.carve(chunk, worldSeed, profile, biomeSource);
                LegacyLaytheRoots.carve(chunk, worldSeed, biomeSource);
                LegacyGregCaves.carve(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialRavine.carve(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
            }
            case THATMO -> {
                LegacyGregCaves.carve(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialRavine.carve(chunk, worldSeed, profile, biomeSource);
                dimensionalCrater(chunk, worldSeed, 6, 8, 32,
                        HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState());
            }
            case TEKTO -> {
                // ChunkProviderTekto checks biomesForGeneration[0], i.e. the
                // coarse biome at the chunk origin, before running its mapgen.
                if (biomeSource != null && biomeSource.legacyBiomeIndex(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ()) == 4) {
                    volcano(chunk, worldSeed, 12, 8, 16,
                            HbmBlocks.GEYSIR_CHLORINE.get().defaultBlockState(), HbmBlocks.VINYL_SAND.get().defaultBlockState());
                }
                LegacyGregCaves.carve(chunk, worldSeed, profile, biomeSource);
                LegacyCelestialBubbles.carve(chunk, worldSeed, profile);
                LegacyBedrockOil.carve(chunk, worldSeed);
            }
            default -> {
                // Duna, Eve, Laythe, Tekto and orbit never instantiate a
                // MapGenCrater in their source providers.
            }
        }
    }

    /** Literal port of {@code com.hbm.dim.mapgen.MapGenCrater}. */
    private static void dimensionalCrater(ChunkAccess target, long worldSeed, int chance, int minSize, int maxSize,
                                          BlockState regolith, BlockState rock) {
        int range = maxSize / 8 + 1;
        visitSources(target, worldSeed, range, (random, sourceX, sourceZ) ->
                carveDimensionalSource(target, random, sourceX, sourceZ, chance, minSize, maxSize, regolith, rock));
    }

    /** Literal port of {@code com.hbm.world.gen.terrain.MapGenCrater} used only by Ike. */
    private static void terrainCrater(ChunkAccess target, long worldSeed, int frequency,
                                      BlockState regolith, BlockState rock) {
        // MapGenBase's untouched default range is eight.  Ike never calls
        // setSize on its terrain MapGenCrater, so changing this would alter
        // which source chunks can affect a target chunk.
        visitSources(target, worldSeed, 8, (random, sourceX, sourceZ) ->
                carveTerrainSource(target, random, sourceX, sourceZ, frequency, regolith, rock));
    }

    /** Literal port of {@code MapGenVolcano}; volcanoes are enabled by the old default config. */
    private static void volcano(ChunkAccess target, long worldSeed, int chance, int minSize, int maxSize,
                                BlockState core, BlockState material) {
        int range = maxSize / 8 + 1;
        visitSources(target, worldSeed, range, (random, sourceX, sourceZ) -> {
            if (random.nextInt(chance) != Math.abs(sourceX) % chance || random.nextInt(chance) != Math.abs(sourceZ) % chance) {
                return;
            }
            double radius = random.nextInt(maxSize - minSize) + minSize;
            buildVolcano(target, random, sourceX, sourceZ, radius, core, material);
        });
    }

    private static void visitSources(ChunkAccess target, long worldSeed, int range, SourceCarver carver) {
        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();

        // MapGenBase.func_151539_a: each candidate source chunk has its own
        // Java Random stream.  This differs from the Forge decoration stream.
        for (int sourceX = targetPos.x - range; sourceX <= targetPos.x + range; sourceX++) {
            for (int sourceZ = targetPos.z - range; sourceZ <= targetPos.z + range; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                carver.carve(random, sourceX, sourceZ);
            }
        }
    }

    private static void carveDimensionalSource(ChunkAccess target, Random random, int sourceX, int sourceZ,
                                               int chance, int minSize, int maxSize, BlockState regolith, BlockState rock) {
        if (random.nextInt(chance) != Math.abs(sourceX) % chance || random.nextInt(chance) != Math.abs(sourceZ) % chance) {
            return;
        }
        double radius = random.nextInt(maxSize - minSize) + minSize;
        carveCrater(target, random, sourceX, sourceZ, radius, false, 254, regolith, rock);
    }

    private static void carveTerrainSource(ChunkAccess target, Random random, int sourceX, int sourceZ,
                                           int frequency, BlockState regolith, BlockState rock) {
        if (random.nextInt(frequency) != 0) {
            return;
        }
        double radius = random.nextInt(64 - 8) + 8;
        carveCrater(target, random, sourceX, sourceZ, radius, true, 127, regolith, rock);
    }

    private static void carveCrater(ChunkAccess target, Random random, int sourceX, int sourceZ, double radius,
                                    boolean quadraticDepth, int maxY, BlockState regolith, BlockState rock) {
        double depth = radius * 0.35D;
        ChunkPos targetPos = target.getPos();
        int relativeChunkX = -sourceX + targetPos.x;
        int relativeChunkZ = -sourceZ + targetPos.z;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int localX = 15; localX >= 0; localX--) {
            for (int localZ = 15; localZ >= 0; localZ--) {
                int y = findSurface(target, localX, localZ, maxY, pos);
                if (y < 0) {
                    continue;
                }

                int relativeX = relativeChunkX * 16 + localX;
                int relativeZ = relativeChunkZ * 16 + localZ;
                double distance = Math.sqrt((double) relativeX * relativeX + (double) relativeZ * relativeZ);
                if (distance - random.nextInt(3) > radius) {
                    continue;
                }

                double ratio = distance / radius;
                double sourceDepth = quadraticDepth
                        ? -ratio * ratio * depth + depth
                        : -ratio * ratio * ratio * ratio * depth + depth;
                int carved = clamp((int) sourceDepth, 0, y - 1);
                int worldX = targetPos.getMinBlockX() + localX;
                int worldZ = targetPos.getMinBlockZ() + localZ;

                for (int index = 0; index < carved; index++) {
                    target.setBlockState(pos.set(worldX, y - index, worldZ), Blocks.AIR.defaultBlockState(), false);
                }

                int fill = Math.min(3, y - carved - 1);
                BlockState fillState = distance + random.nextInt(3) <= radius / 3D ? regolith : rock;
                for (int index = 0; index < fill; index++) {
                    target.setBlockState(pos.set(worldX, y - carved - index, worldZ), fillState, false);
                }
            }
        }
    }

    private static void buildVolcano(ChunkAccess target, Random random, int sourceX, int sourceZ, double radius,
                                     BlockState core, BlockState material) {
        ChunkPos targetPos = target.getPos();
        int relativeChunkX = -sourceX + targetPos.x;
        int relativeChunkZ = -sourceZ + targetPos.z;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 15; localX >= 0; localX--) {
            for (int localZ = 15; localZ >= 0; localZ--) {
                int y = findOpaqueSurface(target, localX, localZ, 254, pos);
                if (y < 0) {
                    continue;
                }
                int relativeX = relativeChunkX * 16 + localX;
                int relativeZ = relativeChunkZ * 16 + localZ;
                double distance = Math.sqrt((double) relativeX * relativeX + (double) relativeZ * relativeZ);
                if (distance - random.nextInt(16) > radius) {
                    continue;
                }
                double xs = distance / (radius * 2.0D);
                double inner = distance * distance * distance / (radius / 4.0D) + 32.0D;
                double outer = 1.0D / (xs * xs);
                int height = clamp((int) (Math.min(inner, outer) * 0.75D), 0, y - 1);
                int worldX = targetPos.getMinBlockX() + localX;
                int worldZ = targetPos.getMinBlockZ() + localZ;
                for (int offset = 0; offset < height && offset + y < 255; offset++) {
                    target.setBlockState(pos.set(worldX, y + offset, worldZ), material, false);
                }
                if (relativeX == 0 && relativeZ == 0 && y + height + 1 < 256) {
                    target.setBlockState(pos.set(worldX, y + height + 1, worldZ), core, false);
                }
            }
        }
    }

    private static int findSurface(ChunkAccess chunk, int localX, int localZ, int maxY, BlockPos.MutableBlockPos pos) {
        ChunkPos chunkPos = chunk.getPos();
        int worldX = chunkPos.getMinBlockX() + localX;
        int worldZ = chunkPos.getMinBlockZ() + localZ;
        for (int y = maxY; y >= 0; y--) {
            BlockState state = chunk.getBlockState(pos.set(worldX, y, worldZ));
            if (state.canOcclude() || !state.getFluidState().isEmpty()) {
                return y;
            }
        }
        return -1;
    }

    private static int findOpaqueSurface(ChunkAccess chunk, int localX, int localZ, int maxY, BlockPos.MutableBlockPos pos) {
        ChunkPos chunkPos = chunk.getPos();
        int worldX = chunkPos.getMinBlockX() + localX;
        int worldZ = chunkPos.getMinBlockZ() + localZ;
        for (int y = maxY; y >= 0; y--) {
            if (chunk.getBlockState(pos.set(worldX, y, worldZ)).canOcclude()) {
                return y;
            }
        }
        return -1;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }

    @FunctionalInterface
    private interface SourceCarver {
        void carve(Random random, int sourceX, int sourceZ);
    }
}

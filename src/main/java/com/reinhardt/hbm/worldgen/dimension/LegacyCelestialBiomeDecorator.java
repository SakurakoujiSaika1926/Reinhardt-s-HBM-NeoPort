package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.block.LaytheCoralBlock;
import com.reinhardt.hbm.block.LegacyVariantBlock;
import com.reinhardt.hbm.block.TektoPlantBlock;
import com.reinhardt.hbm.block.TektoShrubBlock;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

import java.util.Random;
import java.util.function.Predicate;

/**
 * Literal port of {@code BiomeDecoratorCelestial}.
 *
 * <p>The old chunk provider seeded its biome decorator independently from
 * Forge's {@code IWorldGenerator} callback.  This class therefore owns a
 * second copy of that seed setup rather than sharing the ore generator's
 * {@link Random}; consuming plant rolls must not move celestial ore veins.</p>
 */
final class LegacyCelestialBiomeDecorator {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int LAYTHE_SEA_LEVEL = 63;

    private LegacyCelestialBiomeDecorator() {
    }

    static void decorate(WorldGenLevel level, ChunkAccess chunk, CelestialTerrainProfile profile,
                         CelestialBiomeSource biomeSource) {
        if (profile != CelestialTerrainProfile.LAYTHE
                && profile != CelestialTerrainProfile.TEKTO
                && profile != CelestialTerrainProfile.IKE) {
            return;
        }

        ChunkPos chunkPos = chunk.getPos();
        int chunkX = chunkPos.getMinBlockX();
        int chunkZ = chunkPos.getMinBlockZ();
        Random random = legacyDecoratorRandom(level.getSeed(), chunkPos.x, chunkPos.z);

        // BiomeDecoratorCelestial calls its inherited generateOres() before
        // lakes/plants. Laythe still contains vanilla stone and therefore
        // genuinely receives these blocks; Tekto has no vanilla-stone target,
        // but the exact rolls must still be consumed before tree generation.
        generateVanillaDecoratorOres(level, random, chunkX, chunkZ);

        if (profile == CelestialTerrainProfile.IKE) {
            // BiomeGenIke sets lakeChancePerChunk=8 and lakeBlock=bromine.
            // The inherited decorator runs this immediately after ore rolls.
            if (random.nextInt(8) == 0) {
                int x = chunkX + random.nextInt(16) + 8;
                int y = random.nextInt(256);
                int z = chunkZ + random.nextInt(16) + 8;
                LegacyBromineLake.generate(level, random, x, y, z);
            }
            return;
        }

        if (profile == CelestialTerrainProfile.LAYTHE) {
            // ChunkProviderCelestial.populate selected the decorator biome at
            // (chunk origin + 16), not the centre of the populated chunk.
            int decoratorBiome = biomeSource == null ? 0
                    : biomeSource.legacyDetailBiomeIndex(chunkX + 16, chunkZ + 16);
            int waterPlants = decoratorBiome == 3 ? 16 : 32; // Laythe Reef
            for (int attempt = 0; attempt < waterPlants; attempt++) {
                int x = chunkX + random.nextInt(16) + 8;
                int z = chunkZ + random.nextInt(16) + 8;
                generateWaterPlants(level, random, x, random.nextInt(LAYTHE_SEA_LEVEL), z);
            }
            if (decoratorBiome == 3) { // BiomeGenLaytheCoast: coralPerChunk = 32
                for (int attempt = 0; attempt < 32; attempt++) {
                    int x = chunkX + random.nextInt(16) + 8;
                    int z = chunkZ + random.nextInt(16) + 8;
                    generateCoral(level, random, x, random.nextInt(LAYTHE_SEA_LEVEL), z);
                }
            }
            return;
        }

        // Every Tekto biome constructed BiomeDecoratorCelestial with this
        // exact count.  The generator itself then samples the detailed biome
        // at its chosen origin to apply BiomeGenForest's second plant pass.
        for (int attempt = 0; attempt < 64; attempt++) {
            int x = chunkX + random.nextInt(16) + 8;
            int z = chunkZ + random.nextInt(16) + 8;
            generateRubberPlants(level, random, x, random.nextInt(80), z, biomeSource);
        }
    }

    private static Random legacyDecoratorRandom(long worldSeed, int chunkX, int chunkZ) {
        Random random = new Random(worldSeed);
        long xMultiplier = random.nextLong() / 2L * 2L + 1L;
        long zMultiplier = random.nextLong() / 2L * 2L + 1L;
        random.setSeed((long) chunkX * xMultiplier + (long) chunkZ * zMultiplier ^ worldSeed);
        return random;
    }

    /**
     * 1.7.10 {@code BiomeDecorator.generateOres()} with the celestial
     * GenerateMinable hook applied. The hook denied coal before its standard
     * ore loop, so coal intentionally consumes no coordinates or vein randoms.
     */
    private static void generateVanillaDecoratorOres(WorldGenLevel level, Random random, int chunkX, int chunkZ) {
        Predicate<BlockState> stone = state -> state.is(Blocks.STONE);
        standardOre1(level, random, chunkX, chunkZ, 20, 32, 0, 256, Blocks.DIRT.defaultBlockState(), stone);
        standardOre1(level, random, chunkX, chunkZ, 10, 32, 0, 256, Blocks.GRAVEL.defaultBlockState(), stone);
        // COAL: WorldGeneratorCelestial.onGenerateOre returned DENY.
        standardOre1(level, random, chunkX, chunkZ, 20, 8, 0, 64, Blocks.IRON_ORE.defaultBlockState(), stone);
        standardOre1(level, random, chunkX, chunkZ, 2, 8, 0, 32, Blocks.GOLD_ORE.defaultBlockState(), stone);
        standardOre1(level, random, chunkX, chunkZ, 8, 7, 0, 16, Blocks.REDSTONE_ORE.defaultBlockState(), stone);
        standardOre1(level, random, chunkX, chunkZ, 1, 7, 0, 16, Blocks.DIAMOND_ORE.defaultBlockState(), stone);
        standardOre2(level, random, chunkX, chunkZ, 1, 7, 16, 16, Blocks.LAPIS_ORE.defaultBlockState(), stone);
    }

    private static void standardOre1(WorldGenLevel level, Random random, int chunkX, int chunkZ,
                                     int count, int size, int minY, int maxY,
                                     BlockState replacement, Predicate<BlockState> target) {
        for (int attempt = 0; attempt < count; attempt++) {
            int x = chunkX + random.nextInt(16);
            int y = random.nextInt(maxY - minY) + minY;
            int z = chunkZ + random.nextInt(16);
            LegacyCelestialPopulation.generateMinable(level, random, x, y, z, size, replacement, target);
        }
    }

    /** Exact inherited BiomeDecorator.genStandardOre2 height distribution. */
    private static void standardOre2(WorldGenLevel level, Random random, int chunkX, int chunkZ,
                                     int count, int size, int centerY, int spread,
                                     BlockState replacement, Predicate<BlockState> target) {
        for (int attempt = 0; attempt < count; attempt++) {
            int x = chunkX + random.nextInt(16);
            int y = random.nextInt(spread) + random.nextInt(spread) + centerY - spread;
            int z = chunkZ + random.nextInt(16);
            LegacyCelestialPopulation.generateMinable(level, random, x, y, z, size, replacement, target);
        }
    }

    /** Direct {@code WorldGenWaterPlant} port. */
    private static void generateWaterPlants(WorldGenLevel level, Random random, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 128; attempt++) {
            int px = x + random.nextInt(8) - random.nextInt(8);
            int py = y + random.nextInt(4) - random.nextInt(4);
            int pz = z + random.nextInt(8) - random.nextInt(8);
            if (outsideBuildHeight(level, py)) {
                continue;
            }
            pos.set(px, py, pz);
            if (py >= LAYTHE_SEA_LEVEL - 1 || !level.getBlockState(pos).is(Blocks.WATER)
                    || !level.getBlockState(pos.below()).is(HbmBlocks.LAYTHE_SILT.get())) {
                continue;
            }

            switch (random.nextInt(7)) {
                case 0, 1, 2 -> level.setBlock(pos, waterlogged(HbmBlocks.LAYTHE_SHORT.get().defaultBlockState()), SET_FLAGS);
                case 3 -> level.setBlock(pos, waterlogged(HbmBlocks.LAYTHE_GLOW.get().defaultBlockState()), SET_FLAGS);
                case 4, 5 -> {
                    if (py < LAYTHE_SEA_LEVEL - 2) {
                        BlockState lower = waterlogged(HbmBlocks.PLANT_TALL_LAYTHE.get().defaultBlockState()
                                .setValue(TallSeagrassBlock.HALF, DoubleBlockHalf.LOWER));
                        BlockState upper = waterlogged(HbmBlocks.PLANT_TALL_LAYTHE.get().defaultBlockState()
                                .setValue(TallSeagrassBlock.HALF, DoubleBlockHalf.UPPER));
                        level.setBlock(pos, lower, SET_FLAGS);
                        level.setBlock(pos.above(), upper, SET_FLAGS);
                    }
                }
                case 6 -> {
                    if (py < LAYTHE_SEA_LEVEL - 4) {
                        int height = 2 + random.nextInt(Math.min(8, LAYTHE_SEA_LEVEL - py - 2));
                        for (int offset = 0; offset < height; offset++) {
                            level.setBlock(pos.set(px, py + offset, pz), HbmBlocks.LAYTHE_KELP.get().defaultBlockState(),
                                    Block.UPDATE_CLIENTS);
                        }
                    }
                }
                default -> throw new IllegalStateException("Unexpected water-plant roll");
            }
        }
    }

    /** Direct {@code WorldGenWaterCoral} port, including its branch-shaped growth. */
    private static void generateCoral(WorldGenLevel level, Random random, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 16; attempt++) {
            int px = x + random.nextInt(8) - random.nextInt(8);
            int py = y + random.nextInt(4) - random.nextInt(4);
            int pz = z + random.nextInt(8) - random.nextInt(8);
            if (outsideBuildHeight(level, py)) {
                continue;
            }
            pos.set(px, py, pz);
            if (py >= LAYTHE_SEA_LEVEL - 1 || !level.getBlockState(pos).getFluidState().is(Fluids.WATER)
                    || !level.getBlockState(pos.below()).is(HbmBlocks.LAYTHE_SILT.get())) {
                continue;
            }

            // 1.7 stored the five enum values in the coloured metadata range
            // 8..12.  Their flattened state value is now 0..4.
            int variant = random.nextInt(5);
            BlockState coralBlock = HbmBlocks.LAYTHE_CORAL_BLOCK.get().defaultBlockState()
                    .setValue(LegacyVariantBlock.VARIANT, variant);
            BlockState coral = waterlogged(HbmBlocks.LAYTHE_CORAL.get().defaultBlockState()
                    .setValue(LaytheCoralBlock.VARIANT, variant));
            level.setBlock(pos.below(), coralBlock, SET_FLAGS);

            int offsetY = 0;
            int offsetX = 0;
            int offsetZ = 0;
            while (offsetY < 8) {
                if (py + offsetY > LAYTHE_SEA_LEVEL - 3 || random.nextBoolean()) {
                    break;
                }
                if (random.nextBoolean()) {
                    if (random.nextBoolean()) {
                        offsetX += random.nextBoolean() ? 1 : -1;
                    } else {
                        offsetZ += random.nextBoolean() ? 1 : -1;
                    }
                }

                setIfInBuildHeight(level, pos, px + offsetX, py + offsetY, pz + offsetZ, coralBlock);
                if (random.nextBoolean()) setIfInBuildHeight(level, pos, px + offsetX + 1, py + offsetY, pz + offsetZ, coral);
                if (random.nextBoolean()) setIfInBuildHeight(level, pos, px + offsetX - 1, py + offsetY, pz + offsetZ, coral);
                if (random.nextBoolean()) setIfInBuildHeight(level, pos, px + offsetX, py + offsetY, pz + offsetZ + 1, coral);
                if (random.nextBoolean()) setIfInBuildHeight(level, pos, px + offsetX, py + offsetY, pz + offsetZ - 1, coral);
                offsetY++;
            }
            setIfInBuildHeight(level, pos, px + offsetX, py + offsetY, pz + offsetZ, coral);
        }
    }

    /** Direct {@code WorldGenRubberPlant} port. */
    private static void generateRubberPlants(WorldGenLevel level, Random random, int x, int y, int z,
                                             CelestialBiomeSource biomeSource) {
        boolean forest = biomeSource != null && biomeSource.legacyDetailBiomeIndex(x, z) == 3;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 64; attempt++) {
            int px = x + random.nextInt(8) - random.nextInt(8);
            int py = y + random.nextInt(4) - random.nextInt(4);
            int pz = z + random.nextInt(8) - random.nextInt(8);
            if (outsideBuildHeight(level, py)) {
                continue;
            }
            pos.set(px, py, pz);
            BlockState below = level.getBlockState(pos.below());

            if (below.is(HbmBlocks.RUBBER_GRASS.get())) {
                level.setBlock(pos, HbmBlocks.RUBBER_PLANT.get().defaultBlockState()
                        .setValue(TektoPlantBlock.KIND, plantKind(random.nextInt(3))), SET_FLAGS);
            } else if (below.is(HbmBlocks.VINYL_SAND.get()) && random.nextInt(64) == 0) {
                int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, px, pz);
                if (!outsideBuildHeight(level, surfaceY)) {
                    level.setBlock(pos.set(px, surfaceY, pz), HbmBlocks.SPIKE_CACTI.get().defaultBlockState()
                            .setValue(TektoShrubBlock.KIND, TektoShrubBlock.Kind.CACT), SET_FLAGS);
                }
            }

            if (forest && below.is(HbmBlocks.RUBBER_GRASS.get())) {
                TektoShrubBlock.Kind shrub = random.nextInt(2) == 0
                        ? TektoShrubBlock.Kind.BUSH : TektoShrubBlock.Kind.FLOWER;
                TektoPlantBlock.Kind plant = plantKind(random.nextInt(3));
                level.setBlock(pos, random.nextInt(4) == 0
                        ? HbmBlocks.SPIKE_CACTI.get().defaultBlockState().setValue(TektoShrubBlock.KIND, shrub)
                        : HbmBlocks.RUBBER_PLANT.get().defaultBlockState().setValue(TektoPlantBlock.KIND, plant), SET_FLAGS);
                if (random.nextInt(10) == 0) {
                    level.setBlock(pos, HbmBlocks.SPIKE_CACTI.get().defaultBlockState()
                            .setValue(TektoShrubBlock.KIND, TektoShrubBlock.Kind.CACT), SET_FLAGS);
                }
            }
        }
    }

    private static TektoPlantBlock.Kind plantKind(int legacyOrdinal) {
        return switch (legacyOrdinal) {
            case 0 -> TektoPlantBlock.Kind.GRASS;
            case 1 -> TektoPlantBlock.Kind.FERN;
            case 2 -> TektoPlantBlock.Kind.SHRUB;
            default -> throw new IllegalArgumentException("Invalid rubber-plant ordinal: " + legacyOrdinal);
        };
    }

    private static BlockState waterlogged(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED)
                ? state.setValue(BlockStateProperties.WATERLOGGED, true) : state;
    }

    private static void setIfInBuildHeight(WorldGenLevel level, BlockPos.MutableBlockPos pos,
                                           int x, int y, int z, BlockState state) {
        if (!outsideBuildHeight(level, y)) {
            level.setBlock(pos.set(x, y, z), state, SET_FLAGS);
        }
    }

    private static boolean outsideBuildHeight(WorldGenLevel level, int y) {
        return y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight();
    }
}

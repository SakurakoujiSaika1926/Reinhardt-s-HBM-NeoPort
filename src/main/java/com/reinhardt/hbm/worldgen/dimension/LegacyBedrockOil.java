package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.block.DeadPlantBlock;
import com.reinhardt.hbm.block.MustardWillowPlantBlock;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/** Literal in-primer port of {@code MapGenBedrockOil}, used by Tekto only. */
final class LegacyBedrockOil {
    private static final int RANGE = 4;
    private LegacyBedrockOil() {
    }

    static void carve(ChunkAccess target, long worldSeed) {
        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();
        for (int sourceX = targetPos.x - RANGE; sourceX <= targetPos.x + RANGE; sourceX++) {
            for (int sourceZ = targetPos.z - RANGE; sourceZ <= targetPos.z + RANGE; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                generateSource(target, random, sourceX, sourceZ);
            }
        }
    }

    private static void generateSource(ChunkAccess target, Random random, int sourceX, int sourceZ) {
        int frequency = HbmConfig.TEKTO_BEDROCK_OIL_DEPOSIT_SPAWN_RATE.get();
        if (frequency <= 0 || random.nextInt(frequency) != frequency - 2) {
            return;
        }
        ChunkPos targetPos = target.getPos();
        // These deliberately use source-to-target-relative coordinates, as
        // MapGenBaseMeta did in the original 16x16x256 primer.
        int centerX = (targetPos.x - sourceX) * 16 + random.nextInt(16);
        int centerZ = (targetPos.z - sourceZ) * 16 + random.nextInt(16);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int localX = 15; localX >= 0; localX--) {
            for (int localZ = 15; localZ >= 0; localZ--) {
                for (int y = 0; y < 5; y++) {
                    BlockState state = target.getBlockState(pos.set(targetPos.getMinBlockX() + localX, y, targetPos.getMinBlockZ() + localZ));
                    if (!state.is(HbmBlocks.BASALT.get()) && !state.is(Blocks.BEDROCK)) {
                        continue;
                    }
                    int relativeX = centerX + localX;
                    int relativeZ = centerZ + localZ;
                    if (Math.abs(relativeX) < 5 && Math.abs(relativeZ) < 5
                            && Math.abs(relativeX) + Math.abs(y) + Math.abs(relativeZ) <= 6) {
                        target.setBlockState(pos, HbmBlocks.ORE_BEDROCK_OIL.get().defaultBlockState(), false);
                    }
                }
            }
        }

        // Source MapGenBedrockOil's damage pass is part of this map generator
        // (not a decoration feature): retain the 50 gaussian samples and the
        // fixed 127-high downward surface scan.
        for (int sample = 0; sample < 50; sample++) {
            int localX = (int) (random.nextGaussian() * 5.0D) - centerX;
            int localZ = (int) (random.nextGaussian() * 5.0D) - centerZ;
            if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16) {
                continue;
            }
            damageSurface(target, random, localX, localZ, pos);
        }
    }

    private static void damageSurface(ChunkAccess target, Random random, int localX, int localZ, BlockPos.MutableBlockPos pos) {
        ChunkPos chunk = target.getPos();
        int x = chunk.getMinBlockX() + localX;
        int z = chunk.getMinBlockZ() + localZ;
        for (int y = 127; y >= 4; y--) {
            BlockState state = target.getBlockState(pos.set(x, y, z));
            if (!state.canOcclude()) {
                continue;
            }
            for (int offset = 1; offset > -3; offset--) {
                int affectedY = y + offset;
                BlockState affected = target.getBlockState(pos.set(x, affectedY, z));
                if (affected.is(Blocks.GRASS_BLOCK) || affected.is(Blocks.DIRT)) {
                    BlockState soil = random.nextInt(10) == 0
                            ? HbmBlocks.DIRT_OILY.get().defaultBlockState()
                            : HbmBlocks.DIRT_DEAD.get().defaultBlockState();
                    target.setBlockState(pos.set(x, affectedY, z), soil, false);
                    if (offset == 0 && random.nextInt(50) == 0) {
                        target.setBlockState(pos.set(x, affectedY + 1, z), HbmBlocks.PLANT_MUSTARD_WILLOW.get().defaultBlockState()
                                .setValue(MustardWillowPlantBlock.AGE, MustardWillowPlantBlock.CD0), false);
                    }
                    if (offset == 0 && random.nextInt(20) == 0) {
                        target.setBlockState(pos.set(x, affectedY + 1, z), deadPlant(random), false);
                    }
                    break;
                }
                if (affected.is(Blocks.SAND) || affected.is(HbmBlocks.ORE_OIL_SAND.get())) {
                    // Oil-sand metadata 1 was red in 1.7.10.  The flattened
                    // OilSandBlock has no colour state, so its only surviving
                    // representative is the normal dirty-sand branch.
                    target.setBlockState(pos.set(x, affectedY, z), HbmBlocks.SAND_DIRTY.get().defaultBlockState(), false);
                    break;
                }
                if (affected.is(Blocks.STONE)) {
                    target.setBlockState(pos.set(x, affectedY, z), HbmBlocks.STONE_CRACKED.get().defaultBlockState(), false);
                    break;
                }
                if (affected.is(HbmBlocks.RUBBER_SILT.get()) || affected.is(HbmBlocks.RUBBER_GRASS.get())
                        || affected.is(HbmBlocks.VINYL_SAND.get())) {
                    target.setBlockState(pos.set(x, affectedY, z), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), false);
                    break;
                }
            }
            break;
        }
    }

    private static BlockState deadPlant(Random random) {
        // The source enum order is GENERIC, GRASS, FLOWER, BIGFLOWER, FERN;
        // the flattened enum order differs, so map it explicitly.
        DeadPlantBlock.Kind kind = switch (random.nextInt(5)) {
            case 0 -> DeadPlantBlock.Kind.GENERIC;
            case 1 -> DeadPlantBlock.Kind.GRASS;
            case 2 -> DeadPlantBlock.Kind.FLOWER;
            case 3 -> DeadPlantBlock.Kind.BIG_FLOWER;
            default -> DeadPlantBlock.Kind.FERN;
        };
        return HbmBlocks.PLANT_DEAD.get().defaultBlockState().setValue(DeadPlantBlock.KIND, kind);
    }
}

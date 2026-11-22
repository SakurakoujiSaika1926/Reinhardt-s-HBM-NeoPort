package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Random;

/**
 * Literal population-stage translation of 1.7.10's {@code AncientTomb}.
 *
 * <p>This is intentionally separate from the ordinary structure-set version:
 * Ike invoked the builder directly from {@code WorldGeneratorIke}, after its
 * ore table, with the Forge population random. The source's decorative box
 * selector used {@code world.rand}; its modern counterpart is therefore the
 * {@link WorldGenLevel}'s random source, not the population random.</p>
 */
final class LegacyIkeAncientTomb {
    private static final int FLAGS = Block.UPDATE_CLIENTS;
    private static final List<BlockState> CONCRETE = List.of(
            HbmBlocks.BRICK_CONCRETE.get().defaultBlockState(),
            HbmBlocks.BRICK_CONCRETE_BROKEN.get().defaultBlockState(),
            HbmBlocks.BRICK_CONCRETE_CRACKED.get().defaultBlockState()
    );

    private LegacyIkeAncientTomb() {
    }

    static void generate(WorldGenLevel level, Random populationRandom, int x, int z) {
        RandomSource worldRandom = level.getRandom();
        // AncientTomb.build resets its input height to 20 before all chamber
        // work. Only the pyramid base still follows terrain height.
        int chamberY = 20;
        int pyramidY = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), 35) - 5;

        for (int iy = 15; iy > 0; iy--) {
            int range = 15 - iy;
            for (int ix = -range; ix <= range; ix++) {
                for (int iz = -range; iz <= range; iz++) {
                    if ((ix <= -range + 1 || ix >= range - 1) && (iz <= -range + 1 || iz >= range - 1)) {
                        set(level, x + ix, pyramidY + iy, z + iz, HbmBlocks.REINFORCED_STONE.get().defaultBlockState());
                    } else if (iy == 1) {
                        set(level, x + ix, pyramidY + iy, z + iz, HbmBlocks.CONCRETE_SMOOTH.get().defaultBlockState());
                    } else if (ix <= -range + 1 || ix >= range - 1 || iz <= -range + 1 || iz >= range - 1) {
                        set(level, x + ix, pyramidY + iy, z + iz, HbmBlocks.CONCRETE_SMOOTH.get().defaultBlockState());
                    } else {
                        set(level, x + ix, pyramidY + iy, z + iz, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        randomBox(level, worldRandom, x - 2, pyramidY + 2, z - 2, 5, 4, 5);
        set(level, x + 2, pyramidY + 3, z, HbmBlocks.BRICK_CONCRETE_MARKED.get().defaultBlockState());
        set(level, x - 2, pyramidY + 3, z, HbmBlocks.BRICK_CONCRETE_MARKED.get().defaultBlockState());
        set(level, x, pyramidY + 3, z + 2, HbmBlocks.BRICK_CONCRETE_MARKED.get().defaultBlockState());
        set(level, x, pyramidY + 3, z - 2, HbmBlocks.BRICK_CONCRETE_MARKED.get().defaultBlockState());

        box(level, x + 5, pyramidY + 2, z + 5, 1, 7, 1, HbmBlocks.CONCRETE_PILLAR.get().defaultBlockState());
        box(level, x + 5, pyramidY + 2, z - 5, 1, 7, 1, HbmBlocks.CONCRETE_PILLAR.get().defaultBlockState());
        box(level, x - 5, pyramidY + 2, z - 5, 1, 7, 1, HbmBlocks.CONCRETE_PILLAR.get().defaultBlockState());
        box(level, x - 5, pyramidY + 2, z + 5, 1, 7, 1, HbmBlocks.CONCRETE_PILLAR.get().defaultBlockState());

        int spikeCount = 36 + populationRandom.nextInt(15);
        float spikeX = 20F;
        float spikeZ = 0F;
        float spikeRotation = (float) Math.toRadians(360F / spikeCount);
        for (int spike = 0; spike < spikeCount; spike++) {
            float rotatedX = (float) (spikeX * Math.cos(spikeRotation) - spikeZ * Math.sin(spikeRotation));
            float rotatedZ = (float) (spikeX * Math.sin(spikeRotation) + spikeZ * Math.cos(spikeRotation));
            spikeX = rotatedX;
            spikeZ = rotatedZ;
            double variance = 1D + populationRandom.nextDouble() * .4D;
            int spikeWorldX = (int) (x + spikeX * variance);
            int spikeWorldZ = (int) (z + spikeZ * variance);
            int spikeY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, spikeWorldX, spikeWorldZ) - 3;
            for (int y = spikeY; y < spikeY + 7; y++) {
                set(level, spikeWorldX, y, spikeWorldZ, HbmBlocks.DECO_STEEL.get().defaultBlockState());
            }
        }

        float spiralX = 10F;
        float spiralZ = 0F;
        float spiralRotation = (float) Math.toRadians(360F / 32F);
        for (int y = chamberY - 1; y < pyramidY + 2; y++) {
            int spiralBlockX = (int) Math.floor(spiralX);
            int spiralBlockZ = (int) Math.floor(spiralZ);
            int tunnelHeight = y < pyramidY ? 3 : 2;
            box(level, x + spiralBlockX - 1, y, z + spiralBlockZ - 1, 3, tunnelHeight, 3,
                    y > 40 ? Blocks.AIR.defaultBlockState() : HbmBlocks.GAS_RADON_TOMB.get().defaultBlockState());

            for (int dx = x + spiralBlockX - 2; dx < x + spiralBlockX + 3; dx++) {
                for (int dy = y - 1; dy < y + 4; dy++) {
                    for (int dz = z + spiralBlockZ - 2; dz < z + spiralBlockZ + 3; dz++) {
                        BlockState existing = state(level, dx, dy, dz);
                        if (!isTunnelMaterial(existing)) {
                            set(level, dx, dy, dz, randomConcrete(worldRandom));
                        }
                    }
                }
            }

            float rotatedX = (float) (spiralX * Math.cos(spiralRotation) - spiralZ * Math.sin(spiralRotation));
            float rotatedZ = (float) (spiralX * Math.sin(spiralRotation) + spiralZ * Math.cos(spiralRotation));
            spiralX = rotatedX;
            spiralZ = rotatedZ;
        }

        for (int dx = x + 4; dx < x + 8; dx++) {
            for (int dy = chamberY - 1; dy < chamberY + 4; dy++) {
                for (int dz = z - 2; dz < z + 3; dz++) {
                    if (!isTunnelMaterial(state(level, dx, dy, dz))) {
                        set(level, dx, dy, dz, randomConcrete(worldRandom));
                    }
                }
            }
        }

        int size = 5;
        int cladding = 4;
        int core = 3;
        int outer = 11;
        int inner = 9;
        int coreSize = 7;
        randomBox(level, worldRandom, x - size, chamberY - size, z - size, 1, outer, outer);
        randomBox(level, worldRandom, x - size, chamberY - size, z - size, outer, 1, outer);
        randomBox(level, worldRandom, x - size, chamberY - size, z - size, outer, outer, 1);
        randomBox(level, worldRandom, x + size, chamberY - size, z - size, 1, outer, outer);
        randomBox(level, worldRandom, x - size, chamberY + size, z - size, outer, 1, outer);
        randomBox(level, worldRandom, x - size, chamberY - size, z + size, outer, outer, 1);

        BlockState obsidian = HbmBlocks.BRICK_OBSIDIAN.get().defaultBlockState();
        box(level, x - cladding, chamberY - cladding, z - cladding, 1, inner, inner, obsidian);
        box(level, x - cladding, chamberY - cladding, z - cladding, inner, 1, inner, obsidian);
        box(level, x - cladding, chamberY - cladding, z - cladding, inner, inner, 1, obsidian);
        box(level, x + cladding, chamberY - cladding, z - cladding, 1, inner, inner, obsidian);
        box(level, x - cladding, chamberY + cladding, z - cladding, inner, 1, inner, obsidian);
        box(level, x - cladding, chamberY - cladding, z + cladding, inner, inner, 1, obsidian);
        box(level, x - core, chamberY - core, z - core, coreSize, coreSize, coreSize,
                HbmBlocks.ANCIENT_SCRAP.get().defaultBlockState());

        randomBox(level, worldRandom, x + 6, chamberY - 2, z - 1, 2, 1, 3);
        box(level, x + 4, chamberY - 1, z - 1, 5, 3, 3, HbmBlocks.GAS_RADON_TOMB.get().defaultBlockState());
        randomBox(level, worldRandom, x + 6, chamberY + 2, z - 1, 2, 1, 3);
    }

    private static BlockState state(WorldGenLevel level, int x, int y, int z) {
        return y >= 0 && y < 256 ? level.getBlockState(new BlockPos(x, y, z)) : Blocks.AIR.defaultBlockState();
    }

    private static boolean isTunnelMaterial(BlockState state) {
        return state.isAir() || state.is(HbmBlocks.GAS_RADON_TOMB.get()) || state.is(HbmBlocks.CONCRETE.get())
                || state.is(HbmBlocks.CONCRETE_SMOOTH.get()) || state.is(HbmBlocks.BRICK_CONCRETE.get())
                || state.is(HbmBlocks.BRICK_CONCRETE_CRACKED.get()) || state.is(HbmBlocks.BRICK_CONCRETE_BROKEN.get());
    }

    private static BlockState randomConcrete(RandomSource random) {
        return CONCRETE.get(random.nextInt(CONCRETE.size()));
    }

    private static void randomBox(WorldGenLevel level, RandomSource random, int x, int y, int z, int sx, int sy, int sz) {
        for (int ix = x; ix < x + sx; ix++) {
            for (int iy = y; iy < y + sy; iy++) {
                for (int iz = z; iz < z + sz; iz++) {
                    set(level, ix, iy, iz, randomConcrete(random));
                }
            }
        }
    }

    private static void box(WorldGenLevel level, int x, int y, int z, int sx, int sy, int sz, BlockState state) {
        for (int ix = x; ix < x + sx; ix++) {
            for (int iy = y; iy < y + sy; iy++) {
                for (int iz = z; iz < z + sz; iz++) {
                    set(level, ix, iy, iz, state);
                }
            }
        }
    }

    private static void set(WorldGenLevel level, int x, int y, int z, BlockState state) {
        if (y >= 0 && y < 256) {
            level.setBlock(new BlockPos(x, y, z), state, FLAGS);
        }
    }
}

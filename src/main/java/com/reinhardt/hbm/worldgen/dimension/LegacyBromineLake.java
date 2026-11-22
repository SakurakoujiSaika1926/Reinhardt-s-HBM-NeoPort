package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Literal 1.7.10 {@code WorldGenLakes} port used by Ike's bromine lakes. */
final class LegacyBromineLake {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS;

    private LegacyBromineLake() {
    }

    static boolean generate(WorldGenLevel level, Random random, int originX, int originY, int originZ) {
        BlockState bromine = HbmFluids.source("bromine").defaultFluidState().createLegacyBlock();
        originX -= 8;
        originZ -= 8;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(originX, originY, originZ);
        while (originY > 5 && level.isEmptyBlock(pos.set(originX, originY, originZ))) {
            originY--;
        }
        if (originY <= 4) {
            return false;
        }

        originY -= 4;
        boolean[] carve = new boolean[16 * 16 * 8];
        int blobs = random.nextInt(4) + 4;

        for (int blob = 0; blob < blobs; blob++) {
            double width = random.nextDouble() * 6.0D + 3.0D;
            double height = random.nextDouble() * 4.0D + 2.0D;
            double depth = random.nextDouble() * 6.0D + 3.0D;
            double centerX = random.nextDouble() * (16.0D - width - 2.0D) + 1.0D + width / 2.0D;
            double centerY = random.nextDouble() * (8.0D - height - 4.0D) + 2.0D + height / 2.0D;
            double centerZ = random.nextDouble() * (16.0D - depth - 2.0D) + 1.0D + depth / 2.0D;

            for (int localX = 1; localX < 15; localX++) {
                for (int localZ = 1; localZ < 15; localZ++) {
                    for (int localY = 1; localY < 7; localY++) {
                        double normalizedX = (localX - centerX) / (width / 2.0D);
                        double normalizedY = (localY - centerY) / (height / 2.0D);
                        double normalizedZ = (localZ - centerZ) / (depth / 2.0D);
                        if (normalizedX * normalizedX + normalizedY * normalizedY + normalizedZ * normalizedZ < 1.0D) {
                            carve[index(localX, localZ, localY)] = true;
                        }
                    }
                }
            }
        }

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int localY = 0; localY < 8; localY++) {
                    if (!isBoundary(carve, localX, localZ, localY)) {
                        continue;
                    }
                    pos.set(originX + localX, originY + localY, originZ + localZ);
                    BlockState state = level.getBlockState(pos);
                    if (localY >= 4 && !state.getFluidState().isEmpty()) {
                        return false;
                    }
                    if (localY < 4 && !state.isSolid() && !state.is(bromine.getBlock())) {
                        return false;
                    }
                }
            }
        }

        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int localY = 0; localY < 8; localY++) {
                    if (!carve[index(localX, localZ, localY)]) {
                        continue;
                    }
                    pos.set(originX + localX, originY + localY, originZ + localZ);
                    level.setBlock(pos, localY >= 4 ? Blocks.AIR.defaultBlockState() : bromine, SET_FLAGS);
                }
            }
        }

        // This is normally relevant to water lakes only, but it belongs to
        // WorldGenLakes itself and consumes no random values.  Keeping it
        // preserves the original generator byte-for-byte in behaviour.
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int localY = 4; localY < 8; localY++) {
                    if (!carve[index(localX, localZ, localY)]) {
                        continue;
                    }
                    pos.set(originX + localX, originY + localY - 1, originZ + localZ);
                    if (level.getBlockState(pos).is(Blocks.DIRT)
                            && level.getBrightness(LightLayer.SKY, pos.above()) > 0) {
                        level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), SET_FLAGS);
                    }
                }
            }
        }

        return true;
    }

    private static boolean isBoundary(boolean[] carve, int x, int z, int y) {
        if (carve[index(x, z, y)]) {
            return false;
        }
        return x < 15 && carve[index(x + 1, z, y)]
                || x > 0 && carve[index(x - 1, z, y)]
                || z < 15 && carve[index(x, z + 1, y)]
                || z > 0 && carve[index(x, z - 1, y)]
                || y < 7 && carve[index(x, z, y + 1)]
                || y > 0 && carve[index(x, z, y - 1)];
    }

    private static int index(int x, int z, int y) {
        return (x * 16 + z) * 8 + y;
    }
}

package com.reinhardt.hbm.util;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Restores the narrow ladder area used by the standard large fluid tank in 1.7.10. */
public final class FluidTankClimbing {
    private static final double HEIGHT = 2.875D;

    private FluidTankClimbing() {
    }

    public static boolean isOnLadderArea(Entity entity) {
        Level level = entity.level();
        AABB entityBounds = entity.getBoundingBox();

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Direction clockwise = facing.getClockWise();
            double offsetX = facing.getStepX() * 0.5D + clockwise.getStepX() * 2.25D;
            double offsetZ = facing.getStepZ() * 0.5D + clockwise.getStepZ() * 2.25D;

            int minX = Mth.floor(entityBounds.minX - offsetX - 1.0D);
            int maxX = Mth.floor(entityBounds.maxX - offsetX);
            int minY = Mth.floor(entityBounds.minY - HEIGHT);
            int maxY = Mth.floor(entityBounds.maxY);
            int minZ = Mth.floor(entityBounds.minZ - offsetZ - 1.0D);
            int maxZ = Mth.floor(entityBounds.maxZ - offsetZ);

            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockPos corePos = new BlockPos(x, y, z);
                        if (!level.hasChunkAt(corePos)) {
                            continue;
                        }

                        BlockState state = level.getBlockState(corePos);
                        if (!state.is(HbmBlocks.MACHINE_FLUIDTANK.get())
                                || state.getValue(LargeMachineBlock.FACING) != facing) {
                            continue;
                        }

                        // 1.7.10 queried this exact 1 x 2.875 x 1 AABB, offset
                        // half a block toward the front and 2.25 blocks clockwise.
                        AABB ladderArea = new AABB(
                                x + offsetX, y, z + offsetZ,
                                x + offsetX + 1.0D, y + HEIGHT, z + offsetZ + 1.0D);
                        if (entityBounds.intersects(ladderArea)) {
                            return true;
                        }
                    }
                }
            }
        }

        return false;
    }
}

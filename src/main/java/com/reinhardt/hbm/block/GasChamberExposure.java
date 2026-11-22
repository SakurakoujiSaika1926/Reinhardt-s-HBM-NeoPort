package com.reinhardt.hbm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/** Shared sealed-room reachability and entity overlap checks for persistent gas clouds. */
public final class GasChamberExposure {
    private GasChamberExposure() {
    }

    public static Set<BlockPos> collectReachableCells(
            Level level,
            BlockPos source,
            Block gasBlock,
            int horizontalReach,
            int verticalReach
    ) {
        Set<BlockPos> reachable = new HashSet<>();
        ArrayDeque<BlockPos> pending = new ArrayDeque<>();
        reachable.add(source);
        pending.add(source);
        while (!pending.isEmpty()) {
            BlockPos current = pending.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction);
                if (!withinBounds(source, next, horizontalReach, verticalReach)
                        || reachable.contains(next)
                        || !canGasOccupy(level, next, gasBlock)) {
                    continue;
                }
                reachable.add(next);
                pending.add(next);
            }
        }
        return reachable;
    }

    public static void applyToExposedLivingEntities(
            Level level,
            BlockPos source,
            Set<BlockPos> reachable,
            int horizontalReach,
            int verticalReach,
            Consumer<LivingEntity> effect
    ) {
        AABB bounds = new AABB(source).inflate(horizontalReach, verticalReach, horizontalReach);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, bounds, LivingEntity::isAlive)) {
            if (occupiesReachableCell(living, reachable)) {
                effect.accept(living);
            }
        }
    }

    private static boolean withinBounds(BlockPos source, BlockPos target, int horizontalReach, int verticalReach) {
        return Math.abs(target.getX() - source.getX()) <= horizontalReach
                && Math.abs(target.getY() - source.getY()) <= verticalReach
                && Math.abs(target.getZ() - source.getZ()) <= horizontalReach;
    }

    private static boolean canGasOccupy(Level level, BlockPos pos, Block gasBlock) {
        BlockState state = level.getBlockState(pos);
        return state.isAir()
                || state.is(gasBlock)
                || (state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty());
    }

    private static boolean occupiesReachableCell(LivingEntity living, Set<BlockPos> reachable) {
        AABB bounds = living.getBoundingBox();
        int minX = Mth.floor(bounds.minX);
        int minY = Mth.floor(bounds.minY);
        int minZ = Mth.floor(bounds.minZ);
        int maxX = Mth.floor(bounds.maxX - 1.0E-7D);
        int maxY = Mth.floor(bounds.maxY - 1.0E-7D);
        int maxZ = Mth.floor(bounds.maxZ - 1.0E-7D);
        for (BlockPos occupied : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (reachable.contains(occupied)) {
                return true;
            }
        }
        return false;
    }
}

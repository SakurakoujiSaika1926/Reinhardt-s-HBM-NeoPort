package com.reinhardt.hbm.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;

/** Shared placement-context helpers for multiblock machine items. */
public final class LargeMachinePlacement {
    private LargeMachinePlacement() {
    }

    public static BlockPos alignCore(UseOnContext context, BlockPos corePos, Direction facing,
                                     Iterable<BlockPos> occupiedPositions) {
        if (context.getPlayer() == null) {
            return corePos;
        }
        return com.reinhardt.hbm.block.LargeMachineBlock.alignCoreEdgeToTarget(
                corePos, facing, context.getClickedPos(), occupiedPositions);
    }

    public static UseOnContext target(UseOnContext context, BlockPos targetPos) {
        if (context.getPlayer() == null) {
            return context;
        }
        BlockHitResult hit = new BlockHitResult(
                context.getClickLocation(), context.getClickedFace(), targetPos, context.isInside());
        return new UseOnContext(context.getPlayer(), context.getHand(), hit);
    }

    /**
     * Returns a hit result that reports {@code targetPos} as the clicked block
     * while keeping the true mouse-hit location, which edge alignment and the
     * one-cell replacement exception still need.
     *
     * <p>{@link BlockPlaceContext} calls {@code BlockState#canBeReplaced(BlockPlaceContext)}
     * from inside its own constructor, before any subclass field can be
     * assigned. Every anchor a derived context needs must therefore be reachable
     * through the hit result, because other mods are free to read
     * {@link BlockPlaceContext#getClickedPos()} from that call.
     */
    public static BlockHitResult retargetedHit(UseOnContext context, BlockPos targetPos) {
        return new BlockHitResult(
                context.getClickLocation(), context.getClickedFace(), targetPos.immutable(), context.isInside());
    }

    /**
     * Creates a placement context anchored to the requested core/legacy anchor.
     */
    public static BlockPlaceContext targetPlaceContext(UseOnContext context, BlockPos targetPos) {
        return new FixedTargetPlaceContext(context, targetPos);
    }

    private static final class FixedTargetPlaceContext extends BlockPlaceContext {
        private FixedTargetPlaceContext(UseOnContext context, BlockPos targetPos) {
            super(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                    retargetedHit(context, targetPos));
        }

        @Override
        public BlockPos getClickedPos() {
            // Read the anchor from the hit result instead of a subclass field.
            // BlockPlaceContext invokes canBeReplaced(this) before subclass
            // fields exist, so a field-backed override would hand other mods a
            // null position and crash them inside their own canBeReplaced.
            return getHitResult().getBlockPos();
        }

        @Override
        public boolean canPlace() {
            BlockPos targetPos = this.getClickedPos();
            return this.getLevel().getWorldBorder().isWithinBounds(targetPos)
                    && com.reinhardt.hbm.block.LargeMachineBlock.canReplaceForMachinePlacement(
                    this.getLevel(), targetPos, this);
        }

        @Override
        public boolean replacingClickedOnBlock() {
            return super.replacingClickedOnBlock()
                    || this.getClickedPos().equals(BlockPos.containing(this.getClickLocation()));
        }
    }
}

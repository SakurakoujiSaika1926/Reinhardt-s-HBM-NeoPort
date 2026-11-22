package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.blockentity.RocketLaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Visible proxy cell for the old {@code launch_pad_rocket} multiblock.
 *
 * <p>The ordinary machine dummy is intentionally invisible because most
 * modernized multiblocks render a single combined model.  The 1.7.10 rocket
 * pad was different: every proxy was the same textured, collidable terrain
 * block.  It therefore needs this separate proxy block instead of borrowing
 * the invisible generic dummy.</p>
 */
public final class RocketLaunchPadPartBlock extends MachineDummyBlock {
    public RocketLaunchPadPartBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // Keep the footprint's full collision and interaction surface, but
        // leave its appearance to the controller's combined OBJ renderer.
        return RenderShape.INVISIBLE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof MachineDummyBlockEntity part
                && level.getBlockEntity(part.getCorePos()) instanceof RocketLaunchPadBlockEntity
                && level.getBlockState(part.getCorePos()).getBlock() instanceof RocketLaunchPadBlock padBlock) {
            BlockPos corePos = part.getCorePos();
            return padBlock.useFromAccess(level.getBlockState(corePos), level, corePos, pos,
                    player, hitResult.withPosition(part.getCorePos()));
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 15;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 0.2F;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }
}

package com.reinhardt.hbm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shared base for the ported 1.7.10 multiblock machines. It only owns the legacy
 * footprint placement rules; every concrete machine supplies its own
 * {@code getStateForPlacement} / {@code rotate} / {@code mirror} and its own
 * offset mapper, so nothing orientation-related is inherited from a shared
 * dispatch table.
 */
public abstract class LegacyMachineBlock extends LargeMachineBlock {
    protected LegacyMachineBlock(BlockBehaviour.Properties properties, Footprint footprint, VoxelShape coreShape,
                                 OffsetMapper offsetMapper) {
        super(properties, footprint, coreShape, offsetMapper);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Concrete machines must override this; null means "cannot place here".
        return null;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        return InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}

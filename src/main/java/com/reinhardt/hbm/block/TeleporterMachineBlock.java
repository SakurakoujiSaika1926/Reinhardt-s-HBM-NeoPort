package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.TeleporterMachineBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 1.7.10 {@code MachineTeleporter}. A single charged pad; its link is written by
 * the teleport linker item, never by the block itself.
 */
public final class TeleporterMachineBlock extends LegacyMachineBlock implements EntityBlock {
    public TeleporterMachineBlock(BlockBehaviour.Properties properties, Footprint footprint, VoxelShape coreShape) {
        // The offset mapper is owned here instead of being selected from the
        // shared LegacyMachineBlock.Kind table.
        super(properties, footprint, coreShape, TeleporterMachineBlock::mapOffset);
    }

    private static BlockPos mapOffset(Direction facing, BlockPos offset) {
        int x = offset.getX();
        int y = offset.getY();
        int z = offset.getZ();
        return switch (facing) {
            case SOUTH -> new BlockPos(x, y, z);
            case EAST -> new BlockPos(z, y, -x);
            case NORTH -> new BlockPos(-x, y, -z);
            case WEST -> new BlockPos(-z, y, x);
            case UP, DOWN -> throw new IllegalArgumentException("Teleporter facing must be horizontal: " + facing);
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockState state = this.defaultBlockState().setValue(FACING, facing);
        return this.canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? state : null;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.getRotation(state.getValue(FACING)).rotate(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TeleporterMachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                BlockEntityType<T> type) {
        if (type != HbmBlockEntities.TELEPORTER_MACHINE.get()) {
            return null;
        }
        // The client half draws the charged-pad particles, so the ticker runs on
        // both sides and branches inside the block entity.
        return (tickerLevel, tickerPos, tickerState, blockEntity) ->
                TeleporterMachineBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (TeleporterMachineBlockEntity) blockEntity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        // No GUI and no empty-hand action in 1.7.10.
        return InteractionResult.PASS;
    }
}

package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.RtgMachineBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 1.7.10 {@code MachineRTG}. Kept as a dedicated block class so the machine owns
 * its block entity instead of sharing the {@code legacy_machine} dispatcher.
 */
public final class GreyRtgMachineBlock extends LegacyMachineBlock implements EntityBlock {
    public GreyRtgMachineBlock(BlockBehaviour.Properties properties, Footprint footprint, VoxelShape coreShape) {
        // The offset mapper is owned here instead of being selected from the
        // shared LegacyMachineBlock.Kind table. A machine must never inherit its
        // footprint rotation from another machine's convention.
        super(properties, footprint, coreShape, GreyRtgMachineBlock::mapOffset);
    }

    /**
     * 1.7.10 {@code MachineRTG#getOffset} rotation table: metadata 2/4/3/5
     * maps to 90/180/270/0 degrees, identical to the authored renderer table.
     */
    private static BlockPos mapOffset(Direction facing, BlockPos offset) {
        int x = offset.getX();
        int y = offset.getY();
        int z = offset.getZ();
        return switch (facing) {
            case SOUTH -> new BlockPos(x, y, z);
            case EAST -> new BlockPos(z, y, -x);
            case NORTH -> new BlockPos(-x, y, -z);
            case WEST -> new BlockPos(-z, y, x);
            case UP, DOWN -> throw new IllegalArgumentException("Grey RTG facing must be horizontal: " + facing);
        };
    }

    // Machine orientation is owned here, not inherited: the placement gate
    // rejects shared fallbacks so a copied footprint cannot silently rotate.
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
        return new RtgMachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                 BlockEntityType<T> type) {
        if (type != HbmBlockEntities.RTG_MACHINE.get()) {
            return null;
        }
        return (tickerLevel, tickerPos, tickerState, blockEntity) ->
                RtgMachineBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (RtgMachineBlockEntity) blockEntity);
    }
}

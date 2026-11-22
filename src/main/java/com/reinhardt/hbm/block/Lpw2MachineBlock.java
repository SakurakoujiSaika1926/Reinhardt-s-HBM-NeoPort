package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.Lpw2MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 1.7.10 {@code MachineLPW2} (LPW-2 space station thruster). The twenty-block
 * footprint is authored here, together with its own footprint rotation table.
 */
public final class Lpw2MachineBlock extends LegacyMachineBlock implements EntityBlock {
    public Lpw2MachineBlock(BlockBehaviour.Properties properties, Footprint footprint, VoxelShape coreShape) {
        super(properties, footprint, coreShape, Lpw2MachineBlock::mapOffset);
    }

    /**
     * 1.7.10 {@code MachineLPW2#getOffset} rotation table (metadata 2/4/3/5 →
     * 90/180/270/0 degrees), authored per machine instead of inherited.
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
            case UP, DOWN -> throw new IllegalArgumentException("LPW2 facing must be horizontal: " + facing);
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
        return new Lpw2MachineBlockEntity(pos, state);
    }
}

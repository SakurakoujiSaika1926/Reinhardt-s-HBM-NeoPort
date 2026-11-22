package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.StardarBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Exact old STARDAR footprint: 5×5 dish plane, four three-block legs, and rear rack. */
public final class StardarBlock extends LargeMachineBlock implements EntityBlock {
    private static final Footprint FOOTPRINT = createFootprint();

    public StardarBlock(Properties properties, VoxelShape shape) {
        super(properties, FOOTPRINT, shape, StardarBlock::mapOffset);
    }

    private static Footprint createFootprint() {
        Footprint footprint = Footprint.box(-2, 2, 0, 0, -2, 2);
        for (int x = -2; x <= 2; x += 4) {
            for (int z = -2; z <= 2; z += 4) {
                for (int y = -3; y <= -1; y++) {
                    footprint = footprint.with(new BlockPos(x, y, z));
                }
            }
        }
        // MachineStardar.fillSpace: -rot + dir * 2 for a south-facing core.
        return footprint.with(new BlockPos(1, -2, 2), new BlockPos(1, -3, 2));
    }

    private static BlockPos mapOffset(Direction facing, BlockPos offset) {
        return switch (facing) {
            case SOUTH -> offset;
            case EAST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            case NORTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case UP, DOWN -> throw new IllegalArgumentException("STARDAR requires a horizontal facing: " + facing);
        };
    }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StardarBlockEntity(pos, state); }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != HbmBlockEntities.STARDAR.get()) return null;
        return (tickerLevel, pos, tickerState, blockEntity) ->
                StardarBlockEntity.tick(tickerLevel, pos, tickerState, (StardarBlockEntity) blockEntity);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        Direction facing = state.getValue(FACING);
        Direction rotated = switch (rotation) {
            case NONE -> facing;
            case CLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.EAST;
                case EAST -> Direction.SOUTH;
                case SOUTH -> Direction.WEST;
                case WEST -> Direction.NORTH;
                default -> throw new IllegalStateException("STARDAR has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("STARDAR has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("STARDAR has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, rotated);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        Direction facing = state.getValue(FACING);
        Direction mirrored = switch (mirror) {
            case NONE -> facing;
            case LEFT_RIGHT -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST, WEST -> facing;
                default -> throw new IllegalStateException("STARDAR has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("STARDAR has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

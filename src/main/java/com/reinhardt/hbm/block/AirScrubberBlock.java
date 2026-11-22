package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.AirScrubberBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

/**
 * Exact 1.7.10 {@code BlockAirScrubber} footprint: the core block plus one
 * proxy directly above it.  The visible machine is rendered from the legacy
 * two-block-high OBJ rather than from a cube model.
 */
public final class AirScrubberBlock extends LargeMachineBlock implements EntityBlock {
    public static final Footprint FOOTPRINT = Footprint.centered(0, 2, 0);

    public AirScrubberBlock(Properties properties) {
        super(properties, FOOTPRINT, Shapes.block(), AirScrubberBlock::mapOffset);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(FACING, facing)
                : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirScrubberBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type
    ) {
        return type == HbmBlockEntities.AIR_SCRUBBER.get() ? AirScrubberBlockEntity::tick : null;
    }

    private static BlockPos mapOffset(Direction facing, BlockPos offset) {
        // The old dimensions only contain (0, 1, 0), so orientation is inert;
        // retaining the conventional mapping keeps footprint APIs consistent.
        return offset;
    }
}

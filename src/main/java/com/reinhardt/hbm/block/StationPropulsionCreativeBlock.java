package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.StationPropulsionCreativeBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Exact single-block shell of the old creative orbital-station propulsion block. */
public final class StationPropulsionCreativeBlock extends Block implements EntityBlock {
    public StationPropulsionCreativeBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StationPropulsionCreativeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                    BlockEntityType<T> type) {
        if (type != HbmBlockEntities.STATION_PROPULSION_CREATIVE.get()) return null;
        return (tickerLevel, tickerPos, tickerState, entity) ->
                StationPropulsionCreativeBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (StationPropulsionCreativeBlockEntity) entity);
    }
}

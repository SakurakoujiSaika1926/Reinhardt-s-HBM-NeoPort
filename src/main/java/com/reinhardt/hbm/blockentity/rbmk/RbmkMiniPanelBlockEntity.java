package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkMiniPanelBlockEntity extends RbmkComponentBlockEntity {
    public RbmkMiniPanelBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_MINI_PANEL.get(), pos, blockState);
    }
}

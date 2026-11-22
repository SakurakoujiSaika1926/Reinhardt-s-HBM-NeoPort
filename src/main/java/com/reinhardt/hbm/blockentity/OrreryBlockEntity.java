package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Marker entity owning the old rendered solar-system volume. */
public final class OrreryBlockEntity extends BlockEntity {
    public OrreryBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ORRERY.get(), pos, state);
    }
}

package com.reinhardt.hbm.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Ordinary legacy support-tower cell; unlike the pad footprint it is not linked to the controller. */
public final class RocketLaunchPadTowerBlock extends Block {
    public RocketLaunchPadTowerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // The matching tower geometry is rendered as part of the pad's OBJ;
        // these cells exist only for the legacy tower's collision/support.
        return RenderShape.INVISIBLE;
    }
}

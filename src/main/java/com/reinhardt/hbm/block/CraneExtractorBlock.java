package com.reinhardt.hbm.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Dedicated block-state ports let the extractor render its configured legacy faces. */
public final class CraneExtractorBlock extends CraneMachineBlock {
    public CraneExtractorBlock(Properties properties) {
        super(properties, Kind.EXTRACTOR);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING, ACTIVE, INPUT_SIDE, OUTPUT_SIDE);
    }
}

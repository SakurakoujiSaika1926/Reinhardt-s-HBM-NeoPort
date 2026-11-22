package com.reinhardt.hbm.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Inert Sellafield terrain. The fallout level preserves the old block metadata
 * used to shade fallout-converted terrain by distance from the blast.
 */
public class SellafieldSlakedBlock extends Block {
    public static final IntegerProperty FALLOUT_LEVEL = IntegerProperty.create("fallout_level", 0, 9);

    public SellafieldSlakedBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FALLOUT_LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FALLOUT_LEVEL);
    }
}

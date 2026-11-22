package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** White, Tekto-specific vine.  It retains the source's permissive leaf support. */
public final class TektoVineBlock extends VineBlock {
    public TektoVineBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return super.canSurvive(state, level, pos)
                || below.is(this)
                || below.is(HbmBlocks.PET_LEAVES.get())
                || below.is(HbmBlocks.RUBBER_LEAVES.get())
                || !below.isSolidRender(level, pos.below());
    }
}

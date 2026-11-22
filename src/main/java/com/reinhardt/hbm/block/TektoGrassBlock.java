package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tekto's grass-equivalent.  The 1.7 block was deliberately inert (it did not
 * spread) but reverted to rubber silt when buried or flooded.
 */
public final class TektoGrassBlock extends Block {
    public TektoGrassBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && (level.getFluidState(pos.above()).isSource()
                || level.getBlockState(pos.above()).isSolidRender(level, pos.above()))) {
            level.setBlock(pos, HbmBlocks.RUBBER_SILT.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}

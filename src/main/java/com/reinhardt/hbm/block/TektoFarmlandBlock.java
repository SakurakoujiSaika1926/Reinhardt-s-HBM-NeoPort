package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tekto farmland is hydrated by CCL, not water.  This is a separate block
 * because treating it as vanilla farmland makes the space crop chain silently
 * impossible outside an Earth biome.
 */
public final class TektoFarmlandBlock extends FarmBlock {
    public TektoFarmlandBlock(Properties properties) {
        super(properties.randomTicks());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int moisture = hasNearbyCcl(level, pos) || level.isRainingAt(pos.above()) ? MAX_MOISTURE : 0;
        if (state.getValue(MOISTURE) != moisture) {
            level.setBlock(pos, state.setValue(MOISTURE, moisture), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        if (!level.isClientSide && level.random.nextFloat() < fallDistance - 0.5F) {
            if (!(entity instanceof Player)
                    && !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) {
                return;
            }
            level.setBlock(pos, HbmBlocks.RUBBER_SILT.get().defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        super.fallOn(level, state, pos, entity, fallDistance);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(pos.above()).isSolidRender(level, pos.above());
    }

    private static boolean hasNearbyCcl(LevelReader level, BlockPos pos) {
        for (BlockPos cursor : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 1, 4))) {
            if (HbmFluids.entry("ccl")
                    .map(entry -> level.getFluidState(cursor).getType().isSame(entry.source().get()))
                    .orElse(false)) {
                return true;
            }
        }
        return false;
    }
}

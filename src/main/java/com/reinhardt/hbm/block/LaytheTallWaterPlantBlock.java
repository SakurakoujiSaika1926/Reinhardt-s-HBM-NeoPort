package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/** The two-block Laythe aquatic plant; both halves retain the source water. */
public final class LaytheTallWaterPlantBlock extends TallSeagrassBlock {
    public LaytheTallWaterPlantBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(HbmBlocks.LAYTHE_SILT.get());
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        int count = params.getLevel().getRandom().nextInt(4); // source: nextInt(4)
        return count == 0 ? List.of() : List.of(new ItemStack(HbmItems.SALTLEAF.get(), count));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(HbmItems.SALTLEAF.get());
    }
}

package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * The source-space branch used a pair of water-material plants for Laythe.  A
 * normal bush would replace the water it is generated into, so this deliberately
 * derives from vanilla seagrass and keeps a source-water fluid state.
 */
public final class LaytheWaterPlantBlock extends SeagrassBlock {
    private final Drop drop;

    public enum Drop {
        SALTLEAF,
        CALCIUM
    }

    public LaytheWaterPlantBlock(Properties properties, Drop drop) {
        super(properties);
        this.drop = drop;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        // The 1.7.10 water plants had no special substrate; their only placement
        // constraint was that the block above remained liquid.  Seagrass's sturdy
        // support check is the direct modern equivalent.
        return state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        int count = params.getLevel().getRandom().nextInt(4); // source: nextInt(4)
        if (count == 0) {
            return List.of();
        }
        return List.of(new ItemStack(drop == Drop.CALCIUM ? HbmItems.POWDER_CALCIUM.get() : HbmItems.SALTLEAF.get(), count));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(drop == Drop.CALCIUM ? HbmItems.POWDER_CALCIUM.get() : HbmItems.SALTLEAF.get());
    }
}

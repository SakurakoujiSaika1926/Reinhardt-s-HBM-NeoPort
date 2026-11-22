package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;

/**
 * The source block had five enum variants (tube, brain, bubble, fire and horn)
 * but always yielded calcium powder.  Keep the world-state variants instead of
 * collapsing them to one decorative coral.
 */
public final class LaytheCoralBlock extends SeagrassBlock {
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 4);

    public LaytheCoralBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VARIANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        // BlockCoral in the space-travel branch was a water-material block,
        // not a BushBlock. Its reef generator deliberately created suspended
        // branches, so inheriting Seagrass's sturdy-floor requirement makes
        // most generated coral immediately break on a neighbour update.
        return true;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        int count = params.getLevel().getRandom().nextInt(4); // source: nextInt(4)
        return count == 0 ? List.of() : List.of(new ItemStack(HbmItems.POWDER_CALCIUM.get(), count));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(HbmItems.POWDER_CALCIUM.get());
    }
}

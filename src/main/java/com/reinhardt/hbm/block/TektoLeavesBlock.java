package com.reinhardt.hbm.block;

import com.reinhardt.hbm.item.LegacyVariantBlockItem;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.ArrayList;
import java.util.List;

/** Dense, un-tinted Tekto leaves with the legacy leaf and sapling drops. */
public final class TektoLeavesBlock extends LeavesBlock {
    public enum Family { PET, RUBBER }

    private final Family family;

    public TektoLeavesBlock(Properties properties, Family family) {
        super(properties);
        this.family = family;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ServerLevel level = params.getLevel();
        RandomSource random = level.getRandom();
        List<ItemStack> drops = new ArrayList<>();

        // BlockLeaves' ordinary decay drop uses getItemDropped(), which this
        // source block redirected to the matching leaf material.
        if (random.nextInt(20) == 0) {
            drops.add(new ItemStack(leafItem()));
        }
        // BlockRubberLeaves#dropBlockAsItemWithChance adds this independent
        // branch after the base leaves drop.
        if (random.nextFloat() < 0.30F) {
            drops.add(new ItemStack(leafItem()));
            if (random.nextFloat() < 0.50F
                    && HbmBlocks.SAPLING_PVC.get().asItem() instanceof LegacyVariantBlockItem sapling) {
                drops.add(LegacyVariantBlockItem.stackFor(sapling, family == Family.PET ? 0 : 1));
            }
        }
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(leafItem());
    }

    private net.minecraft.world.item.Item leafItem() {
        return family == Family.PET ? HbmItems.LEAF_PET.get() : HbmItems.LEAF_RUBBER.get();
    }
}

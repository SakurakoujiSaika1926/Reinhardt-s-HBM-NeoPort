package com.reinhardt.hbm.block;

import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/** Wild strawberry and mint variants of the space branch's {@code plant_flower}. */
public final class WildCropFlowerBlock extends HbmPlantBlock {
    public enum Kind {
        STRAWBERRY,
        MINT
    }

    private final Kind kind;

    public WildCropFlowerBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.DIRT)
                || state.is(net.minecraft.world.level.block.Blocks.FARMLAND)
                || state.is(com.reinhardt.hbm.registry.HbmBlocks.DIRT_DEAD.get())
                || state.is(com.reinhardt.hbm.registry.HbmBlocks.DIRT_OILY.get());
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Item produce = kind == Kind.STRAWBERRY ? HbmItems.STRAWBERRY.get() : HbmItems.MINT_LEAVES.get();
        // BlockNTMFlower delegates these two variants to getDropsWithoutDamage;
        // its default quantityDropped is one, unaffected by Fortune.
        return List.of(new ItemStack(produce));
    }
}

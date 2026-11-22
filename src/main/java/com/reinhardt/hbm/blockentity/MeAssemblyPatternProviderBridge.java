package com.reinhardt.hbm.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

/**
 * Core-side boundary for the optional Applied Energistics 2 integration.
 * This interface deliberately contains no AE2 types so HBM can load without AE2.
 */
public interface MeAssemblyPatternProviderBridge {
    void tick();

    void writeToTag(CompoundTag tag, HolderLookup.Provider registries);

    void readFromTag(CompoundTag tag, HolderLookup.Provider registries);

    IItemHandler returnItemHandler();

    boolean openMenu(Player player);

    void appendDrops(List<ItemStack> drops, Level level, BlockPos pos);

    void onChunkUnloaded();

    void setRemoved();
}

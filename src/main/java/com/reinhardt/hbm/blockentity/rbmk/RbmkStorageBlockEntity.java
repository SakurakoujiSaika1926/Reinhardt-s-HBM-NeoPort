package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkStorageBlockEntity extends RbmkComponentBlockEntity {
    public RbmkStorageBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_STORAGE.get(), pos, blockState);
    }

    @Override
    protected void beforeHeatDiffusion(Level level, BlockPos pos) {
        if (level.getGameTime() % 10L == 0L) {
            compactStorage();
        }
    }

    private void compactStorage() {
        boolean changed = false;
        for (int slot = 0; slot < STORAGE_SLOTS.length - 1; slot++) {
            if (inventoryItems().get(slot).isEmpty() && !inventoryItems().get(slot + 1).isEmpty()) {
                inventoryItems().set(slot, inventoryItems().get(slot + 1));
                inventoryItems().set(slot + 1, net.minecraft.world.item.ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) {
            setChangedAndSync();
        }
    }
}

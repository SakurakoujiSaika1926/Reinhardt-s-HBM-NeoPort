package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.OrbitalStationComputerBlockEntity;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Source ContainerOrbitalStationComputer intentionally had no inventory slots. */
public final class OrbitalStationComputerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;

    public OrbitalStationComputerMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos());
    }

    public OrbitalStationComputerMenu(int id, Inventory inventory, OrbitalStationComputerBlockEntity computer) {
        this(id, inventory, computer.getBlockPos());
    }

    private OrbitalStationComputerMenu(int id, Inventory inventory, BlockPos blockPos) {
        super(HbmMenus.ORBITAL_STATION_COMPUTER.get(), id);
        this.blockPos = blockPos.immutable();
    }

    @Override
    public boolean stillValid(Player player) {
        // Literal old ContainerOrbitalStationComputer#canInteractWith result.
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // The legacy container had no slots at all.
        return ItemStack.EMPTY;
    }

    public BlockPos blockPos() { return blockPos; }
}

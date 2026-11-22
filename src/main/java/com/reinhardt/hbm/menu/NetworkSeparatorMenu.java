package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.NetworkSeparatorBlockEntity;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class NetworkSeparatorMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private long configuredLimit;
    private int priorityOrdinal;

    public NetworkSeparatorMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readBlockPos(), buffer.readLong(), buffer.readVarInt());
    }

    public NetworkSeparatorMenu(int containerId, Inventory inventory, BlockPos blockPos,
                                long configuredLimit, int priorityOrdinal) {
        super(HbmMenus.NETWORK_SEPARATOR.get(), containerId);
        this.blockPos = blockPos.immutable();
        this.configuredLimit = configuredLimit;
        this.priorityOrdinal = priorityOrdinal;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(this.blockPos) instanceof NetworkSeparatorBlockEntity
                && player.distanceToSqr(Vec3.atCenterOf(this.blockPos)) <= 128.0D;
    }

    public BlockPos blockPos() {
        return this.blockPos;
    }

    public long configuredLimit() {
        return this.configuredLimit;
    }

    public int priorityOrdinal() {
        return this.priorityOrdinal;
    }
}

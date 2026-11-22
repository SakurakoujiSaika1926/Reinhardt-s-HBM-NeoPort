package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.block.RadioTorchBlock;
import com.reinhardt.hbm.blockentity.RadioTorchBlockEntity;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class RttyRelayMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;

    public RttyRelayMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readBlockPos());
    }

    private RttyRelayMenu(int containerId, Inventory inventory, BlockPos blockPos) {
        super(HbmMenus.RTTY_RELAY.get(), containerId);
        this.blockPos = blockPos.immutable();
    }

    public RttyRelayMenu(int containerId, Inventory inventory, RadioTorchBlockEntity relay) {
        this(containerId, inventory, relay.getBlockPos());
    }

    public BlockPos blockPos() {
        return blockPos;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(blockPos) instanceof RadioTorchBlockEntity relay
                && relay.kind() == RadioTorchBlock.Kind.RELAY
                && player.distanceToSqr(blockPos.getX() + 0.5D, blockPos.getY() + 0.5D,
                blockPos.getZ() + 0.5D) < 256.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}

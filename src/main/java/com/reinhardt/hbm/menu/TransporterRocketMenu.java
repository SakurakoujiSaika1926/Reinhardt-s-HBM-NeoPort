package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Literal 22-slot inventory geometry from {@code ContainerTransporterRocket}. */
public final class TransporterRocketMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    private final String transporterName;

    public TransporterRocketMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, find(inventory, buffer.readBlockPos()));
    }

    public TransporterRocketMenu(int id, Inventory inventory, TransporterRocketBlockEntity transporter) {
        super(HbmMenus.TRANSPORTER_ROCKET.get(), id);
        this.container = transporter == null ? new SimpleContainer(TransporterRocketBlockEntity.SLOT_COUNT) : transporter;
        this.data = transporter == null ? new SimpleData(TransporterRocketBlockEntity.DATA_COUNT) : transporter.menuData();
        this.blockPos = transporter == null ? BlockPos.ZERO : transporter.getBlockPos().immutable();
        this.transporterName = transporter == null ? "Transporter" : transporter.transporterName();
        checkContainerSize(container, TransporterRocketBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, TransporterRocketBlockEntity.DATA_COUNT);
        for (int index = 0; index < 8; index++) {
            addSlot(new InputSlot(container, index, 8 + (index % 4) * 18, 34 + (index / 4) * 18));
            addSlot(new OutputSlot(container, 8 + index, 98 + (index % 4) * 18, 34 + (index / 4) * 18));
        }
        for (int index = 0; index < 4; index++) {
            addSlot(new IdentifierSlot(container, 16 + index, 8 + index * 18, 106));
        }
        for (int index = 0; index < 2; index++) {
            addSlot(new IdentifierSlot(container, 20 + index, 188 + index * 18, 90));
        }
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    public BlockPos blockPos() { return blockPos; }
    public String transporterName() { return transporterName; }
    public boolean hasRocket() { return data.get(0) != 0; }
    public int launchTicks() { return data.get(1); }
    public int thresholdExponent() { return data.get(2); }
    public int tankAmount(int tank) { return data.get(3 + tank * 3); }
    public int tankCapacity(int tank) { return data.get(4 + tank * 3); }
    public int tankTypeId(int tank) { return data.get(5 + tank * 3); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !slots.get(index).hasItem()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machineSlots = TransporterRocketBlockEntity.SLOT_COUNT;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof FluidIdentifierItem) {
            if (!moveItemStackTo(stack, 16, machineSlots, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, 8, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    private static TransporterRocketBlockEntity find(Inventory inventory, BlockPos pos) {
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        return entity instanceof TransporterRocketBlockEntity transporter ? transporter : null;
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 154 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 212));
    }

    private static final class InputSlot extends Slot {
        private InputSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(index, stack); }
    }
    private static final class OutputSlot extends Slot {
        private OutputSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
    private static final class IdentifierSlot extends Slot {
        private IdentifierSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof FluidIdentifierItem; }
    }
    private static final class SimpleData implements ContainerData {
        private final int[] values;
        private SimpleData(int size) { values = new int[size]; }
        @Override public int get(int index) { return index >= 0 && index < values.length ? values[index] : 0; }
        @Override public void set(int index, int value) { if (index >= 0 && index < values.length) values[index] = value; }
        @Override public int getCount() { return values.length; }
    }
}

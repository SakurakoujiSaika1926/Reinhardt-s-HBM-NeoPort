package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.RocketLaunchPadBlockEntity;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Exact five-slot layout from {@code ContainerLaunchPadRocket}. */
public final class RocketLaunchPadMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;

    public RocketLaunchPadMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, context(inventory, buffer.readBlockPos()));
    }

    private RocketLaunchPadMenu(int id, Inventory inventory, Context context) {
        this(id, inventory, context.pad(), context.pad().menuData(), context.pos());
    }

    public RocketLaunchPadMenu(int id, Inventory inventory, RocketLaunchPadBlockEntity pad, ContainerData data) {
        this(id, inventory, pad, data, pad.getBlockPos());
    }

    private RocketLaunchPadMenu(int id, Inventory inventory, Container container, ContainerData data, BlockPos blockPos) {
        super(HbmMenus.ROCKET_LAUNCH_PAD.get(), id);
        checkContainerSize(container, RocketLaunchPadBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, RocketLaunchPadBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.blockPos = blockPos;

        // Literal old ContainerLaunchPadRocket coordinates.
        addSlot(new ValidatedSlot(container, RocketLaunchPadBlockEntity.SLOT_ROCKET, 37, 21));
        addSlot(new ValidatedSlot(container, RocketLaunchPadBlockEntity.SLOT_DRIVE, 37, 39));
        addSlot(new ValidatedSlot(container, RocketLaunchPadBlockEntity.SLOT_BATTERY, 167, 90));
        addSlot(new ValidatedSlot(container, RocketLaunchPadBlockEntity.SLOT_FUEL_IN, 77, 21));
        addSlot(new TakeOnlySlot(container, RocketLaunchPadBlockEntity.SLOT_FUEL_OUT, 77, 39));
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < RocketLaunchPadBlockEntity.SLOT_COUNT) {
            if (!moveItemStackTo(stack, RocketLaunchPadBlockEntity.SLOT_COUNT, this.slots.size(), true)) return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            for (int machineSlot = 0; machineSlot < RocketLaunchPadBlockEntity.SLOT_COUNT && !moved; machineSlot++) {
                Slot target = this.slots.get(machineSlot);
                if (target.mayPlace(stack)) moved = moveItemStackTo(stack, machineSlot, machineSlot + 1, false);
            }
            if (!moved) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    @Override public boolean stillValid(Player player) { return this.container.stillValid(player); }
    public BlockPos blockPos() { return this.blockPos; }
    public long energy() { return Integer.toUnsignedLong(this.data.get(0)); }
    public int solidFuel() { return this.data.get(1); }
    public int solidFuelMax() { return Math.max(0, this.data.get(2)); }
    public int towerHeight() { return this.data.get(3); }
    public boolean canSeeSky() { return this.data.get(4) != 0; }
    public int tankAmount(int tank) { return tank < 0 || tank >= RocketLaunchPadBlockEntity.TANK_COUNT ? 0 : this.data.get(5 + tank * 3); }
    public int tankCapacity(int tank) { return tank < 0 || tank >= RocketLaunchPadBlockEntity.TANK_COUNT ? 0 : this.data.get(6 + tank * 3); }
    public int tankFluidId(int tank) { return tank < 0 || tank >= RocketLaunchPadBlockEntity.TANK_COUNT ? 0 : this.data.get(7 + tank * 3); }
    public RideableRocketData rocket() { return RideableRocketData.read(this.container.getItem(RocketLaunchPadBlockEntity.SLOT_ROCKET)); }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column + row * 9 + 9, 14 + column * 18, 154 + row * 18));
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 14 + column * 18, 212));
    }

    private static Context context(Inventory inventory, BlockPos pos) {
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        if (entity instanceof RocketLaunchPadBlockEntity pad) return new Context(pad, pos);
        throw new IllegalStateException("Rocket launch pad menu has no launch pad at " + pos);
    }

    private record Context(RocketLaunchPadBlockEntity pad, BlockPos pos) { }

    private static final class ValidatedSlot extends Slot {
        private ValidatedSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return this.container.canPlaceItem(this.index, stack); }
    }

    private static final class TakeOnlySlot extends Slot {
        private TakeOnlySlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
}

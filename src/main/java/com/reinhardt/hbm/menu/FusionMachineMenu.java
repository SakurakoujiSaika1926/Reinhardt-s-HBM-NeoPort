package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.block.FusionMachineBlock;
import com.reinhardt.hbm.blockentity.FusionMachineBlockEntity;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Menu for non-recipe fusion components, such as the klystron and breeder. */
public final class FusionMachineMenu extends AbstractContainerMenu {
    private static final int PLAYER_INVENTORY_SIZE = 27;
    private static final int HOTBAR_SIZE = 9;

    private final Container container;
    private final ContainerData data;
    private final FusionMachineBlock.Kind kind;
    private final BlockPos blockPos;
    private final int playerInventoryStart;
    private final int playerInventoryEnd;
    private final int hotbarStart;
    private final int hotbarEnd;

    public FusionMachineMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, containerAt(inventory, buffer.readBlockPos()),
                new SimpleContainerData(FusionMachineBlockEntity.DATA_COUNT));
    }

    public FusionMachineMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(HbmMenus.FUSION_MACHINE.get(), containerId);
        checkContainerSize(container, FusionMachineBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, FusionMachineBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.kind = container instanceof FusionMachineBlockEntity fusion
                ? fusion.kind()
                : FusionMachineBlock.Kind.KLYSTRON;
        this.blockPos = container instanceof FusionMachineBlockEntity fusion
                ? fusion.getBlockPos()
                : BlockPos.ZERO;

        addComponentSlots();
        this.playerInventoryStart = this.slots.size();
        addPlayerInventory(inventory);
        this.playerInventoryEnd = this.playerInventoryStart + PLAYER_INVENTORY_SIZE;
        this.hotbarStart = this.playerInventoryEnd;
        this.hotbarEnd = this.hotbarStart + HOTBAR_SIZE;
        addDataSlots(data);
    }

    private void addComponentSlots() {
        if (this.kind == FusionMachineBlock.Kind.KLYSTRON) {
            addSlot(new ValidatedSlot(this.container, FusionMachineBlockEntity.BATTERY_SLOT, 8, 72));
        } else if (this.kind == FusionMachineBlock.Kind.BREEDER) {
            addSlot(new ValidatedSlot(this.container, FusionMachineBlockEntity.BREEDER_FLUID_ID_SLOT, 26, 72));
            addSlot(new ValidatedSlot(this.container, FusionMachineBlockEntity.BREEDER_INPUT_SLOT, 48, 45));
            addSlot(new OutputSlot(this.container, FusionMachineBlockEntity.BREEDER_OUTPUT_SLOT, 112, 45));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size()) {
            return moved;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return moved;
        }

        ItemStack stack = slot.getItem();
        moved = stack.copy();
        if (index < this.playerInventoryStart) {
            if (!moveItemStackTo(stack, this.playerInventoryStart, this.hotbarEnd, true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        } else if (!moveItemStackTo(stack, 0, this.playerInventoryStart, false)) {
            if (index < this.playerInventoryEnd) {
                if (!moveItemStackTo(stack, this.hotbarStart, this.hotbarEnd, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, this.playerInventoryStart, this.playerInventoryEnd, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return moved;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    public BlockPos blockPos() { return this.blockPos; }
    public FusionMachineBlock.Kind kind() { return this.kind; }
    public long power() { return Integer.toUnsignedLong(this.data.get(1)); }
    public long maxPower() { return Integer.toUnsignedLong(this.data.get(2)); }
    public long outputTarget() { return Integer.toUnsignedLong(this.data.get(5)); }
    public long output() { return Integer.toUnsignedLong(this.data.get(6)); }
    public int neutronEnergy() { return this.data.get(9); }
    public int progress() { return this.data.get(10); }

    public int tankFluidId(int tank) {
        return this.data.get(18 + tank * 3);
    }

    public int tankAmount(int tank) {
        return this.data.get(19 + tank * 3);
    }

    public int tankCapacity(int tank) {
        return Math.max(1, this.data.get(20 + tank * 3));
    }

    public int tankScaled(int tank, int pixels) {
        return Math.min(pixels, this.tankAmount(tank) * pixels / this.tankCapacity(tank));
    }

    public int powerScaled(int pixels) {
        return (int) Math.min(pixels, this.power() * pixels / Math.max(1L, this.maxPower()));
    }

    public int progressScaled(int pixels) {
        return Math.min(pixels, this.progress() * pixels / 10_000);
    }

    private void addPlayerInventory(Inventory inventory) {
        int left = this.kind == FusionMachineBlock.Kind.KLYSTRON ? 17 : 8;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, left + column * 18, 118 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, left + column * 18, 176));
        }
    }

    private static Container containerAt(Inventory inventory, BlockPos pos) {
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        return entity instanceof FusionMachineBlockEntity fusion
                ? fusion
                : new SimpleContainer(FusionMachineBlockEntity.SLOT_COUNT);
    }

    private static class ValidatedSlot extends Slot {
        private ValidatedSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(this.index, stack);
        }
    }

    private static final class OutputSlot extends LegacyAchievementOutputSlot {
        private OutputSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}

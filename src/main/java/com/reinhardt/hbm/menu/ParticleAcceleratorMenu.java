package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.block.ParticleAcceleratorBlock;
import com.reinhardt.hbm.blockentity.ParticleAcceleratorBlockEntity;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.PACoilItem;
import com.reinhardt.hbm.registry.HbmMenus;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;

public class ParticleAcceleratorMenu extends AbstractContainerMenu {
    private static final int MACHINE_SLOT_COUNT = ParticleAcceleratorBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INVENTORY_START = MACHINE_SLOT_COUNT;
    private static final int PLAYER_INVENTORY_END = PLAYER_INVENTORY_START + 27;
    private static final int HOTBAR_START = PLAYER_INVENTORY_END;
    private static final int HOTBAR_END = HOTBAR_START + 9;

    private final Inventory playerInventory;
    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    private final ParticleAcceleratorBlock.Kind kind;

    public ParticleAcceleratorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, getContainer(playerInventory, buffer.readBlockPos()), new SimpleContainerData(ParticleAcceleratorBlockEntity.DATA_COUNT));
    }

    public ParticleAcceleratorMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(HbmMenus.PARTICLE_ACCELERATOR.get(), containerId);
        checkContainerSize(container, MACHINE_SLOT_COUNT);
        checkContainerDataCount(data, ParticleAcceleratorBlockEntity.DATA_COUNT);
        this.playerInventory = playerInventory;
        this.container = container;
        this.data = data;
        this.blockPos = container instanceof ParticleAcceleratorBlockEntity accelerator ? accelerator.getBlockPos() : BlockPos.ZERO;
        this.kind = container instanceof ParticleAcceleratorBlockEntity accelerator ? accelerator.kind() : ParticleAcceleratorBlock.Kind.SOURCE;

        addMachineSlots();
        addPlayerInventory(playerInventory, 8, 122);
        addDataSlots(data);
    }

    public BlockPos blockPos() {
        return this.blockPos;
    }

    public ParticleAcceleratorBlock.Kind kind() {
        return this.kind;
    }

    private void addMachineSlots() {
        switch (this.kind) {
            case SOURCE -> {
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.BATTERY_SLOT, 8, 72));
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, 62, 18));
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.INPUT_B_SLOT, 80, 18));
                addSlot(new OutputSlot(container, ParticleAcceleratorBlockEntity.OUTPUT_A_SLOT, 62, 45));
                addSlot(new OutputSlot(container, ParticleAcceleratorBlockEntity.OUTPUT_B_SLOT, 80, 45));
            }
            case RFC -> {
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.BATTERY_SLOT, 53, 72));
                addHiddenSlots(1, 4);
            }
            case QUADRUPOLE -> {
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.BATTERY_SLOT, 26, 72));
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, 71, 36));
                addHiddenSlots(2, 4);
            }
            case DIPOLE -> {
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.BATTERY_SLOT, 8, 72));
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, 89, 26));
                addHiddenSlots(2, 4);
            }
            case DETECTOR -> {
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.BATTERY_SLOT, 8, 72));
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, 62, 18));
                addSlot(new ValidatedSlot(container, ParticleAcceleratorBlockEntity.INPUT_B_SLOT, 80, 18));
                addSlot(new OutputSlot(container, ParticleAcceleratorBlockEntity.OUTPUT_A_SLOT, 62, 45));
                addSlot(new OutputSlot(container, ParticleAcceleratorBlockEntity.OUTPUT_B_SLOT, 80, 45));
            }
            case BEAMLINE -> addHiddenSlots(0, 4);
        }
    }

    private void addHiddenSlots(int start, int end) {
        for (int slot = start; slot <= end; slot++) {
            addSlot(new HiddenSlot(container, slot));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return moved;
        }
        ItemStack stack = slot.getItem();
        moved = stack.copy();

        if (index >= ParticleAcceleratorBlockEntity.OUTPUT_A_SLOT && index <= ParticleAcceleratorBlockEntity.OUTPUT_B_SLOT) {
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        } else if (index < MACHINE_SLOT_COUNT) {
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) return ItemStack.EMPTY;
        } else if (BatteryPackItem.isBattery(stack)) {
            if (!moveItemStackTo(stack, ParticleAcceleratorBlockEntity.BATTERY_SLOT, ParticleAcceleratorBlockEntity.BATTERY_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof PACoilItem && (this.kind == ParticleAcceleratorBlock.Kind.QUADRUPOLE || this.kind == ParticleAcceleratorBlock.Kind.DIPOLE)) {
            if (!moveItemStackTo(stack, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, ParticleAcceleratorBlockEntity.INPUT_A_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (this.kind == ParticleAcceleratorBlock.Kind.SOURCE) {
            if (!moveItemStackTo(stack, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, ParticleAcceleratorBlockEntity.INPUT_B_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (this.kind == ParticleAcceleratorBlock.Kind.DETECTOR && isDetectorHelper(stack)) {
            if (!moveItemStackTo(stack, ParticleAcceleratorBlockEntity.INPUT_A_SLOT, ParticleAcceleratorBlockEntity.INPUT_B_SLOT + 1, false)) return ItemStack.EMPTY;
        } else if (index < PLAYER_INVENTORY_END) {
            if (!moveItemStackTo(stack, HOTBAR_START, HOTBAR_END, false)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, PLAYER_INVENTORY_END, false)) {
            return ItemStack.EMPTY;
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

    public long power() { return combineShorts(data.get(0), data.get(1)); }
    public long maxPower() { return Math.max(1L, combineShorts(data.get(2), data.get(3))); }
    public int coldAmount() { return data.get(4); }
    public int hotAmount() { return data.get(5); }
    public int coolantCapacity() { return Math.max(1, data.get(6)); }
    public float temperature() { return data.get(7) / 10.0F; }
    public float targetTemperature() { return data.get(8) / 10.0F; }
    public int stateOrdinal() { return data.get(9); }
    public int lastSpeed() { return data.get(10); }
    public int debugSpeed() { return data.get(11); }
    public int dirLower() { return data.get(12); }
    public int dirUpper() { return data.get(13); }
    public int dirRedstone() { return data.get(14); }
    public int threshold() { return (int) combineShorts(data.get(15), data.get(16)); }

    public int powerScaled(int pixels) {
        return Math.min(pixels, (int) (power() * pixels / maxPower()));
    }

    public int tankScaled(int amount, int pixels) {
        return Math.min(pixels, amount * pixels / coolantCapacity());
    }

    public String directionName(int dir) {
        return switch (Math.floorMod(dir, 4)) {
            case 1 -> "east";
            case 2 -> "south";
            case 3 -> "west";
            default -> "north";
        };
    }

    private boolean isDetectorHelper(ItemStack stack) {
        return !stack.isEmpty() && this.playerInventory.player.level().getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.PARTICLE_ACCELERATOR.get())
                .stream()
                .map(RecipeHolder::value)
                .anyMatch(recipe -> ItemStack.isSameItemSameComponents(recipe.output1().getCraftingRemainingItem(), stack)
                        || ItemStack.isSameItemSameComponents(recipe.output2().getCraftingRemainingItem(), stack));
    }

    private static long combineShorts(int high, int low) {
        return Math.max(0, high) * 32_768L + Math.max(0, low);
    }

    private void addPlayerInventory(Inventory inventory, int left, int top) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, left + column * 18, top + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, left + column * 18, top + 58));
        }
    }

    private static Container getContainer(Inventory playerInventory, BlockPos pos) {
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(pos);
        return blockEntity instanceof ParticleAcceleratorBlockEntity accelerator ? accelerator : new SimpleContainer(MACHINE_SLOT_COUNT);
    }

    private static class ValidatedSlot extends Slot {
        private ValidatedSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(this.index, stack);
        }
    }

    private static final class OutputSlot extends LegacyAchievementOutputSlot {
        private OutputSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    private static final class HiddenSlot extends Slot {
        private HiddenSlot(Container container, int slot) {
            super(container, slot, -10_000, -10_000);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean isActive() {
            return false;
        }
    }
}

package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.MilkReformerBlockEntity;
import com.reinhardt.hbm.blockentity.ShredderBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.registry.HbmFluids;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

public class MilkReformerMenu extends AbstractContainerMenu {
    private static final int MACHINE_SLOT_COUNT = MilkReformerBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INVENTORY_START = MACHINE_SLOT_COUNT;
    private static final int PLAYER_INVENTORY_END = PLAYER_INVENTORY_START + 27;
    private static final int HOTBAR_START = PLAYER_INVENTORY_END;
    private static final int HOTBAR_END = HOTBAR_START + 9;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;

    public MilkReformerMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readBlockPos());
    }

    private MilkReformerMenu(int containerId, Inventory playerInventory, BlockPos blockPos) {
        this(containerId, playerInventory, getContainer(playerInventory, blockPos),
                new SimpleContainerData(MilkReformerBlockEntity.DATA_COUNT), blockPos);
    }

    public MilkReformerMenu(int containerId, Inventory playerInventory, Container container,
                            ContainerData data, BlockPos blockPos) {
        super(HbmMenus.MILK_REFORMER.get(), containerId);
        checkContainerSize(container, MACHINE_SLOT_COUNT);
        checkContainerDataCount(data, MilkReformerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.blockPos = blockPos.immutable();

        this.addSlot(new ValidatedSlot(container, MilkReformerBlockEntity.BATTERY_SLOT, 79, 8));
        this.addSlot(new ValidatedSlot(container, MilkReformerBlockEntity.MILK_SLOT, 45, 88));
        this.addSlot(new Slot(container, MilkReformerBlockEntity.BUCKET_OUTPUT_SLOT, 45, 106) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        addPlayerInventory(playerInventory, 8, 156);
        addDataSlots(data);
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
        if (index < MACHINE_SLOT_COUNT) {
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (ShredderBlockEntity.isBattery(stack)) {
            if (!moveItemStackTo(stack, MilkReformerBlockEntity.BATTERY_SLOT,
                    MilkReformerBlockEntity.BATTERY_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(Items.MILK_BUCKET)) {
            if (!moveItemStackTo(stack, MilkReformerBlockEntity.MILK_SLOT,
                    MilkReformerBlockEntity.MILK_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < PLAYER_INVENTORY_END) {
            if (!moveItemStackTo(stack, HOTBAR_START, HOTBAR_END, false)) {
                return ItemStack.EMPTY;
            }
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

    public BlockPos blockPos() {
        return this.blockPos;
    }

    public int energy() { return this.data.get(0); }
    public int lastInput() { return this.data.get(1); }
    public int progress() { return this.data.get(2); }
    public int processTime() { return Math.max(1, this.data.get(3)); }
    public int usage() { return Math.max(1, this.data.get(4)); }

    public HbmFluidDefinition emilk() { return HbmFluids.byOldId(this.data.get(5)).orElse(HbmFluids.none()); }
    public int emilkAmount() { return this.data.get(6); }
    public HbmFluidDefinition cmilk() { return HbmFluids.byOldId(this.data.get(7)).orElse(HbmFluids.none()); }
    public int cmilkAmount() { return this.data.get(8); }
    public HbmFluidDefinition cream() { return HbmFluids.byOldId(this.data.get(9)).orElse(HbmFluids.none()); }
    public int creamAmount() { return this.data.get(10); }

    public int energyScaled(int pixels) {
        return Math.min(pixels, (int) (this.energy() * (long) pixels / MilkReformerBlockEntity.MAX_POWER));
    }

    public int progressScaled(int pixels) {
        return Math.min(pixels, this.progress() * pixels / this.processTime());
    }

    public int milkInputAmount() {
        return Math.max(0, this.data.get(11));
    }

    private void addPlayerInventory(Inventory inventory, int left, int top) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, column + row * 9 + 9,
                        left + column * 18, top + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, left + column * 18, top + 58));
        }
    }

    private static Container getContainer(Inventory playerInventory, BlockPos pos) {
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(pos);
        return blockEntity instanceof MilkReformerBlockEntity reformer
                ? reformer : new SimpleContainer(MACHINE_SLOT_COUNT);
    }

    private static final class ValidatedSlot extends Slot {
        private ValidatedSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(this.index, stack);
        }
    }
}

package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.MissileAssemblyMachineBlockEntity;
import com.reinhardt.hbm.blockentity.RocketAssemblyMachineBlockEntity;
import com.reinhardt.hbm.item.CustomRocketItem;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.VotvDriveItem;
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

/**
 * Direct modern counterpart of ContainerMachineRocketAssembly.  The five
 * stage triples deliberately occupy one visible layer at a time, exactly as
 * SlotLayer did in 1.7.10; all 27 machine slots remain part of the same real
 * inventory so the resulting rocket can later be deconstructed losslessly.
 */
public final class RocketAssemblyMenu extends AbstractContainerMenu {
    public static final int MACHINE_SLOTS = 27;
    private static final int MAX_STAGES = 5;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    private int currentStage;

    public RocketAssemblyMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, containerAt(inventory, buffer.readBlockPos()),
                new SimpleContainerData(RocketAssemblyMachineBlockEntity.DATA_COUNT));
    }

    public RocketAssemblyMenu(int containerId, Inventory inventory, RocketAssemblyMachineBlockEntity machine) {
        this(containerId, inventory, machine, machine.menuData());
    }

    private RocketAssemblyMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(HbmMenus.ROCKET_ASSEMBLY.get(), containerId);
        checkContainerSize(container, MACHINE_SLOTS);
        checkContainerDataCount(data, RocketAssemblyMachineBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.blockPos = container instanceof BlockEntity blockEntity ? blockEntity.getBlockPos().immutable() : BlockPos.ZERO;

        // Capsule; modern satellite items are also a valid old satellite payload.
        addSlot(new CapsuleSlot(container, 0, 18, 13));

        // Five overlaid source-style stage triples: fuselage, legs/fins, engine.
        for (int stage = 0; stage < MAX_STAGES; stage++) {
            int firstSlot = 1 + stage * 3;
            addSlot(new StagePartSlot(container, firstSlot, 18, 44, stage, MissilePartItem.Type.FUSELAGE));
            addSlot(new StagePartSlot(container, firstSlot + 1, 18, 62, stage, MissilePartItem.Type.FINS));
            addSlot(new StagePartSlot(container, firstSlot + 2, 18, 80, stage, MissilePartItem.Type.THRUSTER));
        }

        // Slot 16 intentionally accepts a finished rocket as well as emitting one.
        addSlot(new RocketSlot(container, 16, 42, 91));

        // Each stage owns its own source/destination VOTV-drive pair.
        for (int stage = 0; stage < MAX_STAGES; stage++) {
            addSlot(new DriveSlot(container, 17 + stage * 2, 161, 54, stage));
            addSlot(new DriveSlot(container, 18 + stage * 2, 170, 87, stage));
        }

        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        // ContainerMachineRocketAssembly rejects shift-clicks from the player
        // inventory.  Retaining that rule prevents a one-click insertion from
        // bypassing the deliberately layered construction workflow.
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    public BlockPos blockPos() {
        return this.blockPos;
    }

    public boolean canConstruct() {
        return this.data.get(14) != 0;
    }

    public boolean canDeconstruct() {
        return this.data.get(15) != 0;
    }

    public int currentStage() {
        return this.currentStage;
    }

    public void setCurrentStage(int stage) {
        this.currentStage = Math.max(0, Math.min(MAX_STAGES - 1, stage));
    }

    public int stageCount() {
        int count = 0;
        for (int stage = 0; stage < MAX_STAGES; stage++) {
            int firstSlot = 1 + stage * 3;
            if (!this.container.getItem(firstSlot).isEmpty()
                    || !this.container.getItem(firstSlot + 1).isEmpty()
                    || !this.container.getItem(firstSlot + 2).isEmpty()) {
                count = stage + 1;
            }
        }
        return count;
    }

    public ItemStack part(int slot) {
        return slot >= 0 && slot < MACHINE_SLOTS ? this.container.getItem(slot) : ItemStack.EMPTY;
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 142 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 200));
        }
    }

    private static Container containerAt(Inventory inventory, BlockPos pos) {
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        return entity instanceof RocketAssemblyMachineBlockEntity machine && machine.machineId().equals("machine_rocket_assembly")
                ? machine : new SimpleContainer(MACHINE_SLOTS);
    }

    private abstract class LayeredSlot extends Slot {
        private final int stage;

        private LayeredSlot(Container container, int slot, int x, int y, int stage) {
            super(container, slot, x, y);
            this.stage = stage;
        }

        @Override
        public boolean isActive() {
            return this.stage == currentStage;
        }
    }

    private static final class CapsuleSlot extends Slot {
        private CapsuleSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(this.index, stack);
        }
    }

    private final class StagePartSlot extends LayeredSlot {
        private final MissilePartItem.Type type;

        private StagePartSlot(Container container, int slot, int x, int y, int stage, MissilePartItem.Type type) {
            super(container, slot, x, y, stage);
            this.type = type;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            MissilePartItem.Definition definition = MissilePartItem.definition(stack);
            return definition != null && definition.type() == this.type && this.container.canPlaceItem(this.index, stack);
        }
    }

    private static final class RocketSlot extends Slot {
        private RocketSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof CustomRocketItem;
        }
    }

    private final class DriveSlot extends LayeredSlot {
        private DriveSlot(Container container, int slot, int x, int y, int stage) {
            super(container, slot, x, y, stage);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.getItem() instanceof VotvDriveItem && this.container.canPlaceItem(this.index, stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}

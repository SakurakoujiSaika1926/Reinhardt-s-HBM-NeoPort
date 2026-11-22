package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.OrbitalStationLauncherBlockEntity;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.RideableRocketData;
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

/** Exact 29-slot source layout of ContainerOrbitalStationLauncher. */
public final class OrbitalStationLauncherMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    private int currentStage;

    public OrbitalStationLauncherMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, at(inventory, buffer.readBlockPos()), new SimpleContainerData(OrbitalStationLauncherBlockEntity.DATA_COUNT));
    }

    public OrbitalStationLauncherMenu(int id, Inventory inventory, OrbitalStationLauncherBlockEntity launcher, ContainerData data) {
        this(id, inventory, (Container) launcher, data);
    }

    private OrbitalStationLauncherMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(HbmMenus.ORBITAL_STATION_LAUNCHER.get(), id);
        checkContainerSize(container, OrbitalStationLauncherBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, OrbitalStationLauncherBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.blockPos = container instanceof BlockEntity blockEntity ? blockEntity.getBlockPos() : BlockPos.ZERO;

        addSlot(new DriveSlot(container, OrbitalStationLauncherBlockEntity.SLOT_DRIVE, 42, 55, -1));
        addSlot(new FuelInputSlot(container, OrbitalStationLauncherBlockEntity.SLOT_FUEL_IN, 42, 73));
        addSlot(new OutputSlot(container, OrbitalStationLauncherBlockEntity.SLOT_FUEL_OUT, 42, 91));
        addSlot(new CapsuleSlot(container, OrbitalStationLauncherBlockEntity.SLOT_CAPSULE, 18, 13));
        for (int stage = 0; stage < RideableRocketData.MAX_STAGES; stage++) {
            int first = OrbitalStationLauncherBlockEntity.STAGE_FIRST + stage * 3;
            addSlot(new StageSlot(container, first, 18, 44, stage, MissilePartItem.Type.FUSELAGE));
            addSlot(new StageSlot(container, first + 1, 18, 62, stage, MissilePartItem.Type.FINS));
            addSlot(new StageSlot(container, first + 2, 18, 80, stage, MissilePartItem.Type.THRUSTER));
        }
        for (int stage = 0; stage < RideableRocketData.MAX_STAGES; stage++) {
            int first = OrbitalStationLauncherBlockEntity.STAGE_DRIVE_FIRST + stage * 2;
            addSlot(new DriveSlot(container, first, 161, 54, stage));
            addSlot(new DriveSlot(container, first + 1, 170, 87, stage));
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 142 + row * 18));
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 200));
        addDataSlots(data);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
    public BlockPos blockPos() { return blockPos; }
    public int currentStage() { return currentStage; }
    public void setCurrentStage(int stage) { currentStage = Math.max(0, Math.min(RideableRocketData.MAX_STAGES - 1, stage)); }
    public int stageCount() {
        int count = 0;
        for (int stage = 0; stage < RideableRocketData.MAX_STAGES; stage++) {
            int first = OrbitalStationLauncherBlockEntity.STAGE_FIRST + stage * 3;
            if (!container.getItem(first).isEmpty() || !container.getItem(first + 1).isEmpty() || !container.getItem(first + 2).isEmpty()) count = stage + 1;
        }
        return count;
    }
    public RideableRocketData rocket() {
        ItemStack capsule = container.getItem(OrbitalStationLauncherBlockEntity.SLOT_CAPSULE);
        if (capsule.isEmpty()) return null;
        RideableRocketData data = new RideableRocketData(capsule);
        for (int stage = 0; stage < RideableRocketData.MAX_STAGES; stage++) {
            int first = OrbitalStationLauncherBlockEntity.STAGE_FIRST + stage * 3;
            ItemStack fuselage = container.getItem(first);
            ItemStack fins = container.getItem(first + 1);
            ItemStack thruster = container.getItem(first + 2);
            if (fuselage.isEmpty() && fins.isEmpty() && thruster.isEmpty()) break;
            data = data.addStage(fuselage, fins, thruster, fuselage.getCount(), thruster.getCount());
        }
        return data;
    }
    public int solidFuel() { return data.get(0); }
    public int solidFuelMax() { return data.get(1); }
    public boolean hasDockedRocket() { return data.get(2) != 0; }
    public int tankAmount(int tank) { return tank < 0 || tank >= OrbitalStationLauncherBlockEntity.TANK_COUNT ? 0 : data.get(3 + tank * 3); }
    public int tankCapacity(int tank) { return tank < 0 || tank >= OrbitalStationLauncherBlockEntity.TANK_COUNT ? 0 : data.get(4 + tank * 3); }
    public int tankFluid(int tank) { return tank < 0 || tank >= OrbitalStationLauncherBlockEntity.TANK_COUNT ? 0 : data.get(5 + tank * 3); }

    private static Container at(Inventory inventory, BlockPos pos) {
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        return entity instanceof OrbitalStationLauncherBlockEntity launcher ? launcher
                : new SimpleContainer(OrbitalStationLauncherBlockEntity.SLOT_COUNT);
    }

    private abstract class LayerSlot extends Slot {
        private final int stage;
        private LayerSlot(Container container, int slot, int x, int y, int stage) { super(container, slot, x, y); this.stage = stage; }
        @Override public boolean isActive() { return stage < 0 || stage == currentStage; }
    }
    private final class DriveSlot extends LayerSlot {
        private DriveSlot(Container container, int slot, int x, int y, int stage) { super(container, slot, x, y, stage); }
        @Override public boolean mayPlace(ItemStack stack) { return VotvDriveItem.isDrive(stack) && this.container.canPlaceItem(this.index, stack); }
        @Override public int getMaxStackSize() { return 1; }
    }
    private static final class FuelInputSlot extends Slot {
        private FuelInputSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return this.container.canPlaceItem(this.index, stack); }
    }
    private static final class OutputSlot extends Slot {
        private OutputSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
    private static final class CapsuleSlot extends Slot {
        private CapsuleSlot(Container container, int slot, int x, int y) { super(container, slot, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return this.container.canPlaceItem(this.index, stack); }
    }
    private final class StageSlot extends LayerSlot {
        private final MissilePartItem.Type type;
        private StageSlot(Container container, int slot, int x, int y, int stage, MissilePartItem.Type type) { super(container, slot, x, y, stage); this.type = type; }
        @Override public boolean mayPlace(ItemStack stack) {
            MissilePartItem.Definition definition = MissilePartItem.definition(stack);
            return definition != null && definition.type() == type && this.container.canPlaceItem(this.index, stack);
        }
    }
}

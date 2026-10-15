package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.block.LegacyNukeBlock;
import com.reinhardt.hbm.block.LegacyNukeDefinition;
import com.reinhardt.hbm.blockentity.LegacyNukeBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class LegacyNukeMenu extends AbstractContainerMenu {
    private final Container container;
    private final LegacyNukeDefinition definition;
    private final int machineSlots;
    private final int playerStart;
    private final LegacyNukeBlockEntity nuke;
    private final ContainerData data;

    public LegacyNukeMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, contextAt(inventory, buffer));
    }

    public LegacyNukeMenu(int containerId, Inventory inventory, LegacyNukeBlockEntity container) {
        this(containerId, inventory, container, container.definition());
    }

    private LegacyNukeMenu(int containerId, Inventory inventory, MenuContext context) {
        this(containerId, inventory, context.container(), context.definition());
    }

    private LegacyNukeMenu(int containerId, Inventory inventory, Container container, LegacyNukeDefinition definition) {
        super(HbmMenus.LEGACY_NUKE.get(), containerId);
        this.container = container;
        this.definition = definition;
        this.nuke = container instanceof LegacyNukeBlockEntity legacyNuke ? legacyNuke : null;
        this.data = createData(inventory, this.nuke);
        this.machineSlots = this.definition.slotCount();
        this.playerStart = machineSlots;
        for (int slot = 0; slot < machineSlots; slot++) {
            addSlot(new ManualSlot(container, slot, this.definition.slotX(slot), this.definition.slotY(slot), this.definition.isCustom() ? 64 : 64));
        }
        // The legacy containers already store the absolute inventory origin.
        // Applying the old metadata offset a second time moves tall layouts.
        addPlayerInventory(inventory, this.definition.playerLeft(), this.definition.playerTop());
        addDataSlots(this.data);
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

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || index < machineSlots) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack original = slot.getItem().copy();
        if (!moveItemStackTo(slot.getItem(), 0, machineSlots, false)) return ItemStack.EMPTY;
        if (slot.getItem().isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }

    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
    public boolean isReady() { return container instanceof LegacyNukeBlockEntity nuke && nuke.isReady(); }
    public boolean isFilled() { return container instanceof LegacyNukeBlockEntity nuke && nuke.isFilled(); }
    public boolean slotHasExpectedItem(int slot) { return container instanceof LegacyNukeBlockEntity nuke && nuke.slotHasExpectedItem(slot); }
    public LegacyNukeDefinition definition() { return definition; }
    public int balefireTimer() { return data.get(0); }
    public boolean balefireStarted() { return data.get(1) != 0; }
    public int balefireBatteryType() { return data.get(2); }
    public float payloadTnt() { return payloadFloat(3); }
    public float payloadNuke() { return payloadFloat(5); }
    public float payloadHydro() { return payloadFloat(7); }
    public float payloadAmat() { return payloadFloat(9); }
    public float payloadDirty() { return payloadFloat(11); }
    public float payloadSchrab() { return payloadFloat(13); }
    public float payloadEuph() { return payloadFloat(15); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (definition != LegacyNukeDefinition.BALEFIRE || nuke == null) {
            return false;
        }
        if (id == 0) {
            return nuke.startBalefireTimer();
        }
        if (id >= 1_001 && id <= 1_999) {
            nuke.setBalefireTimerSeconds(id - 1_000);
            return true;
        }
        return false;
    }

    private static ContainerData createData(Inventory inventory, LegacyNukeBlockEntity nuke) {
        if (inventory.player.level().isClientSide || nuke == null) {
            return new SimpleContainerData(17);
        }
        return new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> nuke.balefireTimer();
                    case 1 -> nuke.balefireStarted() ? 1 : 0;
                    case 2 -> nuke.balefireBatteryType();
                    // ClientboundContainerSetDataPacket writes a signed short,
                    // not a full int. Split each IEEE-754 payload value into
                    // two words so custom-bomb levels survive menu sync exactly.
                    case 3 -> floatWord(nuke.tnt, false);
                    case 4 -> floatWord(nuke.tnt, true);
                    case 5 -> floatWord(nuke.nuke, false);
                    case 6 -> floatWord(nuke.nuke, true);
                    case 7 -> floatWord(nuke.hydro, false);
                    case 8 -> floatWord(nuke.hydro, true);
                    case 9 -> floatWord(nuke.amat, false);
                    case 10 -> floatWord(nuke.amat, true);
                    case 11 -> floatWord(nuke.dirty, false);
                    case 12 -> floatWord(nuke.dirty, true);
                    case 13 -> floatWord(nuke.schrab, false);
                    case 14 -> floatWord(nuke.schrab, true);
                    case 15 -> floatWord(nuke.euph, false);
                    case 16 -> floatWord(nuke.euph, true);
                    default -> 0;
                };
            }

            @Override public void set(int index, int value) { }
            @Override public int getCount() { return 17; }
        };
    }

    private float payloadFloat(int lowWordIndex) {
        int bits = (data.get(lowWordIndex) & 0xFFFF)
                | ((data.get(lowWordIndex + 1) & 0xFFFF) << 16);
        return Float.intBitsToFloat(bits);
    }

    private static int floatWord(float value, boolean high) {
        int bits = Float.floatToRawIntBits(value);
        return high ? bits >>> 16 : bits & 0xFFFF;
    }

    private static MenuContext contextAt(Inventory inventory, RegistryFriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        LegacyNukeDefinition networkDefinition = readDefinition(buffer);
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        if (entity instanceof LegacyNukeBlockEntity nuke) {
            return new MenuContext(nuke, nuke.definition());
        }
        BlockState state = inventory.player.level().getBlockState(pos);
        if (state.getBlock() instanceof LegacyNukeBlock block) {
            LegacyNukeDefinition blockDefinition = block.definition();
            return new MenuContext(new SimpleContainer(blockDefinition.slotCount()), blockDefinition);
        }
        return new MenuContext(new SimpleContainer(networkDefinition.slotCount()), networkDefinition);
    }

    private static LegacyNukeDefinition readDefinition(RegistryFriendlyByteBuf buffer) {
        if (buffer.readableBytes() <= 0) {
            return LegacyNukeDefinition.CUSTOM;
        }
        int ordinal = buffer.readVarInt();
        LegacyNukeDefinition[] values = LegacyNukeDefinition.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : LegacyNukeDefinition.CUSTOM;
    }

    private record MenuContext(Container container, LegacyNukeDefinition definition) {}

    private static final class ManualSlot extends Slot {
        private final int maxStackSize;
        private ManualSlot(Container container, int slot, int x, int y, int maxStackSize) {
            super(container, slot, x, y);
            this.maxStackSize = maxStackSize;
        }
        @Override public boolean mayPlace(ItemStack stack) { return true; }
        @Override public int getMaxStackSize() { return maxStackSize; }
    }
}

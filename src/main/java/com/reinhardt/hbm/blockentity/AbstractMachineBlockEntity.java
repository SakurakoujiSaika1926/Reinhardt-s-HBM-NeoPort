package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.power.PowerEndpoint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Shared plumbing for single-core HBM machines: item slots, fluid tanks, buffer
 * energy, menu data, container/capability boilerplate and block-update packets.
 *
 * <p>Concrete machines keep only their own state and work logic; this class
 * deliberately knows nothing about a specific machine id. It replaces the
 * generic half of {@link LegacyMachineBlockEntity} so that ported machines do
 * not each re-implement the same container, sync and power-endpoint code.
 *
 * <p>The menu data layout keeps the historic 17-wide contract used by the
 * existing machine menus: indices 0-3 are energy, last input, progress and
 * completed count; machines that need more override
 * {@link #getMenuData(int)} / {@link #setMenuData(int, int)}.
 */
public abstract class AbstractMachineBlockEntity extends BlockEntity
        implements PowerEndpoint, MachineInventory, WorldlyContainer, MenuProvider {
    /** Width kept identical to the legacy machine contract so menus stay compatible. */
    public static final int DATA_COUNT = 17;
    public static final int MENU_ENERGY = 0;
    public static final int MENU_LAST_INPUT = 1;
    public static final int MENU_PROGRESS = 2;
    public static final int MENU_COMPLETED = 3;

    protected final NonNullList<ItemStack> items;
    protected final int[] slotsForFace;
    protected final HbmFluidTank[] tanks;
    protected long energy;
    protected long lastInput;
    protected int progress;
    protected int completed;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return AbstractMachineBlockEntity.this.getMenuData(index);
        }

        @Override
        public void set(int index, int value) {
            AbstractMachineBlockEntity.this.setMenuData(index, value);
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    protected AbstractMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
                                         int slots, int... tankCapacities) {
        super(type, pos, state);
        this.items = NonNullList.withSize(slots, ItemStack.EMPTY);
        this.slotsForFace = createSlots(slots);
        this.tanks = new HbmFluidTank[tankCapacities.length];
        for (int index = 0; index < tankCapacities.length; index++) {
            this.tanks[index] = new HbmFluidTank(tankCapacities[index]);
        }
    }

    // ---------------------------------------------------------------------
    // Per-machine contract
    // ---------------------------------------------------------------------

    /** Registry path of the machine block, e.g. {@code machine_rtg_grey}. */
    public abstract String machineId();

    /** False for machines operated directly on the block with no container GUI. */
    public boolean hasMenu() {
        return true;
    }

    /** Stored energy limit; 0 disables the buffer entirely. */
    public long energyCapacity() {
        return 0L;
    }

    /** Current buffer contents, readable by menus and RTTY providers. */
    public long energyStored() {
        return this.energy;
    }

    /** Energy requested from the network per tick while not full. */
    public long energyDemandPerTick() {
        return 0L;
    }

    /** True for machines that only supply energy to the network. */
    public boolean energyOutput() {
        return false;
    }

    /** Nominal work duration in ticks, used for status text and menu data. */
    public int processTime() {
        return 1;
    }

    /** First output slot; defaults to "no output column". */
    public int outputStart() {
        return this.items.size();
    }

    // ---------------------------------------------------------------------
    // Menu data
    // ---------------------------------------------------------------------

    public ContainerData menuData() {
        return this.data;
    }

    /**
     * Client-side animation clock shared by machine renderers. Machines that
     * need a smoothed clock can override it; the level game time is correct for
     * renderers that only interpolate by {@code partialTick}.
     */
    public double clientRenderGameTime() {
        return this.level == null ? 0.0D : (double) this.level.getGameTime();
    }

    protected int getMenuData(int index) {
        return switch (index) {
            case MENU_ENERGY -> (int) this.energy;
            case MENU_LAST_INPUT -> lastInputAsInt();
            case MENU_PROGRESS -> this.progress;
            case MENU_COMPLETED -> this.completed;
            default -> 0;
        };
    }

    protected void setMenuData(int index, int value) {
        switch (index) {
            case MENU_ENERGY -> this.energy = Math.max(0, value);
            case MENU_LAST_INPUT -> this.lastInput = Math.max(0, value);
            case MENU_PROGRESS -> this.progress = Math.max(0, value);
            case MENU_COMPLETED -> this.completed = Math.max(0, value);
            default -> {
            }
        }
    }

    /**
     * Whether the given dummy position may expose this machine's item/fluid
     * automation. Single-block machines have no dummies; multiblocks override
     * this with their legacy {@code getConPos()} table.
     */
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return true;
    }

    protected int lastInputAsInt() {
        return (int) Math.min(Integer.MAX_VALUE, this.lastInput);
    }

    // ---------------------------------------------------------------------
    // Container
    // ---------------------------------------------------------------------

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return isValidSlot(slot) ? this.items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (!isValidSlot(slot) || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack result = this.items.get(slot).split(amount);
        if (this.items.get(slot).isEmpty()) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!isValidSlot(slot)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = this.items.get(slot);
        this.items.set(slot, ItemStack.EMPTY);
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!isValidSlot(slot)) {
            return;
        }
        this.items.set(slot, stack.copyWithCount(Math.min(stack.getCount(), getMaxStackSize())));
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isValidSlot(slot) && !stack.isEmpty();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return this.slotsForFace;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= outputStart();
    }

    @Override
    public boolean stillValid(Player player) {
        return MachineDummyMenuAccess.stillValid(this, player);
    }

    @Override
    public void clearContent() {
        this.items.replaceAll(ignored -> ItemStack.EMPTY);
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.reinhardtshbm." + machineId());
    }

    /**
     * The client menu constructor starts by reading the owning block position,
     * so every machine menu must ship it with the open-screen payload. Without
     * this the custom payload is empty and the client aborts the screen open
     * with a network protocol error.
     */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.worldPosition);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        // Machines without a GUI return null and operate on the block instead.
        return null;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) {
                Block.popResource(level, pos, stack);
            }
        }
        this.items.clear();
    }

    protected boolean isValidSlot(int slot) {
        return slot >= 0 && slot < this.items.size();
    }

    protected static int[] createSlots(int count) {
        int[] slots = new int[count];
        for (int slot = 0; slot < count; slot++) {
            slots[slot] = slot;
        }
        return slots;
    }

    // ---------------------------------------------------------------------
    // Block updates
    // ---------------------------------------------------------------------

    protected void setChangedAndSync() {
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // ---------------------------------------------------------------------
    // Power endpoint
    // ---------------------------------------------------------------------

    @Override
    public BlockPos getPowerPos() {
        return this.worldPosition;
    }

    @Override
    public long getAvailableOutput() {
        return energyOutput() ? this.energy : 0L;
    }

    @Override
    public long getRequestedInput() {
        long capacity = energyCapacity();
        if (energyOutput() || capacity <= 0L || this.energy >= capacity) {
            return 0L;
        }
        return Math.min(Math.max(0L, energyDemandPerTick()), capacity - this.energy);
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        if (energyOutput()) {
            this.energy = Math.max(0L, this.energy - Math.max(0L, usedOutput));
        } else {
            this.energy = Math.min(energyCapacity(), this.energy + Math.max(0L, receivedInput));
        }
        this.lastInput = Math.max(0L, receivedInput);
        setChanged();
    }

    @Override
    public Component getPowerStatus() {
        return Component.translatable("message.reinhardtshbm.machine.power",
                Component.translatable("block.reinhardtshbm." + machineId()),
                this.lastInput, this.energy, energyCapacity(), this.progress, processTime(), this.completed);
    }
}

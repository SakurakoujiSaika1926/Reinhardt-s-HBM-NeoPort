package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.item.RtgPelletItem;
import com.reinhardt.hbm.menu.RtgMenu;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineRTG}: the grey RTG burns decay
 * pellets for a capped heat value and turns it into buffer energy.
 *
 * <p>This is the pattern-setting machine for the LegacyMachineBlockEntity
 * split: it owns its fifteen pellet slots, its heat value and its connector
 * mask; the container, sync and power boilerplate comes from
 * {@link AbstractMachineBlockEntity}.
 */
public final class RtgMachineBlockEntity extends AbstractMachineBlockEntity
        implements ClientRenderNeighborSnapshot {
    public static final String MACHINE_ID = "machine_rtg_grey";
    public static final int SLOTS = 15;
    public static final long MAX_ENERGY = 100_000L;
    /** 1.7.10 GUIMachineRTG reads heat from menu index 4. */
    private static final int MENU_HEAT = 4;
    private static final long ENERGY_PER_HEAT = 5L;

    private int heat;
    private volatile RenderNeighborSnapshot renderNeighborSnapshot = RenderNeighborSnapshot.EMPTY;

    public RtgMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.RTG_MACHINE.get(), pos, state, SLOTS);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RtgMachineBlockEntity machine) {
        if (level.isClientSide) {
            // No idle animation; the render snapshot is refreshed by the
            // neighbour hooks that call ClientRenderNeighborSnapshot.refreshAt.
            return;
        }
        PowerNetworkManager.tickFromEndpoint(level, machine);
        machine.tickServer();
    }

    private void tickServer() {
        long totalHeat = 0L;
        boolean changed = false;
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (stack.getItem() instanceof RtgPelletItem pellet) {
                totalHeat += pellet.heat(stack);
                this.items.set(slot, pellet.burnTick(stack));
                changed = true;
            }
        }
        long cappedHeat = Math.min(HbmConfig.rtgDecay() ? 600L : 200L, totalHeat);
        this.heat = (int) cappedHeat;
        if (cappedHeat > 0L && this.energy < energyCapacity()) {
            this.energy = Math.min(energyCapacity(), this.energy + cappedHeat * ENERGY_PER_HEAT);
            this.completed++;
            changed = true;
        }
        // Pellet depletion belongs to the item stack and must persist even when
        // the generator is already full.
        if (changed) {
            setChanged();
        }
    }

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public long energyCapacity() {
        return MAX_ENERGY;
    }

    @Override
    public boolean energyOutput() {
        return true;
    }

    @Override
    public int outputStart() {
        // Every slot is a pellet bay; nothing is ever extracted automatically.
        return this.items.size();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isValidSlot(slot) && stack.getItem() instanceof RtgPelletItem;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        // TileEntityMachineRTG exposed its slots for insertion only.
        return false;
    }

    @Override
    protected int getMenuData(int index) {
        return index == MENU_HEAT ? this.heat : super.getMenuData(index);
    }

    @Override
    protected void setMenuData(int index, int value) {
        if (index == MENU_HEAT) {
            this.heat = Math.max(0, value);
            return;
        }
        super.setMenuData(index, value);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new RtgMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", this.energy);
        tag.putLong("last_input", this.lastInput);
        tag.putInt("progress", this.progress);
        tag.putInt("completed", this.completed);
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.put("Slot" + slot, stack.save(registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.energy = Math.max(0L, tag.getLong("energy"));
        this.lastInput = Math.max(0L, tag.getLong("last_input"));
        this.progress = Math.max(0, tag.getInt("progress"));
        this.completed = Math.max(0, tag.getInt("completed"));
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && this.level.isClientSide) {
            refreshClientRenderNeighborSnapshot();
        }
    }

    @Override
    public void refreshClientRenderNeighborSnapshot() {
        if (this.level == null || !this.level.isClientSide) {
            return;
        }
        int connectorMask = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (PowerNetworkManager.canCableConnectTo(this.level, this.worldPosition, direction)) {
                connectorMask |= 1 << direction.ordinal();
            }
        }
        this.renderNeighborSnapshot = new RenderNeighborSnapshot(connectorMask);
    }

    public RenderNeighborSnapshot renderNeighborSnapshot() {
        return this.renderNeighborSnapshot;
    }

    /** Connector faces computed once per neighbour change, consumed by the renderer. */
    public record RenderNeighborSnapshot(int connectorMask) {
        public static final RenderNeighborSnapshot EMPTY = new RenderNeighborSnapshot(0);

        public boolean rtgConnector(Direction direction) {
            return (this.connectorMask & 1 << direction.ordinal()) != 0;
        }
    }
}

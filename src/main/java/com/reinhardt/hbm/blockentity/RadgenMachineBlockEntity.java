package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.item.NuclearWasteItem;
import com.reinhardt.hbm.menu.RadGenMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.rtty.RttyInfo;
import com.reinhardt.hbm.rtty.RttyValueProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineRadGen}: twelve independent
 * nuclear-waste bays, each with its own progress, duration and HE/t output.
 *
 * <p>The input slots enforce the old "balanced fill" rule: a bay only accepts a
 * stack when no earlier bay holds a smaller stack of the same item, which keeps
 * twelve bays burning at the same rate instead of draining the first one.
 */
public final class RadgenMachineBlockEntity extends AbstractMachineBlockEntity
        implements RttyValueProvider {
    public static final String MACHINE_ID = "machine_radgen";
    public static final int INPUT_SLOTS = 12;
    public static final int SLOT_COUNT = 24;
    public static final long MAX_ENERGY = 1_000_000L;

    private final int[] progress = new int[INPUT_SLOTS];
    private final int[] duration = new int[INPUT_SLOTS];
    private final int[] production = new int[INPUT_SLOTS];
    private final ItemStack[] processing = new ItemStack[INPUT_SLOTS];
    private boolean on;

    public RadgenMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.RADGEN_MACHINE.get(), pos, state, SLOT_COUNT);
    }

    public static void tick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state,
                            RadgenMachineBlockEntity radgen) {
        if (level.isClientSide) {
            // The rotor animates from the synced on-state and the client clock.
            return;
        }
        radgen.tickServer();
    }

    private void tickServer() {
        boolean changed = false;

        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            ItemStack fuel = this.items.get(slot);
            if (fuel.isEmpty() || !isFuel(fuel) || this.duration[slot] > 0) {
                continue;
            }
            ItemStack output = output(fuel);
            int outputSlot = slot + INPUT_SLOTS;
            if (!output.isEmpty() && !canAcceptOutput(outputSlot, output)) {
                continue;
            }
            this.items.set(slot, ItemStack.EMPTY);
            this.progress[slot] = 0;
            this.duration[slot] = fuelDuration(fuel);
            this.production[slot] = fuelProduction(fuel);
            this.processing[slot] = fuel.copyWithCount(1);
            changed = true;
        }

        boolean active = false;
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            if (this.duration[slot] <= 0) {
                continue;
            }
            active = true;
            this.progress[slot]++;
            this.energy = Math.min(energyCapacity(), this.energy + this.production[slot]);
            if (this.progress[slot] >= this.duration[slot]) {
                ItemStack output = outputFromProcessing(slot);
                if (!output.isEmpty()) {
                    insertExactOutput(output, slot + INPUT_SLOTS);
                }
                this.processing[slot] = ItemStack.EMPTY;
                this.progress[slot] = 0;
                this.duration[slot] = 0;
                this.production[slot] = 0;
                changed = true;
            }
        }
        if (this.on != active) {
            this.on = active;
            changed = true;
        }
        if (active || changed) {
            if (changed) {
                setChangedAndSync();
            } else {
                setChanged();
            }
        }
    }

    private static boolean isFuel(ItemStack stack) {
        return stack.is(HbmItems.NUCLEAR_WASTE_SHORT.get())
                || stack.is(HbmItems.NUCLEAR_WASTE_SHORT_TINY.get())
                || stack.is(HbmItems.NUCLEAR_WASTE_LONG.get())
                || stack.is(HbmItems.NUCLEAR_WASTE_LONG_TINY.get())
                || stack.is(HbmItems.SCRAP_NUCLEAR.get())
                || stack.is(HbmItems.GEM_RAD.get());
    }

    private static int fuelProduction(ItemStack stack) {
        if (stack.is(HbmItems.NUCLEAR_WASTE_SHORT.get())) return 1_500;
        if (stack.is(HbmItems.NUCLEAR_WASTE_SHORT_TINY.get())) return 150;
        if (stack.is(HbmItems.NUCLEAR_WASTE_LONG.get())) return 500;
        if (stack.is(HbmItems.NUCLEAR_WASTE_LONG_TINY.get())) return 50;
        if (stack.is(HbmItems.SCRAP_NUCLEAR.get())) return 50;
        if (stack.is(HbmItems.GEM_RAD.get())) return 25_000;
        return 0;
    }

    private static int fuelDuration(ItemStack stack) {
        if (stack.is(HbmItems.NUCLEAR_WASTE_SHORT.get())) return 36_000;
        if (stack.is(HbmItems.NUCLEAR_WASTE_SHORT_TINY.get())) return 3_600;
        if (stack.is(HbmItems.NUCLEAR_WASTE_LONG.get())) return 144_000;
        if (stack.is(HbmItems.NUCLEAR_WASTE_LONG_TINY.get())) return 14_400;
        if (stack.is(HbmItems.SCRAP_NUCLEAR.get())) return 6_000;
        if (stack.is(HbmItems.GEM_RAD.get())) return 36_000;
        return 0;
    }

    private static ItemStack output(ItemStack stack) {
        if (stack.is(HbmItems.NUCLEAR_WASTE_SHORT.get())) {
            return NuclearWasteItem.copyWasteClass(stack, HbmItems.NUCLEAR_WASTE_SHORT_DEPLETED.get());
        }
        if (stack.is(HbmItems.NUCLEAR_WASTE_SHORT_TINY.get())) {
            return NuclearWasteItem.copyWasteClass(stack, HbmItems.NUCLEAR_WASTE_SHORT_DEPLETED_TINY.get());
        }
        if (stack.is(HbmItems.NUCLEAR_WASTE_LONG.get())) {
            return NuclearWasteItem.copyWasteClass(stack, HbmItems.NUCLEAR_WASTE_LONG_DEPLETED.get());
        }
        if (stack.is(HbmItems.NUCLEAR_WASTE_LONG_TINY.get())) {
            return NuclearWasteItem.copyWasteClass(stack, HbmItems.NUCLEAR_WASTE_LONG_DEPLETED_TINY.get());
        }
        if (stack.is(HbmItems.GEM_RAD.get())) return new ItemStack(Items.DIAMOND);
        return ItemStack.EMPTY;
    }

    private ItemStack outputFromProcessing(int slot) {
        ItemStack processingStack = this.processing[slot];
        return processingStack == null || processingStack.isEmpty() ? ItemStack.EMPTY : output(processingStack);
    }

    private boolean canAcceptOutput(int slot, ItemStack output) {
        ItemStack existing = this.items.get(slot);
        return existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, output)
                && existing.getCount() + output.getCount() <= existing.getMaxStackSize());
    }

    private void insertExactOutput(ItemStack output, int slot) {
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) {
            this.items.set(slot, output.copy());
        } else if (ItemStack.isSameItemSameComponents(existing, output)) {
            existing.grow(output.getCount());
        }
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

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
        return INPUT_SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= INPUT_SLOTS || !isFuel(stack)) {
            return false;
        }
        ItemStack current = this.items.get(slot);
        if (current.isEmpty()) {
            return true;
        }
        int currentCount = current.getCount();
        for (int inputSlot = 0; inputSlot < INPUT_SLOTS; inputSlot++) {
            ItemStack held = this.items.get(inputSlot);
            if (held.isEmpty()) {
                return false;
            }
            if (ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < currentCount) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= INPUT_SLOTS;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new RadGenMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(net.minecraft.world.level.LevelAccessor level) {
        // TileEntityMachineRadGen: tryProvide(core - metadataDirection * 4, facing.opposite()).
        Direction facing = facing();
        return switch (facing) {
            case NORTH -> List.of(this.worldPosition.offset(0, 0, 4).immutable());
            case SOUTH -> List.of(this.worldPosition.offset(0, 0, -4).immutable());
            case WEST -> List.of(this.worldPosition.offset(4, 0, 0).immutable());
            case EAST -> List.of(this.worldPosition.offset(-4, 0, 0).immutable());
            case UP, DOWN -> throw new IllegalStateException("Radiation generator requires a horizontal facing");
        };
    }

    // ------------------------------------------------------------------
    // RTTY
    // ------------------------------------------------------------------

    @Override
    public String[] rttyFunctionInfo() {
        String[] info = new String[27];
        info[0] = RttyInfo.PREFIX_VALUE + "state";
        info[1] = RttyInfo.PREFIX_VALUE + "power";
        info[2] = RttyInfo.PREFIX_VALUE + "output";
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            info[3 + slot] = RttyInfo.PREFIX_VALUE + "output" + (slot + 1);
            info[15 + slot] = RttyInfo.PREFIX_VALUE + "progress" + (slot + 1);
        }
        return info;
    }

    @Override
    public String provideRttyValue(String name) {
        if (name.equals(RttyInfo.PREFIX_VALUE + "state")) return this.on ? "1" : "0";
        if (name.equals(RttyInfo.PREFIX_VALUE + "power")) return Long.toString(this.energy);
        if (name.equals(RttyInfo.PREFIX_VALUE + "output")) {
            int total = 0;
            for (int slot = 0; slot < INPUT_SLOTS; slot++) {
                if (this.duration[slot] > 0) {
                    total += this.production[slot];
                }
            }
            return Integer.toString(total);
        }
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            if (name.equals(RttyInfo.PREFIX_VALUE + "output" + (slot + 1))) {
                return Integer.toString(this.production[slot]);
            }
            if (name.equals(RttyInfo.PREFIX_VALUE + "progress" + (slot + 1))) {
                return Integer.toString(this.progress[slot] * 100 / Math.max(this.duration[slot], 1));
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Menu accessors
    // ------------------------------------------------------------------

    public boolean radgenOn() {
        return this.on;
    }

    public int radgenProgress(int slot) {
        return slot >= 0 && slot < INPUT_SLOTS ? this.progress[slot] : 0;
    }

    public int radgenDuration(int slot) {
        return slot >= 0 && slot < INPUT_SLOTS ? this.duration[slot] : 0;
    }

    public int radgenProduction(int slot) {
        return slot >= 0 && slot < INPUT_SLOTS ? this.production[slot] : 0;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("radgen_on", this.on);
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.put("Slot" + slot, stack.save(registries));
            }
        }
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            tag.putInt("RadGenProgress" + slot, this.progress[slot]);
            tag.putInt("RadGenDuration" + slot, this.duration[slot]);
            tag.putInt("RadGenProduction" + slot, this.production[slot]);
            if (this.processing[slot] != null && !this.processing[slot].isEmpty()) {
                tag.put("RadGenProcessing" + slot, this.processing[slot].save(registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.on = tag.getBoolean("radgen_on");
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            this.progress[slot] = Math.max(0, tag.getInt("RadGenProgress" + slot));
            this.duration[slot] = Math.max(0, tag.getInt("RadGenDuration" + slot));
            this.production[slot] = Math.max(0, tag.getInt("RadGenProduction" + slot));
            this.processing[slot] = ItemStack.parseOptional(registries, tag.getCompound("RadGenProcessing" + slot));
        }
    }

    private Direction facing() {
        return this.getBlockState().hasProperty(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                : Direction.SOUTH;
    }
}

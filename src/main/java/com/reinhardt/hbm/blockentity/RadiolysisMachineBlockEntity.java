package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.RtgDepletedPelletItem;
import com.reinhardt.hbm.item.RtgPelletItem;
import com.reinhardt.hbm.menu.RadiolysisMenu;
import com.reinhardt.hbm.recipe.CrackingRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineRadiolysis}: ten RTG pellet
 * slots generate heat and power, the heat drives a cracking reaction on a
 * configured fluid, and contaminated food is sterilized at high heat.
 */
public final class RadiolysisMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_radiolysis";
    public static final int SLOT_COUNT = 15;
    public static final int PELLET_SLOTS = 10;
    public static final int SLOT_IDENTIFIER = 10;
    public static final int SLOT_FOOD_INPUT = 12;
    public static final int SLOT_FOOD_OUTPUT = 13;
    public static final int SLOT_BATTERY = 14;
    public static final long MAX_ENERGY = 1_000_000L;

    private int heat;

    public RadiolysisMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.RADIOLYSIS_MACHINE.get(), pos, state, SLOT_COUNT, 2_000, 2_000, 2_000);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RadiolysisMachineBlockEntity radiolysis) {
        if (level.isClientSide) {
            return;
        }
        radiolysis.tickServer(level);
    }

    private void tickServer(Level level) {
        long generated = 0L;
        boolean changed = false;
        for (int slot = 0; slot < PELLET_SLOTS; slot++) {
            ItemStack stack = this.items.get(slot);
            if (stack.getItem() instanceof RtgPelletItem pellet) {
                generated += pellet.heat(stack);
                this.items.set(slot, pellet.burnTick(stack));
                changed = true;
            }
        }
        this.heat = (int) Math.min(Integer.MAX_VALUE, generated);
        changed |= configureInput(level);
        if (generated > 0L && this.energy < energyCapacity()) {
            this.energy = Math.min(energyCapacity(), this.energy + generated * 10L);
            this.completed++;
            changed = true;
        }

        // TileEntityMachineRadiolysis charges its slot 14 battery after the
        // RTGs have produced power. It is an output-only battery slot.
        long charged = BatteryPackItem.chargeFromMachine(this.items.get(SLOT_BATTERY), this.energy);
        if (charged != this.energy) {
            this.energy = charged;
            changed = true;
        }

        RadiolysisOutputs outputs = outputs(level, this.tanks[0].type());
        if (outputs == null) {
            // Old setupTanks() clears all three tanks when the configured input
            // fluid has no radiolysis/cracking recipe.
            if (this.tanks[0].amount() > 0 || this.tanks[1].amount() > 0 || this.tanks[2].amount() > 0) {
                this.tanks[0].clear();
                this.tanks[1].clear();
                this.tanks[2].clear();
                changed = true;
            }
        } else {
            changed |= conformOutputs(outputs);
            if (generated > 100L) {
                int crackTime = (int) Math.max(-0.1D * (generated - 100L) + 30.0D, 5.0D);
                if (level.getGameTime() % crackTime == 0L && crack(outputs)) {
                    changed = true;
                }
            }
        }
        // TileEntityMachineRadiolysis sterilizes contaminated food based only on
        // RTG heat; it does not require a configured radiolysis fluid.
        if (generated >= 200L && level.getGameTime() % 100L == 0L && sterilizeFood()) {
            changed = true;
        }
        if (changed) {
            setChanged();
        }
    }

    /** Mirrors the old FluidTank#setType(10, 11, slots) configuration path. */
    private boolean configureInput(Level level) {
        ItemStack identifier = this.items.get(SLOT_IDENTIFIER);
        if (!(identifier.getItem() instanceof FluidIdentifierItem)) {
            return false;
        }
        HbmFluidDefinition selected = FluidIdentifierItem.primary(identifier);
        if (selected.isNone() || outputs(level, selected) == null) {
            return false;
        }
        if (this.tanks[0].amount() == 0 && this.tanks[0].type() != selected) {
            this.tanks[0].setType(selected);
            return true;
        }
        return false;
    }

    /** 1.7.10 RadiolysisRecipes: water plus every registered cracking recipe. */
    @Nullable
    private RadiolysisOutputs outputs(Level level, HbmFluidDefinition input) {
        if (input == null || input.isNone()) {
            return null;
        }
        if (input == HbmFluids.byName("water").orElse(HbmFluids.none())) {
            return new RadiolysisOutputs(
                    HbmFluids.byName("peroxide").orElse(HbmFluids.none()), 80,
                    HbmFluids.byName("hydrogen").orElse(HbmFluids.none()), 20
            );
        }
        for (RecipeHolder<CrackingRecipe> holder
                : level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CRACKING.get())) {
            CrackingRecipe recipe = holder.value();
            if (recipe.input().fluid() == input) {
                return new RadiolysisOutputs(
                        recipe.output1().fluid(), recipe.output1().amount(),
                        recipe.output2().fluid(), recipe.output2().amount()
                );
            }
        }
        return null;
    }

    private boolean conformOutputs(RadiolysisOutputs outputs) {
        boolean changed = false;
        if (this.tanks[1].type() != outputs.left()) {
            this.tanks[1].setType(outputs.left());
            changed = true;
        }
        if (this.tanks[2].type() != outputs.right()) {
            this.tanks[2].setType(outputs.right());
            changed = true;
        }
        return changed;
    }

    private boolean crack(RadiolysisOutputs outputs) {
        if (this.tanks[0].amount() < 100
                || this.tanks[1].amount() + outputs.leftAmount() > this.tanks[1].capacity()
                || this.tanks[2].amount() + outputs.rightAmount() > this.tanks[2].capacity()) {
            return false;
        }
        this.tanks[0].drain(this.tanks[0].type(), 100, false);
        if (outputs.leftAmount() > 0) {
            this.tanks[1].fill(outputs.left(), outputs.leftAmount(), false);
        }
        if (outputs.rightAmount() > 0) {
            this.tanks[2].fill(outputs.right(), outputs.rightAmount(), false);
        }
        this.progress++;
        this.completed++;
        return true;
    }

    private boolean sterilizeFood() {
        ItemStack input = this.items.get(SLOT_FOOD_INPUT);
        if (input.isEmpty() || !input.has(DataComponents.FOOD)) {
            return false;
        }
        CompoundTag data = input.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!data.getBoolean("ntmContagion")) {
            return false;
        }

        ItemStack sterilized = input.copyWithCount(1);
        CompoundTag cleaned = sterilized.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        cleaned.remove("ntmContagion");
        if (cleaned.isEmpty()) {
            sterilized.remove(DataComponents.CUSTOM_DATA);
        } else {
            sterilized.set(DataComponents.CUSTOM_DATA, CustomData.of(cleaned));
        }

        ItemStack output = this.items.get(SLOT_FOOD_OUTPUT);
        if (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, sterilized)
                || output.getCount() >= output.getMaxStackSize())) {
            return false;
        }
        input.shrink(1);
        if (input.isEmpty()) {
            this.items.set(SLOT_FOOD_INPUT, ItemStack.EMPTY);
        }
        if (output.isEmpty()) {
            this.items.set(SLOT_FOOD_OUTPUT, sterilized);
        } else {
            output.grow(1);
        }
        return true;
    }

    private record RadiolysisOutputs(HbmFluidDefinition left, int leftAmount,
                                     HbmFluidDefinition right, int rightAmount) {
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
    public int outputStart() {
        return SLOT_FOOD_OUTPUT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return (slot < PELLET_SLOTS && stack.getItem() instanceof RtgPelletItem)
                || (slot == SLOT_IDENTIFIER && stack.getItem() instanceof FluidIdentifierItem)
                || slot == SLOT_FOOD_INPUT
                || (slot == SLOT_BATTERY && BatteryPackItem.isBattery(stack));
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return (slot < PELLET_SLOTS && stack.getItem() instanceof RtgDepletedPelletItem)
                || slot == SLOT_FOOD_OUTPUT;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new RadiolysisMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return List.of(
                this.worldPosition.east(2).immutable(),
                this.worldPosition.west(2).immutable(),
                this.worldPosition.south(2).immutable(),
                this.worldPosition.north(2).immutable()
        );
    }

    @Override
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return getPowerConnectorPositions(this.level).contains(accessorPos);
    }

    public int radiolysisHeat() {
        return this.heat;
    }

    public HbmFluidTank tank(int index) {
        return index >= 0 && index < this.tanks.length ? this.tanks[index] : null;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("radiolysis_heat", this.heat);
        for (int tank = 0; tank < this.tanks.length; tank++) {
            tag.put("Tank" + tank, this.tanks[tank].save());
        }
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
        this.heat = Math.max(0, tag.getInt("radiolysis_heat"));
        for (int tank = 0; tank < this.tanks.length; tank++) {
            this.tanks[tank].load(tag.getCompound("Tank" + tank));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }
}

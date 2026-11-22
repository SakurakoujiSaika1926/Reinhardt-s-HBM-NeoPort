package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.BlueprintItem;
import com.reinhardt.hbm.item.MachineUpgradeItem;
import com.reinhardt.hbm.recipe.MachineRecipeCache;
import com.reinhardt.hbm.menu.PrecisionAssemblerMenu;
import com.reinhardt.hbm.recipe.PrecisionAssemblerRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Direct port of 1.7.10 {@code ModuleMachinePrecAss} and
 * {@code TileEntityMachinePrecAss}: a 22-slot precision assembler with a
 * blueprint-pool recipe selector and its articulated arm animation.
 */
public final class PrecisionAssemblerMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_precass";
    public static final int SLOT_COUNT = 22;
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_BLUEPRINT = 1;
    public static final int SLOT_UPGRADE_FIRST = 2;
    public static final int SLOT_UPGRADE_LAST = 3;
    public static final int INPUT_START = 4;
    public static final int INPUT_END = 12;
    public static final int OUTPUT_START = 13;
    public static final int OUTPUT_END = 21;
    public static final long MIN_POWER = 100_000L;
    public static final int TANK_CAPACITY = 4_000;

    private static volatile Consumer<PrecisionAssemblerMachineBlockEntity> clientSnapshotUpdater;
    private static volatile long clientSnapshotRevision;

    private ResourceLocation recipe;
    private long maxPower = MIN_POWER;
    private double progressFraction;
    private int recipeIndex;
    private int recipeCount;
    private boolean working;
    private long demand = 100L;
    private double previousRing;
    private double ring;
    private double ringSpeed;
    private double ringTarget;
    private int ringDelay;
    private final double[] armAngles = {45.0D, -30.0D, 45.0D};
    private final double[] previousArmAngles = {45.0D, -30.0D, 45.0D};
    private final double[] strikers = new double[4];
    private final double[] previousStrikers = new double[4];
    private final boolean[] strikerDirection = new boolean[4];
    private int strikerIndex;
    private int strikerDelay;
    private long lastClientTick = Long.MIN_VALUE;
    private int motorSoundDelay;
    private volatile PrecisionIconRenderSnapshot clientSnapshot;
    private boolean clientSnapshotDirty = true;

    public PrecisionAssemblerMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.PRECASS_MACHINE.get(), pos, state, SLOT_COUNT, TANK_CAPACITY, TANK_CAPACITY);
        this.clientSnapshot = PrecisionIconRenderSnapshot.empty(pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state,
                            PrecisionAssemblerMachineBlockEntity machine) {
        if (level.isClientSide) {
            machine.tickClient();
            return;
        }
        machine.tickServer(level);
    }

    // ------------------------------------------------------------------
    // Client animation
    // ------------------------------------------------------------------

    private boolean precisionFrameVisible;

    private void tickClient() {
        if (this.level == null) {
            return;
        }
        this.precisionFrameVisible = !this.level.getBlockState(this.worldPosition.above(3)).isAir();
        refreshClientSnapshot();
        long gameTime = this.level.getGameTime();
        if (this.lastClientTick == gameTime) {
            return;
        }
        int steps = this.lastClientTick == Long.MIN_VALUE ? 1
                : (int) Math.min(5L, Math.max(1L, gameTime - this.lastClientTick));
        for (int step = 0; step < steps; step++) {
            stepAnimation();
        }
        this.lastClientTick = gameTime;
    }

    private void stepAnimation() {
        boolean armsWereWorking = armsAt(45.0D, -15.0D, -5.0D);
        for (int index = 0; index < 3; index++) {
            this.previousArmAngles[index] = this.armAngles[index];
        }
        for (int index = 0; index < 4; index++) {
            this.previousStrikers[index] = this.strikers[index];
        }
        this.previousRing = this.ring;

        for (int index = 0; index < 4; index++) {
            if (this.strikerDirection[index]) {
                this.strikers[index] = -0.75D;
                this.strikerDirection[index] = false;
            } else {
                this.strikers[index] = Math.min(0.0D, this.strikers[index] + 0.5D);
            }
        }
        if (this.ring != this.ringTarget) {
            double delta = Math.abs(this.ringTarget - this.ring);
            if (delta <= this.ringSpeed) {
                this.ring = this.ringTarget;
            } else if (this.ringTarget > this.ring) {
                this.ring += this.ringSpeed;
            } else {
                this.ring -= this.ringSpeed;
            }
            if (this.ring == this.ringTarget) {
                double wrap = this.ringTarget >= 360.0D ? -360.0D : 360.0D;
                this.ringTarget += wrap;
                this.ring += wrap;
                this.previousRing += wrap;
                this.ringDelay = 100 + this.level.random.nextInt(21);
            }
        }
        if (this.working) {
            if (this.ring == this.ringTarget && this.ringDelay-- <= 0) {
                this.ringTarget += 45.0D * (this.level.random.nextBoolean() ? -1.0D : 1.0D);
                this.ringSpeed = 10.0D + this.level.random.nextDouble() * 5.0D;
                playSound(HbmSoundEvents.ASSEMBLER_START.get(), 0.25F,
                        1.25F + this.level.random.nextFloat() * 0.25F);
            }
            if (this.motorSoundDelay-- <= 0) {
                this.motorSoundDelay = 20;
                playSound(HbmSoundEvents.ASSEMBLER_MOTOR.get(), 0.5F, 0.75F);
            }
            if (!armsAt(45.0D, -15.0D, -5.0D) && armsCanMove()) {
                moveArms(45.0D, -15.0D, -5.0D);
            }
            if (armsAt(45.0D, -15.0D, -5.0D) && --this.strikerDelay <= 0) {
                this.strikerDirection[this.strikerIndex] = true;
                playSound(HbmSoundEvents.ASSEMBLER_STRIKE.get(), 0.5F, 1.25F);
                this.strikerIndex = (this.strikerIndex + 1) % this.strikers.length;
                this.strikerDelay = this.strikerIndex == 3 ? 10 + this.level.random.nextInt(3) : 2;
            }
        } else {
            for (int index = 0; index < 4; index++) {
                this.strikerDirection[index] = false;
            }
            if (armsCanMove()) {
                moveArms(45.0D, -30.0D, 45.0D);
            }
            this.motorSoundDelay = 0;
        }
        if (armsWereWorking && !armsAt(45.0D, -15.0D, -5.0D)) {
            playSound(HbmSoundEvents.ASSEMBLER_STOP.get(), 0.25F,
                    1.25F + this.level.random.nextFloat() * 0.25F);
        }
    }

    private void playSound(SoundEvent sound, float volume, float pitch) {
        this.level.playLocalSound(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 0.5D,
                this.worldPosition.getZ() + 0.5D, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private boolean armsCanMove() {
        for (double striker : this.strikers) {
            if (striker != 0.0D) {
                return false;
            }
        }
        return true;
    }

    private boolean armsAt(double first, double second, double third) {
        return this.armAngles[0] == first && this.armAngles[1] == second && this.armAngles[2] == third;
    }

    private void moveArms(double first, double second, double third) {
        double[] target = {first, second, third};
        for (int index = 0; index < this.armAngles.length; index++) {
            double angle = this.armAngles[index];
            if (angle == target[index]) {
                continue;
            }
            if (Math.abs(angle - target[index]) <= 15.0D) {
                this.armAngles[index] = target[index];
            } else {
                this.armAngles[index] += angle < target[index] ? 15.0D : -15.0D;
            }
        }
    }

    // ------------------------------------------------------------------
    // Server processing
    // ------------------------------------------------------------------

    /** Direct port of ModuleMachinePrecAss + TileEntityMachinePrecAss's server contract. */
    private void tickServer(Level level) {
        List<RecipeHolder<PrecisionAssemblerRecipe>> recipes = availableRecipes(level);
        this.recipeCount = recipes.size();
        Optional<RecipeHolder<PrecisionAssemblerRecipe>> selected = selectedRecipe(level);
        if (selected.isEmpty() && this.recipe != null) {
            this.recipe = null;
            this.progressFraction = 0.0D;
        }

        PrecisionAssemblerRecipe current = selected.map(RecipeHolder::value).orElse(null);
        this.maxPower = Math.max(MIN_POWER, this.energy);
        if (current != null) {
            this.maxPower = Math.max(this.maxPower, current.power() * 100L);
        }
        this.energy = BatteryPackItem.dischargeIntoMachine(this.items.get(SLOT_BATTERY), this.energy, this.maxPower);

        boolean wasWorking = this.working;
        this.working = false;
        this.demand = 100L;
        if (current != null) {
            setupTanks(current);
            double speed = 1.0D + Math.min(upgradeLevel(MachineUpgradeItem.UpgradeType.SPEED), 3) / 3.0D
                    + Math.min(upgradeLevel(MachineUpgradeItem.UpgradeType.OVERDRIVE), 3);
            double powerMultiplier = 1.0D
                    - Math.min(upgradeLevel(MachineUpgradeItem.UpgradeType.POWER), 3) * 0.25D
                    + Math.min(upgradeLevel(MachineUpgradeItem.UpgradeType.SPEED), 3)
                    + Math.min(upgradeLevel(MachineUpgradeItem.UpgradeType.OVERDRIVE), 3) * 10.0D / 3.0D;
            this.demand = Math.max(1L, (long) (current.power() * powerMultiplier));
            if (canProcess(current)) {
                this.energy -= this.demand;
                this.progressFraction += Math.min(speed / current.duration(), 1.0D);
                this.working = true;
                if (this.progressFraction >= 1.0D) {
                    consumeInputs(current);
                    produceOutputs(current, level.random);
                    this.completed++;
                    if (canProcess(current)) {
                        this.progressFraction -= 1.0D;
                    } else {
                        this.progressFraction = 0.0D;
                    }
                }
            } else {
                // Keep partial work while automation is still feeding the
                // selected recipe one item at a time. Missing ingredients,
                // output back-pressure, coolant/fluid shortages and brief
                // power gaps pause the cycle; only changing/losing the
                // selected recipe invalidates its process identity.
                this.working = false;
            }
        } else {
            this.progressFraction = 0.0D;
        }
        this.progress = (int) Math.round(this.progressFraction * 1_000.0D);
        updateRecipeIndex(recipes);
        if (wasWorking != this.working) {
            setChangedAndSync();
        } else {
            setChanged();
        }
    }

    private void setupTanks(PrecisionAssemblerRecipe current) {
        if (current.inputFluids().isEmpty()) {
            // ModuleMachineBase#setupTanks resets a tank whenever the selected
            // legacy recipe has no matching fluid input.
            this.tanks[0].clear();
            this.tanks[0].setCapacity(TANK_CAPACITY);
        } else {
            PrecisionAssemblerRecipe.FluidStack input = current.inputFluids().getFirst();
            this.tanks[0].conform(input.type(), input.pressure());
            this.tanks[0].setCapacity(Math.max(Math.max(this.tanks[0].amount(), input.amount() * 2), TANK_CAPACITY));
        }
        if (current.outputFluids().isEmpty()) {
            this.tanks[1].clear();
            this.tanks[1].setCapacity(TANK_CAPACITY);
        } else {
            PrecisionAssemblerRecipe.FluidStack output = current.outputFluids().getFirst();
            this.tanks[1].conform(output.type(), output.pressure());
            this.tanks[1].setCapacity(Math.max(Math.max(this.tanks[1].amount(), output.amount() * 2), TANK_CAPACITY));
        }
    }

    private boolean canProcess(PrecisionAssemblerRecipe current) {
        if (this.energy < this.demand) {
            return false;
        }
        List<ItemStack> stacks = new ArrayList<>(9);
        for (int slot = INPUT_START; slot <= INPUT_END; slot++) {
            stacks.add(this.items.get(slot));
        }
        if (!current.matches(new PrecisionAssemblerRecipe.Input(stacks,
                List.of(new HbmFluidStack(this.tanks[0].type(), this.tanks[0].amount(), this.tanks[0].pressure()))),
                this.level)) {
            return false;
        }
        if (current.outputMode() == PrecisionAssemblerRecipe.OutputMode.WEIGHTED) {
            ItemStack output = this.items.get(OUTPUT_START);
            if (current.outputs().size() > 1 && !output.isEmpty()) {
                return false;
            }
            if (current.outputs().size() == 1
                    && !canInsertOutput(output, current.outputs().getFirst().stack())) {
                return false;
            }
        } else {
            for (int index = 0; index < current.outputs().size(); index++) {
                if (!canInsertOutput(this.items.get(OUTPUT_START + index), current.outputs().get(index).stack())) {
                    return false;
                }
            }
        }
        if (!current.outputFluids().isEmpty()) {
            PrecisionAssemblerRecipe.FluidStack fluid = current.outputFluids().getFirst();
            if (this.tanks[1].type() != fluid.type() || this.tanks[1].pressure() != fluid.pressure()
                    || this.tanks[1].amount() + fluid.amount() > this.tanks[1].capacity()) {
                return false;
            }
        }
        return true;
    }

    private static boolean canInsertOutput(ItemStack existing, ItemStack result) {
        return existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, result)
                && existing.getCount() + result.getCount() <= existing.getMaxStackSize());
    }

    private void consumeInputs(PrecisionAssemblerRecipe current) {
        for (int index = 0; index < current.ingredients().size(); index++) {
            ItemStack stack = this.items.get(INPUT_START + index);
            stack.shrink(current.ingredients().get(index).count());
            if (stack.isEmpty()) {
                this.items.set(INPUT_START + index, ItemStack.EMPTY);
            }
        }
        if (!current.inputFluids().isEmpty()) {
            PrecisionAssemblerRecipe.FluidStack input = current.inputFluids().getFirst();
            this.tanks[0].drain(input.type(), input.amount(), false);
        }
    }

    private void produceOutputs(PrecisionAssemblerRecipe current, RandomSource random) {
        List<ItemStack> results = current.rollOutputs(random);
        for (int index = 0; index < results.size(); index++) {
            ItemStack result = results.get(index);
            if (result.isEmpty()) {
                continue;
            }
            ItemStack output = this.items.get(OUTPUT_START + index);
            if (output.isEmpty()) {
                this.items.set(OUTPUT_START + index, result);
            } else {
                output.grow(result.getCount());
            }
        }
        if (!current.outputFluids().isEmpty()) {
            PrecisionAssemblerRecipe.FluidStack fluid = current.outputFluids().getFirst();
            this.tanks[1].fill(fluid.type(), fluid.amount(), fluid.pressure(), false);
        }
    }

    private int upgradeLevel(MachineUpgradeItem.UpgradeType type) {
        int level = 0;
        for (int slot = SLOT_UPGRADE_FIRST; slot <= SLOT_UPGRADE_LAST; slot++) {
            if (MachineUpgradeItem.upgradeType(this.items.get(slot)) == type) {
                level += Math.max(0, MachineUpgradeItem.upgradeTier(this.items.get(slot)));
            }
        }
        return level;
    }

    private void updateRecipeIndex(List<RecipeHolder<PrecisionAssemblerRecipe>> recipes) {
        this.recipeIndex = 0;
        if (this.recipe == null) {
            return;
        }
        for (int index = 0; index < recipes.size(); index++) {
            if (recipes.get(index).id().equals(this.recipe)) {
                this.recipeIndex = index + 1;
                return;
            }
        }
    }

    // ------------------------------------------------------------------
    // Public accessors used by the menu / renderer
    // ------------------------------------------------------------------

    public List<RecipeHolder<PrecisionAssemblerRecipe>> availablePrecisionAssemblerRecipes(Level level) {
        return availableRecipes(level);
    }

    private List<RecipeHolder<PrecisionAssemblerRecipe>> availableRecipes(Level level) {
        Optional<String> pool = BlueprintItem.pool(this.items.get(SLOT_BLUEPRINT));
        return level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PRECISION_ASSEMBLER.get()).stream()
                .filter(holder -> holder.value().isVisibleForPool(pool))
                .sorted((left, right) -> left.id().toString().compareTo(right.id().toString()))
                .toList();
    }

    public Optional<ResourceLocation> precisionAssemblerRecipeId() {
        return Optional.ofNullable(this.recipe);
    }

    public void setPrecisionAssemblerRecipe(@Nullable ResourceLocation recipeId) {
        ResourceLocation selected = recipeId;
        if (selected != null && (this.level == null
                || availableRecipes(this.level).stream().noneMatch(holder -> holder.id().equals(recipeId)))) {
            selected = null;
        }
        if (java.util.Objects.equals(this.recipe, selected)) {
            return;
        }
        this.recipe = selected;
        this.progressFraction = 0.0D;
        this.progress = 0;
        this.clientSnapshotDirty = true;
        setChangedAndSync();
    }

    public Optional<RecipeHolder<PrecisionAssemblerRecipe>> selectedPrecisionAssemblerRecipe(Level level) {
        return this.recipe == null ? Optional.empty() : selectedRecipe(level);
    }

    private Optional<RecipeHolder<PrecisionAssemblerRecipe>> selectedRecipe(Level level) {
        if (this.recipe == null) {
            return Optional.empty();
        }
        return availableRecipes(level).stream()
                .filter(holder -> holder.id().equals(this.recipe))
                .findFirst();
    }

    public boolean canAcceptPrecisionAssemblerInput(ItemStack stack) {
        if (stack.isEmpty() || this.level == null) {
            return false;
        }
        return selectedRecipe(this.level)
                .map(holder -> holder.value().ingredients().stream()
                        .anyMatch(ingredient -> ingredient.ingredient().test(stack)))
                .orElse(false);
    }

    /** Exact ModuleMachineBase#isItemValid contract for the nine ordered inputs. */
    private boolean canAcceptInput(int slot, ItemStack stack) {
        if (slot < INPUT_START || slot > INPUT_END || stack.isEmpty() || this.level == null) {
            return false;
        }
        int recipeSlot = slot - INPUT_START;
        return selectedRecipe(this.level)
                .map(holder -> recipeSlot < holder.value().ingredients().size()
                        && holder.value().ingredients().get(recipeSlot).ingredient().test(stack))
                .orElse(false);
    }

    @Override
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return servicePorts().contains(accessorPos);
    }

    public int precisionAssemblerTankCapacity(int tank) {
        return tank >= 0 && tank < this.tanks.length ? this.tanks[tank].capacity() : TANK_CAPACITY;
    }

    public boolean precisionFrameVisible() {
        return this.precisionFrameVisible;
    }

    public boolean precisionAssemblerWorking() {
        return this.working;
    }

    public double precisionAssemblerRing(float partialTick) {
        return this.previousRing + (this.ring - this.previousRing) * partialTick;
    }

    public double precisionAssemblerArmAngle(int arm, float partialTick) {
        return arm < 0 || arm >= 3 ? 0.0D : this.previousArmAngles[arm]
                + (this.armAngles[arm] - this.previousArmAngles[arm]) * partialTick;
    }

    public double precisionAssemblerStriker(int striker, float partialTick) {
        return striker < 0 || striker >= 4 ? 0.0D : this.previousStrikers[striker]
                + (this.strikers[striker] - this.previousStrikers[striker]) * partialTick;
    }

    public static boolean isBatteryStack(ItemStack stack) {
        return BatteryPackItem.isBattery(stack);
    }

    // ------------------------------------------------------------------
    // Precision icon snapshot (client only)
    // ------------------------------------------------------------------

    public static void setClientPrecisionIconSnapshotUpdater(
            Consumer<PrecisionAssemblerMachineBlockEntity> updater) {
        clientSnapshotUpdater = java.util.Objects.requireNonNull(updater);
        clientSnapshotRevision++;
    }

    public static long clientPrecisionIconSnapshotRevision() {
        return clientSnapshotRevision;
    }

    public PrecisionIconRenderSnapshot precisionIconRenderSnapshot() {
        return this.clientSnapshot;
    }

    public void refreshClientPrecisionIconSnapshot() {
        PrecisionIconRenderSnapshot snapshot = this.clientSnapshot;
        if (snapshot.revision() != clientSnapshotRevision
                || snapshot.recipeGeneration() != MachineRecipeCache.generation()) {
            this.clientSnapshotDirty = true;
        }
        if (this.clientSnapshotDirty && this.level != null && this.level.isClientSide) {
            clientSnapshotUpdater.accept(this);
        }
    }

    public void publishClientPrecisionIconSnapshot(PrecisionIconRenderSnapshot snapshot) {
        if (this.level == null || !this.level.isClientSide) {
            return;
        }
        PrecisionIconRenderSnapshot previous = this.clientSnapshot;
        this.clientSnapshot = java.util.Objects.requireNonNull(snapshot);
        this.clientSnapshotDirty = false;
        if (!sameSectionCoverage(previous.bounds(), snapshot.bounds())) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public record PrecisionIconRenderSnapshot(BlockState state, @Nullable ResourceLocation recipeId,
                                              ItemStack sourceItem, ItemStack renderedItem,
                                              Object modelToken, AABB bounds,
                                              long recipeGeneration, long revision) {
        public PrecisionIconRenderSnapshot {
            java.util.Objects.requireNonNull(state);
            sourceItem = sourceItem.copy();
            renderedItem = renderedItem.copy();
            java.util.Objects.requireNonNull(bounds);
        }

        private static PrecisionIconRenderSnapshot empty(BlockPos pos, BlockState state) {
            double x = pos.getX();
            double y = pos.getY();
            double z = pos.getZ();
            return new PrecisionIconRenderSnapshot(state, null, ItemStack.EMPTY, ItemStack.EMPTY,
                    null, new AABB(x, y, z, x, y, z), Long.MIN_VALUE, -1L);
        }
    }

    private static boolean sameSectionCoverage(AABB first, AABB second) {
        return section(first.minX) == section(second.minX)
                && section(first.minY) == section(second.minY)
                && section(first.minZ) == section(second.minZ)
                && section(inclusiveMaximum(first.minX, first.maxX)) == section(inclusiveMaximum(second.minX, second.maxX))
                && section(inclusiveMaximum(first.minY, first.maxY)) == section(inclusiveMaximum(second.minY, second.maxY))
                && section(inclusiveMaximum(first.minZ, first.maxZ)) == section(inclusiveMaximum(second.minZ, second.maxZ));
    }

    private static int section(double coordinate) {
        return SectionPos.blockToSectionCoord(Mth.floor(coordinate));
    }

    private static double inclusiveMaximum(double min, double max) {
        return max > min ? Math.nextDown(max) : max;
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
        return this.maxPower;
    }

    @Override
    public long energyDemandPerTick() {
        return this.demand;
    }

    @Override
    public int outputStart() {
        return OUTPUT_START;
    }

    @Override
    public int processTime() {
        return 1_000;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_BATTERY) {
            return BatteryPackItem.isBattery(stack);
        }
        if (slot == SLOT_BLUEPRINT) {
            return BlueprintItem.isBlueprint(stack);
        }
        if (slot >= SLOT_UPGRADE_FIRST && slot <= SLOT_UPGRADE_LAST) {
            MachineUpgradeItem.UpgradeType type = MachineUpgradeItem.upgradeType(stack);
            return MachineUpgradeItem.isMachineUpgrade(stack)
                    && (type == MachineUpgradeItem.UpgradeType.SPEED
                    || type == MachineUpgradeItem.UpgradeType.POWER
                    || type == MachineUpgradeItem.UpgradeType.OVERDRIVE);
        }
        return canAcceptInput(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= OUTPUT_START || inputClogged(slot);
    }

    private boolean inputClogged(int slot) {
        if (slot < INPUT_START || slot > INPUT_END || this.level == null) {
            return false;
        }
        ItemStack stack = this.items.get(slot);
        if (stack.isEmpty()) {
            return false;
        }
        Optional<RecipeHolder<PrecisionAssemblerRecipe>> selected = selectedRecipe(this.level);
        int recipeSlot = slot - INPUT_START;
        return selected.isEmpty() || recipeSlot >= selected.get().value().ingredients().size()
                || !selected.get().value().ingredients().get(recipeSlot).ingredient().test(stack);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PrecisionAssemblerMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return servicePorts();
    }

    @Nullable
    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluidHandler(
            BlockPos queriedPos, @Nullable Direction side) {
        if (!servicePorts().contains(queriedPos)) {
            return null;
        }
        return new TankHandler();
    }

    private List<BlockPos> servicePorts() {
        return List.of(
                this.worldPosition.offset(2, 0, -1).immutable(),
                this.worldPosition.offset(-2, 0, -1).immutable(),
                this.worldPosition.offset(2, 0, 0).immutable(),
                this.worldPosition.offset(-2, 0, 0).immutable(),
                this.worldPosition.offset(2, 0, 1).immutable(),
                this.worldPosition.offset(-2, 0, 1).immutable(),
                this.worldPosition.offset(-1, 0, 2).immutable(),
                this.worldPosition.offset(-1, 0, -2).immutable(),
                this.worldPosition.offset(0, 0, 2).immutable(),
                this.worldPosition.offset(0, 0, -2).immutable(),
                this.worldPosition.offset(1, 0, 2).immutable(),
                this.worldPosition.offset(1, 0, -2).immutable()
        );
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", this.energy);
        tag.putInt("progress", this.progress);
        tag.putInt("completed", this.completed);
        if (this.recipe != null) {
            tag.putString("precision_assembler_recipe", this.recipe.toString());
        }
        tag.putLong("precision_assembler_max_power", this.maxPower);
        tag.putDouble("precision_assembler_progress", this.progressFraction);
        tag.putInt("precision_assembler_recipe_index", this.recipeIndex);
        tag.putInt("precision_assembler_recipe_count", this.recipeCount);
        tag.putBoolean("precision_assembler_working", this.working);
        tag.putLong("precision_assembler_demand", this.demand);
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
        this.energy = Math.max(0L, tag.getLong("energy"));
        this.progress = Math.max(0, tag.getInt("progress"));
        this.completed = Math.max(0, tag.getInt("completed"));
        this.recipe = tag.contains("precision_assembler_recipe")
                ? ResourceLocation.tryParse(tag.getString("precision_assembler_recipe")) : null;
        this.maxPower = Math.max(MIN_POWER, tag.getLong("precision_assembler_max_power"));
        this.progressFraction = Math.max(0.0D, Math.min(1.0D, tag.getDouble("precision_assembler_progress")));
        this.recipeIndex = Math.max(0, tag.getInt("precision_assembler_recipe_index"));
        this.recipeCount = Math.max(0, tag.getInt("precision_assembler_recipe_count"));
        this.working = tag.getBoolean("precision_assembler_working");
        this.demand = Math.max(1L, tag.getLong("precision_assembler_demand"));
        for (int tank = 0; tank < this.tanks.length; tank++) {
            this.tanks[tank].load(tag.getCompound("Tank" + tank));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        this.clientSnapshotDirty = true;
        refreshClientSnapshot();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.clientSnapshotDirty = true;
        refreshClientSnapshot();
    }

    private void refreshClientSnapshot() {
        if (this.level != null && this.level.isClientSide) {
            refreshClientPrecisionIconSnapshot();
        }
    }

    /** Simple fill/drain view over the two recipe tanks. */
    private final class TankHandler implements net.neoforged.neoforge.fluids.capability.IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int index) {
            return tanks[index].getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int index) {
            return tanks[index].capacity();
        }

        @Override
        public boolean isFluidValid(int index, net.neoforged.neoforge.fluids.FluidStack stack) {
            return index == 0 && !stack.isEmpty();
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            com.reinhardt.hbm.fluid.HbmFluidDefinition fluid = com.reinhardt.hbm.registry.HbmFluids
                    .fromNeoFluid(resource.getFluid()).orElse(com.reinhardt.hbm.registry.HbmFluids.none());
            int filled = tanks[0].fill(fluid, resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChangedAndSync();
            }
            return filled;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(
                net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || tanks[1].type().isNone()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            com.reinhardt.hbm.fluid.HbmFluidDefinition fluid = com.reinhardt.hbm.registry.HbmFluids
                    .fromNeoFluid(resource.getFluid()).orElse(com.reinhardt.hbm.registry.HbmFluids.none());
            if (tanks[1].type() != fluid) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            HbmFluidStack drained = tanks[1].drain(fluid, resource.getAmount(), action.simulate());
            if (drained.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (action.execute()) {
                setChangedAndSync();
            }
            return com.reinhardt.hbm.registry.HbmFluids.toNeoStack(fluid, drained.amount());
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0 || tanks[1].type().isNone()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            com.reinhardt.hbm.fluid.HbmFluidDefinition fluid = tanks[1].type();
            HbmFluidStack drained = tanks[1].drain(fluid, maxDrain, action.simulate());
            if (drained.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (action.execute()) {
                setChangedAndSync();
            }
            return com.reinhardt.hbm.registry.HbmFluids.toNeoStack(fluid, drained.amount());
        }
    }
}

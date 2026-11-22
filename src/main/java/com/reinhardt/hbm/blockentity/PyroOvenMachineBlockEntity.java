package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.client.sound.PyroOvenClientSounds;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.MachineUpgradeItem;
import com.reinhardt.hbm.pollution.HbmPollution;
import com.reinhardt.hbm.pollution.HbmPollutionConstants;
import com.reinhardt.hbm.pollution.HbmPollutionType;
import com.reinhardt.hbm.recipe.CelestialBedrockOreProcessing;
import com.reinhardt.hbm.recipe.PyroOvenRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Direct port of 1.7.10 {@code TileEntityMachinePyroOven}: a powered pyrolyser
 * with one item input, one item output, a configured input fluid, one output
 * fluid and three 50 mB pollution buffers at its dedicated upper exhaust.
 */
public final class PyroOvenMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_pyrooven";
    public static final int SLOT_COUNT = 6;
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_INPUT = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int SLOT_IDENTIFIER = 3;
    public static final int SLOT_UPGRADE_FIRST = 4;
    public static final int SLOT_UPGRADE_LAST = 5;
    public static final long MAX_ENERGY = 10_000_000L;
    public static final int INPUT_TANK = 0;
    public static final int OUTPUT_TANK = 1;
    public static final int SOOT_TANK = 2;
    public static final int HEAVYMETAL_TANK = 3;
    public static final int POISON_TANK = 4;

    private boolean pyroProgressing;
    private boolean pyroVenting;
    private int pyroAnimation;
    private int pyroPreviousAnimation;
    private boolean pyroAnimationClientInitialized;
    private int pyroDuration = 1;

    public PyroOvenMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.PYROOVEN_MACHINE.get(), pos, state, SLOT_COUNT,
                24_000, 24_000, 50, 50, 50);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, PyroOvenMachineBlockEntity oven) {
        if (level.isClientSide) {
            oven.tickClient(level);
            return;
        }
        oven.tickServer(level);
    }

    /** Client effects copied from TileEntityMachinePyroOven#updateEntity. */
    private void tickClient(Level level) {
        this.pyroPreviousAnimation = this.pyroAnimation;
        Direction dir = facing();
        Direction rot = serviceFace();
        double x = this.worldPosition.getX() + 0.5D - rot.getStepX();
        double z = this.worldPosition.getZ() + 0.5D - rot.getStepZ();
        double y = this.worldPosition.getY() + 3.0D;
        if (this.pyroProgressing) {
            if (level.random.nextInt(20) == 0) {
                level.addParticle(ParticleTypes.CLOUD, x - dir.getStepX() * 0.875D, y,
                        z - dir.getStepZ() * 0.875D, 0.0D, 0.05D, 0.0D);
            }
            if (level.random.nextInt(20) == 0) {
                level.addParticle(ParticleTypes.CLOUD, x - dir.getStepX() * 2.375D, y,
                        z - dir.getStepZ() * 2.375D, 0.0D, 0.05D, 0.0D);
            }
            if (level.random.nextInt(20) == 0) {
                level.addParticle(ParticleTypes.CLOUD, x + dir.getStepX() * 0.875D, y,
                        z + dir.getStepZ() * 0.875D, 0.0D, 0.05D, 0.0D);
            }
            if (level.random.nextInt(20) == 0) {
                level.addParticle(ParticleTypes.CLOUD, x + dir.getStepX() * 2.375D, y,
                        z + dir.getStepZ() * 2.375D, 0.0D, 0.05D, 0.0D);
            }
        }
        if (this.pyroVenting && level.getGameTime() % 2L == 0L) {
            double soot = 0x20 / 255.0D;
            level.addParticle(HbmParticleTypes.PYRO_OVEN_TOWER.get(), x, y, z, soot, soot, soot);
        }
        PyroOvenClientSounds.tick(this);
    }

    /**
     * Direct port of TileEntityMachinePyroOven's processing path.
     */
    private void tickServer(Level level) {
        boolean changed = false;

        long charged = BatteryPackItem.dischargeIntoMachine(this.items.get(SLOT_BATTERY), this.energy, MAX_ENERGY);
        if (charged != this.energy) {
            this.energy = charged;
            changed = true;
        }
        changed |= configureInput();

        // The original sends the process fluid through all five side ports.
        changed |= sendOutput(level);
        boolean wasVenting = this.pyroVenting;
        this.pyroVenting = sendSmoke(level);
        changed |= wasVenting != this.pyroVenting;

        int speed = upgradeLevel(MachineUpgradeItem.UpgradeType.SPEED);
        int powerSaving = upgradeLevel(MachineUpgradeItem.UpgradeType.POWER);
        int overdrive = upgradeLevel(MachineUpgradeItem.UpgradeType.OVERDRIVE);
        long consumption = consumption(speed + overdrive * 2, powerSaving);
        // The old tile checks this pre-overdrive requirement, then subtracts
        // the full overdrive draw after the process advances.
        long minimumConsumption = consumption(speed, powerSaving);
        Optional<PyroOvenRecipe> holder = pyroRecipe(level);
        boolean wasProgressing = this.pyroProgressing;
        this.pyroProgressing = false;

        if (holder.isPresent() && canProcess(holder.get(), minimumConsumption)) {
            PyroOvenRecipe recipe = holder.get();
            int duration = Math.max(1, (recipe.duration() - speed * (recipe.duration() / 4)) / (overdrive * 2 + 1));
            this.pyroDuration = duration;
            this.progress++;
            this.energy -= consumption;
            this.pyroProgressing = true;
            this.pyroAnimation++;
            HbmPollution.bufferedPolluteIntoTanks(
                    level,
                    this.worldPosition,
                    HbmPollutionType.SOOT,
                    HbmPollutionConstants.SOOT_PER_SECOND,
                    this::smokeTank
            );
            if (this.progress >= duration) {
                this.progress = 0;
                finishRecipe(recipe);
                this.completed++;
            }
            changed = true;
        } else if (this.progress != 0) {
            this.progress = 0;
            changed = true;
        }
        if (wasProgressing != this.pyroProgressing) {
            changed = true;
        }
        if (changed) {
            setChangedAndSync();
        }
    }

    private boolean configureInput() {
        ItemStack identifier = this.items.get(SLOT_IDENTIFIER);
        if (!(identifier.getItem() instanceof FluidIdentifierItem)) {
            return false;
        }
        com.reinhardt.hbm.fluid.HbmFluidDefinition selected = FluidIdentifierItem.primary(identifier);
        if (selected.isNone() || this.tanks[INPUT_TANK].amount() > 0
                || this.tanks[INPUT_TANK].type() == selected) {
            return false;
        }
        this.tanks[INPUT_TANK].setType(selected);
        return true;
    }

    private Optional<PyroOvenRecipe> pyroRecipe(Level level) {
        PyroOvenRecipe.Input input = new PyroOvenRecipe.Input(
                this.items.get(SLOT_INPUT), this.tanks[INPUT_TANK].type(), this.tanks[INPUT_TANK].amount());
        Optional<PyroOvenRecipe> celestial = CelestialBedrockOreProcessing.pyro(input.item());
        if (celestial.isPresent()) {
            return celestial;
        }
        Optional<PyroOvenRecipe> staticRecipe = level.getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.PYRO_OVEN.get()).stream()
                .filter(recipe -> recipe.value().matches(input, level))
                .map(RecipeHolder::value)
                .findFirst();
        if (staticRecipe.isPresent()) {
            return staticRecipe;
        }
        Optional<PyroOvenRecipe> bedrockRecipe = pyroBedrockOreRecipe();
        return bedrockRecipe.isPresent() ? bedrockRecipe : pyroSolidFuelRecipe();
    }

    /** Direct runtime equivalent of PyroOvenRecipes' BedrockOreType loop. */
    private Optional<PyroOvenRecipe> pyroBedrockOreRecipe() {
        ItemStack input = this.items.get(SLOT_INPUT);
        if (!(input.getItem() instanceof BedrockOreItem)) {
            return Optional.empty();
        }
        BedrockOreItem.Grade roastedGrade = switch (BedrockOreItem.gradeOf(input)) {
            case BASE -> BedrockOreItem.Grade.BASE_ROASTED;
            case PRIMARY -> BedrockOreItem.Grade.PRIMARY_ROASTED;
            case SULFURIC_BYPRODUCT -> BedrockOreItem.Grade.SULFURIC_ROASTED;
            case SOLVENT_BYPRODUCT -> BedrockOreItem.Grade.SOLVENT_ROASTED;
            case RAD_BYPRODUCT -> BedrockOreItem.Grade.RAD_ROASTED;
            default -> null;
        };
        if (roastedGrade == null) {
            return Optional.empty();
        }
        ItemStack output = BedrockOreItem.definitionOf(input) == null
                ? BedrockOreItem.stackFor(HbmItems.BEDROCK_ORE_NEW, roastedGrade, BedrockOreItem.typeOf(input))
                : BedrockOreItem.stackFor(HbmItems.BEDROCK_ORE_NEW, roastedGrade, BedrockOreItem.definitionOf(input));
        return Optional.of(new PyroOvenRecipe(
                "pyrolysis.bedrock_ore",
                new PyroOvenRecipe.ItemInput(Ingredient.of(input.getItem()), 1),
                PyroOvenRecipe.FluidInput.EMPTY,
                output,
                new PyroOvenRecipe.FluidOutput(HbmFluids.byName("vitriol").orElse(HbmFluids.none()), 50),
                10
        ));
    }

    /**
     * PyroOvenRecipes#registerSFAuto is generated from every flammable fluid
     * at runtime in 1.7.10. Keep it runtime-derived here as well so fluid
     * heat values remain authoritative and no handwritten fuel list drifts.
     */
    private Optional<PyroOvenRecipe> pyroSolidFuelRecipe() {
        if (!this.items.get(SLOT_INPUT).isEmpty() || this.tanks[INPUT_TANK].amount() <= 0) {
            return Optional.empty();
        }
        com.reinhardt.hbm.fluid.HbmFluidDefinition fluid = this.tanks[INPUT_TANK].type();
        long heatPerBucket = fluid.flammableHeatEnergy();
        if (fluid.isNone() || heatPerBucket <= 0L) {
            return Optional.empty();
        }
        boolean balefire = fluid.name().equals("balefire");
        long targetHeat = balefire ? 24_000_000L : 1_440_000L;
        long rawAmount = targetHeat * 1_000L / 2L / heatPerBucket;
        int amount = rawAmount > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) rawAmount;
        if (amount > 10_000) {
            amount -= amount % 1_000;
        } else if (amount > 1_000) {
            amount -= amount % 100;
        } else if (amount > 100) {
            amount -= amount % 10;
        }
        amount = Math.max(1, amount);
        ItemStack output = new ItemStack(balefire ? HbmItems.SOLID_FUEL_BF.get() : HbmItems.SOLID_FUEL.get());
        return Optional.of(new PyroOvenRecipe(
                "pyrolysis.solid_fuel",
                PyroOvenRecipe.ItemInput.EMPTY,
                new PyroOvenRecipe.FluidInput(fluid, amount),
                output,
                PyroOvenRecipe.FluidOutput.EMPTY,
                60
        ));
    }

    private boolean canProcess(PyroOvenRecipe recipe, long consumption) {
        if (this.energy < consumption) {
            return false;
        }
        if (!recipe.itemInput().isEmpty() && !recipe.itemInput().matches(this.items.get(SLOT_INPUT))) {
            return false;
        }
        if (recipe.itemInput().isEmpty() && !this.items.get(SLOT_INPUT).isEmpty()) {
            return false;
        }
        if (!recipe.fluidInput().isEmpty()
                && !recipe.fluidInput().matches(this.tanks[INPUT_TANK].type(), this.tanks[INPUT_TANK].amount())) {
            return false;
        }
        if (!recipe.itemOutput().isEmpty() && !hasExactOutputSpace(recipe.itemOutput(), SLOT_OUTPUT)) {
            return false;
        }
        return recipe.fluidOutput().isEmpty() || (this.tanks[OUTPUT_TANK].amount() == 0
                || this.tanks[OUTPUT_TANK].type() == recipe.fluidOutput().fluid())
                && this.tanks[OUTPUT_TANK].amount() + recipe.fluidOutput().amount()
                <= this.tanks[OUTPUT_TANK].capacity();
    }

    private void finishRecipe(PyroOvenRecipe recipe) {
        if (!recipe.itemOutput().isEmpty()) {
            ItemStack output = recipe.group().equals("pyrolysis.tar_soot")
                    ? HbmItems.variantStack(HbmItems.POWDER_ASH_ITEMS, "soot")
                    : recipe.itemOutput().copy();
            insertExactOutput(output, SLOT_OUTPUT);
        }
        if (!recipe.fluidOutput().isEmpty()) {
            this.tanks[OUTPUT_TANK].fill(recipe.fluidOutput().fluid(), recipe.fluidOutput().amount(), false);
        }
        if (!recipe.itemInput().isEmpty()) {
            this.items.get(SLOT_INPUT).shrink(recipe.itemInput().count());
            if (this.items.get(SLOT_INPUT).isEmpty()) {
                this.items.set(SLOT_INPUT, ItemStack.EMPTY);
            }
        }
        if (!recipe.fluidInput().isEmpty()) {
            this.tanks[INPUT_TANK].drain(recipe.fluidInput().fluid(), recipe.fluidInput().amount(), false);
        }
    }

    private int upgradeLevel(MachineUpgradeItem.UpgradeType type) {
        int level = 0;
        for (int slot = SLOT_UPGRADE_FIRST; slot <= SLOT_UPGRADE_LAST; slot++) {
            ItemStack stack = this.items.get(slot);
            if (MachineUpgradeItem.isMachineUpgrade(stack) && MachineUpgradeItem.upgradeType(stack) == type) {
                level += Math.max(0, MachineUpgradeItem.upgradeTier(stack));
            }
        }
        return Math.min(3, level);
    }

    private static long consumption(int speedAndOverdrive, int powerSaving) {
        long multiplier = speedAndOverdrive + 1L;
        return 10_000L * multiplier * multiplier / (powerSaving + 1L);
    }

    private boolean sendOutput(Level level) {
        if (this.tanks[OUTPUT_TANK].amount() <= 0 || this.tanks[OUTPUT_TANK].type().isNone()) {
            return false;
        }
        boolean changed = false;
        Direction portFace = serviceFace();
        for (BlockPos port : servicePorts()) {
            if (this.tanks[OUTPUT_TANK].amount() <= 0) {
                break;
            }
            FluidStack output = HbmFluids.toNeoStack(this.tanks[OUTPUT_TANK].type(),
                    this.tanks[OUTPUT_TANK].amount());
            int accepted = HbmFluidNetworks.fillInto(level, port, portFace, output, this.worldPosition, true);
            if (accepted > 0) {
                this.tanks[OUTPUT_TANK].drain(this.tanks[OUTPUT_TANK].type(), accepted, false);
                changed = true;
            }
        }
        return changed;
    }

    private boolean sendSmoke(Level level) {
        BlockPos exhaust = exhaustPos();
        return HbmPollution.sendSmoke(level, this.worldPosition, exhaust, Direction.UP,
                smokeTank(HbmPollutionType.SOOT),
                smokeTank(HbmPollutionType.HEAVYMETAL),
                smokeTank(HbmPollutionType.POISON));
    }

    @Nullable
    private HbmFluidTank smokeTank(HbmPollutionType type) {
        return switch (type) {
            case SOOT, FALLOUT -> tank(SOOT_TANK);
            case HEAVYMETAL -> tank(HEAVYMETAL_TANK);
            case POISON -> tank(POISON_TANK);
        };
    }

    private boolean hasExactOutputSpace(ItemStack output, int slot) {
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
    public long energyDemandPerTick() {
        return 10_000L;
    }

    @Override
    public int outputStart() {
        return SLOT_OUTPUT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_BATTERY ? BatteryPackItem.isBattery(stack)
                : slot == SLOT_INPUT
                || (slot == SLOT_IDENTIFIER && stack.getItem() instanceof FluidIdentifierItem)
                || (slot >= SLOT_UPGRADE_FIRST && slot <= SLOT_UPGRADE_LAST && isPyroUpgrade(stack));
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{SLOT_INPUT, SLOT_OUTPUT};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUTPUT;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new com.reinhardt.hbm.menu.PyroOvenMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return servicePorts();
    }

    /**
     * The pyro oven has a separate smoke exhaust, so it cannot use the generic
     * all-tank handler at that position.
     */
    @Nullable
    public IFluidHandler fluidHandler(BlockPos accessorPos, @Nullable Direction side) {
        BlockPos exhaust = exhaustPos();
        if (accessorPos.equals(exhaust)) {
            return new TankHandler(new int[0], new int[]{SOOT_TANK, HEAVYMETAL_TANK, POISON_TANK});
        }
        return servicePorts().contains(accessorPos)
                ? new TankHandler(new int[]{INPUT_TANK}, new int[]{OUTPUT_TANK})
                : null;
    }

    private Direction serviceFace() {
        return switch (facing()) {
            case NORTH -> Direction.WEST;
            case SOUTH -> Direction.EAST;
            case WEST -> Direction.SOUTH;
            case EAST -> Direction.NORTH;
            case UP, DOWN -> throw new IllegalStateException("Pyro oven requires a horizontal facing");
        };
    }

    private BlockPos exhaustPos() {
        return switch (facing()) {
            case NORTH -> this.worldPosition.offset(1, 3, 0).immutable();
            case SOUTH -> this.worldPosition.offset(-1, 3, 0).immutable();
            case WEST -> this.worldPosition.offset(0, 3, -1).immutable();
            case EAST -> this.worldPosition.offset(0, 3, 1).immutable();
            case UP, DOWN -> throw new IllegalStateException("Pyro oven requires a horizontal facing");
        };
    }

    private List<BlockPos> servicePorts() {
        // Exact expansion of TileEntityMachinePyroOven#getConPos, preserving its ordered five ports.
        return switch (facing()) {
            case NORTH -> List.of(
                    this.worldPosition.offset(-3, 0, -2).immutable(), this.worldPosition.offset(-3, 0, -1).immutable(),
                    this.worldPosition.offset(-3, 0, 0).immutable(), this.worldPosition.offset(-3, 0, 1).immutable(),
                    this.worldPosition.offset(-3, 0, 2).immutable());
            case SOUTH -> List.of(
                    this.worldPosition.offset(3, 0, 2).immutable(), this.worldPosition.offset(3, 0, 1).immutable(),
                    this.worldPosition.offset(3, 0, 0).immutable(), this.worldPosition.offset(3, 0, -1).immutable(),
                    this.worldPosition.offset(3, 0, -2).immutable());
            case WEST -> List.of(
                    this.worldPosition.offset(-2, 0, 3).immutable(), this.worldPosition.offset(-1, 0, 3).immutable(),
                    this.worldPosition.offset(0, 0, 3).immutable(), this.worldPosition.offset(1, 0, 3).immutable(),
                    this.worldPosition.offset(2, 0, 3).immutable());
            case EAST -> List.of(
                    this.worldPosition.offset(2, 0, -3).immutable(), this.worldPosition.offset(1, 0, -3).immutable(),
                    this.worldPosition.offset(0, 0, -3).immutable(), this.worldPosition.offset(-1, 0, -3).immutable(),
                    this.worldPosition.offset(-2, 0, -3).immutable());
            case UP, DOWN -> throw new IllegalStateException("Pyro oven requires a horizontal facing");
        };
    }

    private static boolean isPyroUpgrade(ItemStack stack) {
        if (!MachineUpgradeItem.isMachineUpgrade(stack)) {
            return false;
        }
        MachineUpgradeItem.UpgradeType type = MachineUpgradeItem.upgradeType(stack);
        return type == MachineUpgradeItem.UpgradeType.SPEED
                || type == MachineUpgradeItem.UpgradeType.POWER
                || type == MachineUpgradeItem.UpgradeType.OVERDRIVE;
    }

    @Override
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return servicePorts().contains(accessorPos) || accessorPos.equals(exhaustPos());
    }

    public HbmFluidTank tank(int index) {
        return index >= 0 && index < this.tanks.length ? this.tanks[index] : null;
    }

    public boolean pyroProgressing() {
        return this.pyroProgressing;
    }

    public boolean pyroVenting() {
        return this.pyroVenting;
    }

    public int pyroAnimation() {
        return this.pyroAnimation;
    }

    public float pyroAnimation(float partialTick) {
        if (!this.pyroProgressing) {
            return this.pyroAnimation;
        }
        return this.pyroPreviousAnimation + (this.pyroAnimation - this.pyroPreviousAnimation) * partialTick;
    }

    public int pyroDuration() {
        return this.pyroDuration;
    }

    private Direction facing() {
        return this.getBlockState().hasProperty(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                : Direction.SOUTH;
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
        tag.putBoolean("pyro_progressing", this.pyroProgressing);
        tag.putBoolean("pyro_venting", this.pyroVenting);
        tag.putInt("pyro_animation", this.pyroAnimation);
        tag.putInt("pyro_duration", this.pyroDuration);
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
        this.pyroProgressing = tag.getBoolean("pyro_progressing");
        this.pyroVenting = tag.getBoolean("pyro_venting");
        int previousPyroAnimation = this.pyroAnimation;
        this.pyroAnimation = Math.max(0, tag.getInt("pyro_animation"));
        if (this.level != null && this.level.isClientSide) {
            if (!this.pyroAnimationClientInitialized) {
                this.pyroPreviousAnimation = this.pyroAnimation;
                this.pyroAnimationClientInitialized = true;
            } else {
                this.pyroPreviousAnimation = previousPyroAnimation;
            }
        } else {
            this.pyroPreviousAnimation = this.pyroAnimation;
        }
        this.pyroDuration = Math.max(1, tag.getInt("pyro_duration"));
        for (int tank = 0; tank < this.tanks.length; tank++) {
            this.tanks[tank].load(tag.getCompound("Tank" + tank));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }

    /** Explicit tank-index view for the capability. */
    private final class TankHandler implements IFluidHandler {
        private final int[] fillTanks;
        private final int[] drainTanks;

        private TankHandler(int[] fillTanks, int[] drainTanks) {
            this.fillTanks = fillTanks;
            this.drainTanks = drainTanks;
        }

        @Override
        public int getTanks() {
            return this.fillTanks.length + this.drainTanks.length;
        }

        private HbmFluidTank tankAt(int index) {
            int[] all = new int[this.fillTanks.length + this.drainTanks.length];
            System.arraycopy(this.fillTanks, 0, all, 0, this.fillTanks.length);
            System.arraycopy(this.drainTanks, 0, all, this.fillTanks.length, this.drainTanks.length);
            return index >= 0 && index < all.length ? tank(all[index]) : null;
        }

        @Override
        public FluidStack getFluidInTank(int index) {
            HbmFluidTank tank = tankAt(index);
            return tank == null ? FluidStack.EMPTY : tank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int index) {
            HbmFluidTank tank = tankAt(index);
            return tank == null ? 0 : tank.capacity();
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return index >= 0 && index < this.fillTanks.length && !stack.isEmpty();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            com.reinhardt.hbm.fluid.HbmFluidDefinition fluid = HbmFluids
                    .fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            int remaining = resource.getAmount();
            int filled = 0;
            for (int tankIndex : this.fillTanks) {
                HbmFluidTank tank = tank(tankIndex);
                if (tank == null || remaining <= 0) {
                    continue;
                }
                if (!tank.type().isNone() && tank.type() != fluid) {
                    continue;
                }
                int accepted = tank.fill(fluid, remaining, action.simulate());
                filled += accepted;
                remaining -= accepted;
            }
            if (filled > 0 && action.execute()) {
                setChangedAndSync();
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            com.reinhardt.hbm.fluid.HbmFluidDefinition fluid = HbmFluids
                    .fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            for (int tankIndex : this.drainTanks) {
                HbmFluidTank tank = tank(tankIndex);
                if (tank == null || tank.amount() <= 0 || tank.type() != fluid) {
                    continue;
                }
                int drained = Math.min(tank.amount(), resource.getAmount());
                tank.drain(fluid, drained, action.simulate());
                if (action.execute()) {
                    setChangedAndSync();
                }
                return HbmFluids.toNeoStack(fluid, drained);
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            for (int tankIndex : this.drainTanks) {
                HbmFluidTank tank = tank(tankIndex);
                if (tank == null || tank.amount() <= 0) {
                    continue;
                }
                int drained = Math.min(tank.amount(), maxDrain);
                HbmFluidTank target = tank;
                target.drain(target.type(), drained, action.simulate());
                if (action.execute()) {
                    setChangedAndSync();
                }
                return HbmFluids.toNeoStack(target.type(), drained);
            }
            return FluidStack.EMPTY;
        }
    }
}

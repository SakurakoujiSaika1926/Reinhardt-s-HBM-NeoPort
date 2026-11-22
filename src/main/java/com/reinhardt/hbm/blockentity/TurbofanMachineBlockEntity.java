package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.config.HbmConfig;

import com.reinhardt.hbm.fluid.CombustibleFuelGrade;
import com.reinhardt.hbm.util.HbmFluidContainerTransfer;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.MachineUpgradeItem;
import com.reinhardt.hbm.menu.TurbofanMenu;
import com.reinhardt.hbm.pollution.HbmPollution;
import com.reinhardt.hbm.pollution.HbmPollutionType;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmDamageTypes;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.rtty.RttyInfo;
import com.reinhardt.hbm.rtty.RttyValueProvider;
import com.reinhardt.hbm.util.FluidCopiable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineTurbofan}: burns AERO-grade
 * fuel from one tank, stores power, produces a damaging jet and collects blood
 * from entities killed by its blades.
 */
public final class TurbofanMachineBlockEntity extends AbstractMachineBlockEntity
        implements FluidCopiable, RttyValueProvider {
    public static final String MACHINE_ID = "machine_turbofan";
    public static final int SLOT_COUNT = 5;
    public static final int SLOT_CONTAINER_INPUT = 0;
    public static final int SLOT_CONTAINER_OUTPUT = 1;
    public static final int SLOT_AFTERBURNER = 2;
    public static final int SLOT_BATTERY = 3;
    public static final int SLOT_IDENTIFIER = 4;
    public static final long MAX_ENERGY = 1_000_000L;
    public static final int FUEL_TANK = 0;
    public static final int BLOOD_TANK = 1;
    public static final int SOOT_TANK = 2;
    public static final int HEAVYMETAL_TANK = 3;
    public static final int POISON_TANK = 4;

    private int afterburner;
    private boolean wasOn;
    private boolean showBlood;
    private int output;
    private int consumption;
    private float spin;
    private float lastSpin;
    private int momentum;

    public TurbofanMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.TURBOFAN_MACHINE.get(), pos, state, SLOT_COUNT,
                24_000, 24_000, 150, 150, 150);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TurbofanMachineBlockEntity turbofan) {
        if (level.isClientSide) {
            turbofan.tickClient();
            return;
        }
        turbofan.tickServer(level);
    }

    /** Client spin state copied from TileEntityMachineTurbofan#updateEntity. */
    private void tickClient() {
        this.lastSpin = this.spin;
        if (this.wasOn) {
            this.momentum = Math.min(100, this.momentum + 1);
        } else {
            this.momentum = Math.max(0, this.momentum - 1);
        }
        this.spin += this.momentum / 2.0F;
        if (this.spin >= 360.0F) {
            this.spin -= 360.0F;
            this.lastSpin -= 360.0F;
        }
        com.reinhardt.hbm.client.sound.TurbofanClientSounds.tick(this);
    }

    /** Direct port of TileEntityMachineTurbofan#updateEntity. */
    private void tickServer(Level level) {
        HbmFluidTank fuel = tank(FUEL_TANK);
        HbmFluidTank blood = tank(BLOOD_TANK);
        if (fuel == null || blood == null) {
            return;
        }

        boolean changed = false;
        changed |= configureFuel();
        changed |= drainContainer();
        HbmFluidDefinition bloodFluid = HbmFluids.byName("blood").orElse(HbmFluids.none());
        if (blood.type() != bloodFluid && blood.amount() == 0) {
            blood.setType(bloodFluid);
            changed = true;
        }

        int previousAfterburner = this.afterburner;
        this.afterburner = afterburnerLevel();
        if (this.afterburner != previousAfterburner) {
            changed = true;
        }

        boolean redstone = false;
        for (BlockPos port : servicePorts()) {
            if (level.hasNeighborSignal(port)) {
                redstone = true;
                break;
            }
        }

        HbmFluidDefinition burnedFuel = fuel.type();
        long burnValue = burnedFuel.combustibleFuelGrade() == CombustibleFuelGrade.AERO
                ? burnedFuel.combustibleHeatEnergy() / 1_000L : 0L;
        int amount = 1 + this.afterburner;
        int amountToBurn = Math.min(amount, fuel.amount());
        boolean previousWasOn = this.wasOn;
        this.wasOn = false;
        this.output = 0;
        this.consumption = 0;

        if (!redstone && amountToBurn > 0) {
            // The old machine consumed whatever its identifier subscribed to;
            // only AERO-grade combustible fluid creates output or a jet.
            this.wasOn = true;
            fuel.drain(burnedFuel, amountToBurn, false);
            // HBM 1.7.10 FluidTank#setFill(0) retained its configured type.
            // The modern shared tank clears its type when drained, which would
            // otherwise make the turbofan stop subscribing to its fuel pipe.
            if (fuel.amount() == 0 && !burnedFuel.isNone()) {
                fuel.setType(burnedFuel);
            }
            this.output = (int) Math.min(Integer.MAX_VALUE,
                    burnValue * amountToBurn * (1.0D + Math.min(this.afterburner / 3.0D, 4.0D)));
            this.energy = Math.min(MAX_ENERGY, this.energy + this.output);
            this.consumption = amountToBurn;
            if (level.getGameTime() % 20L == 0L) {
                HbmPollution.bufferedPolluteFluidIntoTanks(level, this.worldPosition, burnedFuel,
                        HbmPollution.ReleaseType.BURN, this::smokeTank);
            }
            changed = true;
        }

        changed |= pullFuel(level);
        long afterCharge = BatteryPackItem.chargeFromMachine(this.items.get(SLOT_BATTERY), this.energy);
        if (afterCharge != this.energy) {
            this.energy = afterCharge;
            changed = true;
        }
        changed |= sendOutputs(level);

        // The legacy burn value is assigned inside the non-redstone branch, so
        // an externally powered shutdown never emits a jet or damages entities.
        if (this.wasOn && burnValue > 0L && amountToBurn > 0) {
            jetEffects(level);
        }
        if (previousWasOn != this.wasOn) {
            changed = true;
        }
        if (changed) {
            setChangedAndSync();
        }
    }

    private boolean configureFuel() {
        HbmFluidTank fuel = tank(FUEL_TANK);
        ItemStack identifier = this.items.get(SLOT_IDENTIFIER);
        if (!(identifier.getItem() instanceof FluidIdentifierItem)) {
            // The 1.7.10 constructor and NBT tank state leave an unconfigured
            // turbofan set to kerosene even while empty. HbmFluidTank clears to
            // NONE at zero volume, including after an empty tank is reloaded.
            if (fuel != null && fuel.amount() == 0 && fuel.type().isNone()) {
                fuel.setType(HbmFluids.byName("kerosene").orElse(HbmFluids.none()));
                return true;
            }
            return false;
        }
        HbmFluidDefinition selected = FluidIdentifierItem.primary(identifier);
        if (selected.isNone() || fuel == null || fuel.type() == selected) {
            return false;
        }
        fuel.setType(selected);
        return true;
    }

    private boolean drainContainer() {
        HbmFluidTank fuel = tank(FUEL_TANK);
        if (fuel == null) {
            return false;
        }
        ItemStack input = this.items.get(SLOT_CONTAINER_INPUT);
        boolean changed = HbmFluidContainerTransfer.drainIntoTank(
                input,
                fuel,
                fluid -> fuel.type().isNone() || fuel.type() == fluid,
                this::canInsertContainerOutput,
                this::insertContainerOutput
        );
        if (input.isEmpty()) {
            this.items.set(SLOT_CONTAINER_INPUT, ItemStack.EMPTY);
        }
        return changed;
    }

    private boolean canInsertContainerOutput(ItemStack output) {
        return output.isEmpty() || this.items.get(SLOT_CONTAINER_OUTPUT).isEmpty()
                || ItemStack.isSameItemSameComponents(this.items.get(SLOT_CONTAINER_OUTPUT), output)
                && this.items.get(SLOT_CONTAINER_OUTPUT).getCount() + output.getCount()
                <= this.items.get(SLOT_CONTAINER_OUTPUT).getMaxStackSize();
    }

    private void insertContainerOutput(ItemStack output) {
        if (output.isEmpty()) {
            return;
        }
        if (this.items.get(SLOT_CONTAINER_OUTPUT).isEmpty()) {
            this.items.set(SLOT_CONTAINER_OUTPUT, output.copy());
        } else {
            this.items.get(SLOT_CONTAINER_OUTPUT).grow(output.getCount());
        }
    }

    private int afterburnerLevel() {
        ItemStack upgrade = this.items.get(SLOT_AFTERBURNER);
        if (isLegacyItem(upgrade, "flame_pony")) {
            return 100;
        }
        return MachineUpgradeItem.upgradeType(upgrade) == MachineUpgradeItem.UpgradeType.AFTERBURN
                ? Math.max(0, MachineUpgradeItem.upgradeTier(upgrade)) : 0;
    }

    private boolean pullFuel(Level level) {
        HbmFluidTank fuel = tank(FUEL_TANK);
        if (fuel == null || fuel.type().isNone() || fuel.amount() >= fuel.capacity()) {
            return false;
        }
        boolean changed = false;
        List<BlockPos> ports = servicePorts();
        for (int index = 0; index < ports.size() && fuel.amount() < fuel.capacity(); index++) {
            Direction portFace = serviceFace(index);
            int requested = fuel.capacity() - fuel.amount();
            FluidStack drained = HbmFluidNetworks.drainFrom(level, ports.get(index), portFace, fuel.type(),
                    requested, this.worldPosition, true);
            if (drained.isEmpty()) {
                continue;
            }
            int inserted = fuel.fill(fuel.type(), drained.getAmount(), false);
            if (inserted > 0) {
                changed = true;
            }
        }
        return changed;
    }

    private boolean sendOutputs(Level level) {
        HbmFluidTank blood = tank(BLOOD_TANK);
        if (blood == null || blood.amount() <= 0 || blood.type().isNone()) {
            return false;
        }
        boolean changed = false;
        List<BlockPos> ports = servicePorts();
        for (int index = 0; index < ports.size() && blood.amount() > 0; index++) {
            Direction portFace = serviceFace(index);
            FluidStack output = HbmFluids.toNeoStack(blood.type(), blood.amount());
            int accepted = HbmFluidNetworks.fillInto(level, ports.get(index), portFace, output,
                    this.worldPosition, true);
            if (accepted > 0) {
                blood.drain(blood.type(), accepted, false);
                changed = true;
            }
        }
        return changed;
    }

    private boolean sendSmoke(Level level) {
        return HbmPollution.sendSmoke(level, this.worldPosition, exhaustPos(), Direction.UP,
                smokeTank(HbmPollutionType.SOOT),
                smokeTank(HbmPollutionType.HEAVYMETAL),
                smokeTank(HbmPollutionType.POISON));
    }

    private HbmFluidTank smokeTank(HbmPollutionType type) {
        return switch (type) {
            case SOOT, FALLOUT -> tank(SOOT_TANK);
            case HEAVYMETAL -> tank(HEAVYMETAL_TANK);
            case POISON -> tank(POISON_TANK);
        };
    }

    private void jetEffects(Level level) {
        Direction nozzle = nozzleDirection();
        Direction side = jetSide();
        if (this.afterburner > 0) {
            for (int index = 0; index < 2; index++) {
                double speed = 2.0D + level.random.nextDouble() * 3.0D;
                double deviation = level.random.nextGaussian() * 0.2D;
                level.addParticle(HbmParticleTypes.GAS_FLARE_FLAME.get(),
                        this.worldPosition.getX() + 0.5D - nozzle.getStepX() * (3 - index),
                        this.worldPosition.getY() + 1.5D,
                        this.worldPosition.getZ() + 0.5D - nozzle.getStepZ() * (3 - index),
                        -nozzle.getStepX() * speed + deviation, 0.0D,
                        -nozzle.getStepZ() * speed + deviation);
            }
            if (this.afterburner > 90 && level.random.nextInt(30) == 0) {
                level.playSound(null, this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.5D,
                        this.worldPosition.getZ() + 0.5D, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS,
                        3.0F, 0.95F + level.random.nextFloat() * 0.2F);
            }
        }

        AABB exhaust = jetAabb(nozzle, side, -3.5D, -19.5D);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, exhaust)) {
            if (this.afterburner > 0) {
                entity.igniteForSeconds(5.0F);
                entity.hurt(level.damageSources().onFire(), 5.0F);
            }
            entity.setDeltaMovement(entity.getDeltaMovement().add(
                    -nozzle.getStepX() * 0.2D, 0.0D, -nozzle.getStepZ() * 0.2D));
        }

        AABB intake = jetAabb(nozzle, side, 3.5D, 8.5D);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, intake)) {
            entity.setDeltaMovement(entity.getDeltaMovement().add(
                    -nozzle.getStepX() * 0.2D, 0.0D, -nozzle.getStepZ() * 0.2D));
        }

        AABB blades = jetAabb(nozzle, side, 3.5D, 3.75D);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, blades)) {
            boolean wasAlive = entity.isAlive();
            entity.hurt(level.damageSources().source(HbmDamageTypes.TURBOFAN), 1_000.0F);
            if (wasAlive && !entity.isAlive() && entity instanceof LivingEntity) {
                HbmFluidTank blood = tank(BLOOD_TANK);
                if (blood != null) {
                    blood.fill(HbmFluids.byName("blood").orElse(HbmFluids.none()), 50, false);
                    this.showBlood = true;
                }
                TurretCasingEffects.spawnMaxwellGib(level, (LivingEntity) entity, false);
            }
        }
    }

    private AABB jetAabb(Direction forward, Direction side, double first, double second) {
        Vec3 origin = Vec3.atCenterOf(this.worldPosition);
        Vec3 a = origin.add(forward.getStepX() * first - side.getStepX() * 1.5D, 0.0D,
                forward.getStepZ() * first - side.getStepZ() * 1.5D);
        Vec3 b = origin.add(forward.getStepX() * second + side.getStepX() * 1.5D, 3.0D,
                forward.getStepZ() * second + side.getStepZ() * 1.5D);
        return new AABB(Math.min(a.x, b.x), this.worldPosition.getY(), Math.min(a.z, b.z),
                Math.max(a.x, b.x), this.worldPosition.getY() + 3.0D, Math.max(a.z, b.z));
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
        return 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_CONTAINER_INPUT) {
            HbmFluidTank fuel = tank(FUEL_TANK);
            return fuel != null && HbmFluidContainerTransfer.canInsertIntoInputSlot(
                    stack, fuel, fluid -> fuel.type().isNone() || fuel.type() == fluid,
                    this::canInsertContainerOutput);
        }
        if (slot == SLOT_AFTERBURNER) {
            return MachineUpgradeItem.upgradeType(stack) == MachineUpgradeItem.UpgradeType.AFTERBURN
                    || isLegacyItem(stack, "flame_pony");
        }
        if (slot == SLOT_BATTERY) {
            return BatteryPackItem.isBattery(stack);
        }
        return slot == SLOT_IDENTIFIER && stack.getItem() instanceof FluidIdentifierItem;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{0, 1, 2, 3, 4};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_CONTAINER_OUTPUT || slot == SLOT_BATTERY;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TurbofanMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return servicePorts();
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        List<BlockPos> dummies = portDummies();
        if (!dummies.contains(queriedPos)) {
            return null;
        }
        return new TankHandler();
    }

    @Override
    protected int getMenuData(int index) {
        return switch (index) {
            case 0 -> (int) this.energy;
            case 5 -> tank(FUEL_TANK) == null ? 0 : tank(FUEL_TANK).type().oldId();
            case 6 -> tank(FUEL_TANK) == null ? 0 : tank(FUEL_TANK).amount();
            case 7 -> tank(BLOOD_TANK) == null ? 0 : tank(BLOOD_TANK).type().oldId();
            case 8 -> tank(BLOOD_TANK) == null ? 0 : tank(BLOOD_TANK).amount();
            case 11 -> this.afterburner;
            case 12 -> this.showBlood ? 1 : 0;
            default -> super.getMenuData(index);
        };
    }

    @Override
    protected void setMenuData(int index, int value) {
        switch (index) {
            case 0 -> this.energy = Math.max(0, value);
            case 11 -> this.afterburner = Math.max(0, value);
            case 12 -> this.showBlood = value != 0;
            default -> super.setMenuData(index, value);
        }
    }

    // ------------------------------------------------------------------
    // FluidCopiable / RTTY
    // ------------------------------------------------------------------

    @Override
    public void pasteFluidSetting(HbmFluidDefinition fluid, Level level, Player player, BlockPos pos) {
        applyFluidSetting(fluid);
    }

    @Override
    public int[] getFluidIdsToCopy() {
        return new int[]{tankOldId(FUEL_TANK), tankOldId(BLOOD_TANK), tankOldId(SOOT_TANK),
                tankOldId(HEAVYMETAL_TANK), tankOldId(POISON_TANK)};
    }

    private int tankOldId(int index) {
        HbmFluidTank tank = tank(index);
        return tank == null ? 0 : tank.type().oldId();
    }

    public boolean applyFluidSetting(HbmFluidDefinition fluid) {
        if (fluid == null || fluid.isNone()) {
            return false;
        }
        HbmFluidTank fuel = tank(FUEL_TANK);
        if (fuel == null || fuel.type() == fluid) {
            return fuel != null;
        }
        // FluidTank#setType is the old setTankType behavior: changing the
        // identifier also discards the incompatible fuel already stored.
        fuel.setType(fluid);
        setChangedAndSync();
        return true;
    }

    @Override
    public String[] rttyFunctionInfo() {
        return new String[]{
                RttyInfo.PREFIX_VALUE + "state",
                RttyInfo.PREFIX_VALUE + "output",
                RttyInfo.PREFIX_VALUE + "power",
                RttyInfo.PREFIX_VALUE + "fuel",
                RttyInfo.PREFIX_VALUE + "blood",
                RttyInfo.PREFIX_VALUE + "afterburner"
        };
    }

    @Override
    public String provideRttyValue(String name) {
        if (name.equals(RttyInfo.PREFIX_VALUE + "state")) return this.wasOn ? "1" : "0";
        if (name.equals(RttyInfo.PREFIX_VALUE + "output")) return Integer.toString(this.output);
        if (name.equals(RttyInfo.PREFIX_VALUE + "power")) return Long.toString(this.energy);
        if (name.equals(RttyInfo.PREFIX_VALUE + "fuel")) return Integer.toString(tankAmount(FUEL_TANK));
        if (name.equals(RttyInfo.PREFIX_VALUE + "blood")) return Integer.toString(tankAmount(BLOOD_TANK));
        if (name.equals(RttyInfo.PREFIX_VALUE + "afterburner")) return Integer.toString(this.afterburner);
        return null;
    }

    private int tankAmount(int index) {
        HbmFluidTank tank = tank(index);
        return tank == null ? 0 : tank.amount();
    }

    // ------------------------------------------------------------------
    // Ports / directions
    // ------------------------------------------------------------------

    private Direction nozzleDirection() {
        return switch (facing()) {
            case NORTH -> Direction.SOUTH;
            case SOUTH -> Direction.NORTH;
            case WEST -> Direction.EAST;
            case EAST -> Direction.WEST;
            case UP, DOWN -> throw new IllegalStateException("Turbofan requires a horizontal facing");
        };
    }

    /** 1.7.10 turbofan jet width axis: nozzle.getRotation(UP). */
    private Direction jetSide() {
        return switch (facing()) {
            case NORTH -> Direction.EAST;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.SOUTH;
            case EAST -> Direction.NORTH;
            case UP, DOWN -> throw new IllegalStateException("Turbofan requires a horizontal facing");
        };
    }

    private Direction serviceFace(int index) {
        boolean positive = index % 2 == 0;
        return switch (facing()) {
            case NORTH -> positive ? Direction.NORTH : Direction.SOUTH;
            case SOUTH -> positive ? Direction.SOUTH : Direction.NORTH;
            case WEST -> positive ? Direction.WEST : Direction.EAST;
            case EAST -> positive ? Direction.EAST : Direction.WEST;
            case UP, DOWN -> throw new IllegalStateException("Turbofan requires a horizontal facing");
        };
    }

    private BlockPos exhaustPos() {
        return this.worldPosition.above(3).immutable();
    }

    private List<BlockPos> servicePorts() {
        return switch (facing()) {
            case NORTH -> List.of(
                    this.worldPosition.offset(0, 0, -2).immutable(), this.worldPosition.offset(-1, 0, -2).immutable(),
                    this.worldPosition.offset(0, 0, 2).immutable(), this.worldPosition.offset(-1, 0, 2).immutable());
            case SOUTH -> List.of(
                    this.worldPosition.offset(0, 0, 2).immutable(), this.worldPosition.offset(1, 0, 2).immutable(),
                    this.worldPosition.offset(0, 0, -2).immutable(), this.worldPosition.offset(1, 0, -2).immutable());
            case WEST -> List.of(
                    this.worldPosition.offset(-2, 0, 0).immutable(), this.worldPosition.offset(-2, 0, 1).immutable(),
                    this.worldPosition.offset(2, 0, 0).immutable(), this.worldPosition.offset(2, 0, 1).immutable());
            case EAST -> List.of(
                    this.worldPosition.offset(2, 0, 0).immutable(), this.worldPosition.offset(2, 0, -1).immutable(),
                    this.worldPosition.offset(-2, 0, 0).immutable(), this.worldPosition.offset(-2, 0, -1).immutable());
            case UP, DOWN -> throw new IllegalStateException("Turbofan requires a horizontal facing");
        };
    }

    /** The four extra dummies created by MachineTurbofan#fillSpace. */
    private List<BlockPos> portDummies() {
        return switch (facing()) {
            case NORTH -> List.of(
                    this.worldPosition.offset(0, 0, -1).immutable(),
                    this.worldPosition.offset(-1, 0, -1).immutable(),
                    this.worldPosition.offset(0, 0, 1).immutable(),
                    this.worldPosition.offset(-1, 0, 1).immutable());
            case SOUTH -> List.of(
                    this.worldPosition.offset(0, 0, 1).immutable(),
                    this.worldPosition.offset(1, 0, 1).immutable(),
                    this.worldPosition.offset(0, 0, -1).immutable(),
                    this.worldPosition.offset(1, 0, -1).immutable());
            case WEST -> List.of(
                    this.worldPosition.offset(-1, 0, 0).immutable(),
                    this.worldPosition.offset(-1, 0, 1).immutable(),
                    this.worldPosition.offset(1, 0, 0).immutable(),
                    this.worldPosition.offset(1, 0, 1).immutable());
            case EAST -> List.of(
                    this.worldPosition.offset(1, 0, 0).immutable(),
                    this.worldPosition.offset(1, 0, -1).immutable(),
                    this.worldPosition.offset(-1, 0, 0).immutable(),
                    this.worldPosition.offset(-1, 0, -1).immutable());
            case UP, DOWN -> throw new IllegalStateException("Turbofan requires a horizontal facing");
        };
    }

    private Direction facing() {
        return this.getBlockState().hasProperty(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private static boolean isLegacyItem(ItemStack stack, String id) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem())
                .equals(ResourceLocation.fromNamespaceAndPath("reinhardtshbm", id));
    }

    // ------------------------------------------------------------------
    // Renderer / menu accessors
    // ------------------------------------------------------------------

    @Override
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return portDummies().contains(accessorPos);
    }

    public HbmFluidTank tank(int index) {
        return index >= 0 && index < this.tanks.length ? this.tanks[index] : null;
    }

    public int turbofanAfterburner() {
        return this.afterburner;
    }

    public boolean turbofanWasOn() {
        return this.wasOn;
    }

    public boolean turbofanShowBlood() {
        return this.showBlood;
    }

    public float turbofanSpin(float partialTick) {
        return this.lastSpin + (this.spin - this.lastSpin) * partialTick;
    }

    public int turbofanMomentum() {
        return this.momentum;
    }

    public int turbofanOutput() {
        return this.output;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", this.energy);
        tag.putInt("turbofan_afterburner", this.afterburner);
        tag.putBoolean("turbofan_was_on", this.wasOn);
        tag.putBoolean("turbofan_show_blood", this.showBlood);
        tag.putInt("turbofan_output", this.output);
        tag.putInt("turbofan_consumption", this.consumption);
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
        this.afterburner = Math.max(0, tag.getInt("turbofan_afterburner"));
        this.wasOn = tag.getBoolean("turbofan_was_on");
        this.showBlood = tag.getBoolean("turbofan_show_blood");
        this.output = Math.max(0, tag.getInt("turbofan_output"));
        this.consumption = Math.max(0, tag.getInt("turbofan_consumption"));
        for (int tank = 0; tank < this.tanks.length; tank++) {
            this.tanks[tank].load(tag.getCompound("Tank" + tank));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }

    /** Fuel/blood tank view exposed at the four port dummies. */
    private final class TankHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        private HbmFluidTank tankAt(int index) {
            return tank(index == 0 ? FUEL_TANK : BLOOD_TANK);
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
            return index == 0 && !stack.isEmpty();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            HbmFluidTank fuel = tank(FUEL_TANK);
            if (fuel == null || resource.isEmpty()) {
                return 0;
            }
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            int filled = fuel.fill(fluid, resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChangedAndSync();
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            HbmFluidTank blood = tank(BLOOD_TANK);
            if (blood == null || resource.isEmpty() || blood.type().isNone()) {
                return FluidStack.EMPTY;
            }
            HbmFluidDefinition fluid = blood.type();
            if (blood.type() != HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none())) {
                return FluidStack.EMPTY;
            }
            int drained = Math.min(blood.amount(), resource.getAmount());
            blood.drain(fluid, drained, action.simulate());
            if (action.execute()) {
                setChangedAndSync();
            }
            return HbmFluids.toNeoStack(fluid, drained);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            HbmFluidTank blood = tank(BLOOD_TANK);
            if (blood == null || blood.amount() <= 0) {
                return FluidStack.EMPTY;
            }
            HbmFluidDefinition fluid = blood.type();
            int drained = Math.min(blood.amount(), maxDrain);
            blood.drain(fluid, drained, action.simulate());
            if (action.execute()) {
                setChangedAndSync();
            }
            return HbmFluids.toNeoStack(fluid, drained);
        }
    }
}

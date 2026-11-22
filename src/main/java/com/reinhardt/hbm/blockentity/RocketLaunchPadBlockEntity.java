package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.RocketLaunchPadBlock;
import com.reinhardt.hbm.entity.RideableRocketEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.CustomRocketItem;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.item.VotvDriveItem;
import com.reinhardt.hbm.menu.RocketLaunchPadMenu;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.util.HbmFluidContainerTransfer;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import com.reinhardt.hbm.worldgen.dimension.LegacyRocketFlightMath;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Direct successor of {@code TileEntityLaunchPadRocket}.  This is deliberately
 * separate from the Soyuz and Lambda pads: its five inventory slots, ten
 * dynamically typed tanks, source-style tower and VOTV destination rules are
 * all specific to the old assembled space rocket.
 */
public final class RocketLaunchPadBlockEntity extends BlockEntity
        implements PowerEndpoint, MachineInventory, WorldlyContainer, MenuProvider {
    public static final int SLOT_ROCKET = 0;
    public static final int SLOT_DRIVE = 1;
    public static final int SLOT_BATTERY = 2;
    public static final int SLOT_FUEL_IN = 3;
    public static final int SLOT_FUEL_OUT = 4;
    public static final int SLOT_COUNT = 5;
    public static final int TANK_COUNT = RideableRocketData.MAX_STAGES * 2;
    public static final int TANK_CAPACITY = 64_000;
    public static final long MAX_POWER = 100_000L;
    public static final long LAUNCH_COST = MAX_POWER * 3L / 4L;
    public static final int DATA_COUNT = 5 + TANK_COUNT * 3;

    private static final List<AuthoredPort> AUTHORED_PORTS = authoredPorts();
    private static final List<BlockPos> TOWER_COLUMNS = List.of(
            new BlockPos(-4, 0, 2), new BlockPos(-5, 0, 2), new BlockPos(-6, 0, 2),
            new BlockPos(-4, 0, 3), new BlockPos(-4, 0, 4),
            new BlockPos(-6, 0, 3), new BlockPos(-6, 0, 4)
    );
    private static final List<BlockPos> PLATFORM = List.of(
            new BlockPos(-3, 0, 2),
            new BlockPos(-1, 0, 1), new BlockPos(-2, 0, 1), new BlockPos(-3, 0, 1),
            new BlockPos(-4, 0, 1), new BlockPos(-5, 0, 1), new BlockPos(-6, 0, 1),
            new BlockPos(-1, 0, 0), new BlockPos(-2, 0, 0), new BlockPos(-3, 0, 0),
            new BlockPos(-4, 0, 0), new BlockPos(-5, 0, 0), new BlockPos(-6, 0, 0),
            new BlockPos(-1, 0, -1), new BlockPos(-2, 0, -1), new BlockPos(-3, 0, -1),
            new BlockPos(-4, 0, -1), new BlockPos(-5, 0, -1), new BlockPos(-6, 0, -1)
    );

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final HbmFluidTank[] tanks = new HbmFluidTank[TANK_COUNT];
    private final RocketFuelHandler fluidHandler = new RocketFuelHandler();
    private long power;
    private int solidFuel;
    private int solidFuelMax;
    private int towerHeight;
    private boolean canSeeSky = true;
    @Nullable private BlockPos servicePortCacheOrigin;
    @Nullable private Direction servicePortCacheFacing;
    private List<CapabilityPort> servicePorts = List.of();
    private List<BlockPos> servicePortHosts = List.of();
    private List<BlockPos> powerConnectorPositions = List.of();

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) return (int) RocketLaunchPadBlockEntity.this.power;
            if (index == 1) return RocketLaunchPadBlockEntity.this.solidFuel;
            if (index == 2) return RocketLaunchPadBlockEntity.this.solidFuelMax;
            if (index == 3) return RocketLaunchPadBlockEntity.this.towerHeight;
            if (index == 4) return RocketLaunchPadBlockEntity.this.canSeeSky ? 1 : 0;
            int tankIndex = (index - 5) / 3;
            int field = (index - 5) % 3;
            if (tankIndex < 0 || tankIndex >= TANK_COUNT) return 0;
            HbmFluidTank tank = RocketLaunchPadBlockEntity.this.tanks[tankIndex];
            return switch (field) {
                case 0 -> tank.amount();
                case 1 -> tank.capacity();
                case 2 -> tank.type().oldId();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) RocketLaunchPadBlockEntity.this.power = Integer.toUnsignedLong(value);
            else if (index == 1) RocketLaunchPadBlockEntity.this.solidFuel = Math.max(0, value);
            else if (index == 2) RocketLaunchPadBlockEntity.this.solidFuelMax = Math.max(0, value);
            else if (index == 3) RocketLaunchPadBlockEntity.this.towerHeight = Math.max(0, value);
            else if (index == 4) RocketLaunchPadBlockEntity.this.canSeeSky = value != 0;
            else {
                int tankIndex = (index - 5) / 3;
                int field = (index - 5) % 3;
                if (tankIndex >= 0 && tankIndex < TANK_COUNT) {
                    if (field == 0) RocketLaunchPadBlockEntity.this.tanks[tankIndex].setAmount(value);
                    else if (field == 2) RocketLaunchPadBlockEntity.this.tanks[tankIndex].setType(
                            HbmFluids.byOldId(value).orElse(HbmFluids.none()));
                }
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public RocketLaunchPadBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ROCKET_LAUNCH_PAD.get(), pos, state);
        for (int index = 0; index < this.tanks.length; index++) {
            this.tanks[index] = new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RocketLaunchPadBlockEntity pad) {
        if (level.isClientSide) return;
        boolean changed = pad.updateRocketTanks();
        long previousPower = pad.power;
        pad.power = BatteryPackItem.dischargeIntoMachine(pad.items.get(SLOT_BATTERY), pad.power, MAX_POWER);
        changed |= previousPower != pad.power;
        PowerNetworkManager.tickFromEndpoint(level, pad);
        changed |= pad.loadFuelContainer();
        changed |= pad.updateTower();
        if (changed) pad.sync();
    }

    public ContainerData menuData() {
        return this.menuData;
    }

    public HbmFluidTank tank(int index) {
        return index >= 0 && index < TANK_COUNT ? this.tanks[index] : new HbmFluidTank(0);
    }

    public long power() { return this.power; }
    public int solidFuel() { return this.solidFuel; }
    public int solidFuelMax() { return this.solidFuelMax; }
    public int towerHeight() { return this.towerHeight; }
    public boolean canSeeSky() { return this.canSeeSky; }
    @Nullable
    public RideableRocketData rocketDataForRendering() { return rocketData(); }

    /** Server-authoritative GUI/OC launch operation. */
    public boolean launch(@Nullable Player owner) {
        if (!(this.level instanceof ServerLevel serverLevel) || !canLaunch()) return false;
        RideableRocketEntity rocket = new RideableRocketEntity(serverLevel, Vec3.atBottomCenterOf(this.worldPosition.above(3)),
                this.items.get(SLOT_ROCKET), this.items.get(SLOT_DRIVE), owner);
        if (!serverLevel.addFreshEntity(rocket)) return false;

        for (int index = 0; index < TANK_COUNT; index++) {
            this.tanks[index] = new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY);
        }
        this.solidFuel = 0;
        this.solidFuelMax = 0;
        this.power -= LAUNCH_COST;
        this.items.set(SLOT_ROCKET, ItemStack.EMPTY);
        this.items.set(SLOT_DRIVE, ItemStack.EMPTY);
        sync();
        return true;
    }

    /** Literal {@code canLaunch}: loaded rocket + processed drive + 75% power + full configured tanks + valid route. */
    public boolean canLaunch() {
        return rocketData() != null && VotvDriveItem.isDrive(this.items.get(SLOT_DRIVE))
                && this.power >= LAUNCH_COST && tanksFull() && canReachDestination();
    }

    public boolean allowsAutomationPort(BlockPos queriedPos, @Nullable Direction side) {
        if (queriedPos.equals(this.worldPosition)) return true;
        ensureServicePortCache();
        if (side == null) return this.servicePortHosts.contains(queriedPos);
        return this.servicePorts.stream().anyMatch(port -> port.host().equals(queriedPos) && port.face() == side);
    }

    public boolean isAutomationPort(BlockPos queriedPos) {
        return queriedPos.equals(this.worldPosition) || servicePortHosts().contains(queriedPos);
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        return allowsAutomationPort(queriedPos, side) ? this.fluidHandler : null;
    }

    @Override
    public BlockPos getPowerPos() { return this.worldPosition; }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        ensureServicePortCache();
        return this.powerConnectorPositions;
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        ensureServicePortCache();
        return this.servicePorts.stream().anyMatch(port -> port.connector().equals(connectorPos) && port.face() == machineSide);
    }

    @Override
    public long getAvailableOutput() { return 0L; }

    @Override
    public long getRequestedInput() { return Math.max(0L, MAX_POWER - this.power); }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        if (receivedInput > 0L) {
            this.power = Math.min(MAX_POWER, this.power + receivedInput);
            setChanged();
        }
    }

    @Override
    public Component getPowerStatus() {
        return Component.translatable("message.reinhardtshbm.power.launch_pad_rocket", this.power, MAX_POWER);
    }

    @Override
    public int getContainerSize() { return SLOT_COUNT; }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public void clearContent() {
        for (int index = 0; index < this.items.size(); index++) this.items.set(index, ItemStack.EMPTY);
        sync();
    }

    @Override
    public ItemStack getItem(int slot) {
        return validSlot(slot) ? this.items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (!validSlot(slot) || amount <= 0) return ItemStack.EMPTY;
        ItemStack result = this.items.get(slot).split(amount);
        if (!result.isEmpty()) sync();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!validSlot(slot)) return ItemStack.EMPTY;
        ItemStack result = this.items.get(slot);
        this.items.set(slot, ItemStack.EMPTY);
        return result;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!validSlot(slot)) return;
        this.items.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize(stack)) stack.setCount(getMaxStackSize(stack));
        sync();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        return switch (slot) {
            case SLOT_ROCKET -> stack.getItem() instanceof CustomRocketItem && RideableRocketData.read(stack) != null;
            case SLOT_DRIVE -> VotvDriveItem.isDrive(stack);
            case SLOT_BATTERY -> stack.getItem() instanceof BatteryPackItem;
            case SLOT_FUEL_IN -> stack.is(HbmItems.ROCKET_FUEL.get()) || canDrainIntoAnyTank(stack);
            case SLOT_FUEL_OUT -> false;
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[] {SLOT_ROCKET, SLOT_DRIVE, SLOT_BATTERY, SLOT_FUEL_IN};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        // TileEntityMachineBase's inherited old rule: declared accessible
        // slots are fill-only; automation may never pull the vehicle back out.
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.reinhardtshbm.launch_pad_rocket");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new RocketLaunchPadMenu(id, inventory, this, this.menuData);
    }

    @Override
    public boolean stillValid(Player player) {
        return MachineDummyMenuAccess.stillValid(this, player);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 0.5D,
                        pos.getZ() + 0.5D, stack.copy()));
                this.items.set(slot, ItemStack.EMPTY);
            }
        }
        for (HbmFluidTank tank : this.tanks) tank.clear();
    }

    /** Exact dynamic 1.7.10 tower teardown, including the temporary top platform. */
    public void clearDynamicTower() {
        if (this.level == null || this.level.isClientSide) return;
        Direction facing = facing();
        for (int y = 3; y <= this.towerHeight + 2; y++) {
            clearTowerLayer(facing, y);
        }
        this.towerHeight = 0;
    }

    private boolean updateRocketTanks() {
        RideableRocketData rocket = rocketData();
        if (rocket == null) return false;
        boolean storedFuel = RideableRocketData.hasFuel(this.items.get(SLOT_ROCKET));
        if (storedFuel) RideableRocketData.setFuel(this.items.get(SLOT_ROCKET), false);

        Map<String, Integer> needed = new java.util.LinkedHashMap<>(rocket.fluidFillRequirements());
        List<HbmFluidTank> kept = new ArrayList<>();
        for (HbmFluidTank current : this.tanks) {
            String name = current.type().name();
            Integer capacity = needed.remove(name);
            if (capacity != null) {
                HbmFluidTank retained = new HbmFluidTank(current.type(), capacity);
                retained.setAmount(storedFuel ? capacity : Math.min(current.amount(), capacity));
                kept.add(retained);
            }
        }
        for (Map.Entry<String, Integer> entry : needed.entrySet()) {
            HbmFluidDefinition fluid = HbmFluids.byName(entry.getKey()).orElse(HbmFluids.none());
            if (!fluid.isNone()) kept.add(new HbmFluidTank(fluid, entry.getValue()));
        }
        if (storedFuel) for (HbmFluidTank tank : kept) tank.setAmount(tank.capacity());
        kept.sort(Comparator.comparingInt((HbmFluidTank tank) -> tank.type().oldId()).reversed());
        while (kept.size() < TANK_COUNT) kept.add(new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY));

        int newSolidFuelMax = rocket.solidFuelRequirement();
        int newSolidFuel = storedFuel ? newSolidFuelMax : Math.min(this.solidFuel, newSolidFuelMax);
        boolean changed = storedFuel || newSolidFuel != this.solidFuel || newSolidFuelMax != this.solidFuelMax;
        for (int index = 0; index < TANK_COUNT; index++) {
            HbmFluidTank oldTank = this.tanks[index];
            HbmFluidTank newTank = kept.get(index);
            changed |= oldTank.type() != newTank.type()
                    || oldTank.capacity() != newTank.capacity()
                    || oldTank.amount() != newTank.amount();
            this.tanks[index] = newTank;
        }
        this.solidFuelMax = newSolidFuelMax;
        this.solidFuel = newSolidFuel;
        return changed;
    }

    private boolean loadFuelContainer() {
        ItemStack input = this.items.get(SLOT_FUEL_IN);
        if (input.isEmpty()) return false;
        if (input.is(HbmItems.ROCKET_FUEL.get()) && this.solidFuel < this.solidFuelMax) {
            input.shrink(1);
            this.solidFuel = Math.min(this.solidFuelMax, this.solidFuel + 250);
            if (input.isEmpty()) this.items.set(SLOT_FUEL_IN, ItemStack.EMPTY);
            return true;
        }
        for (HbmFluidTank tank : this.tanks) {
            if (tank.type().isNone()) continue;
            boolean moved = HbmFluidContainerTransfer.drainIntoTank(input, tank,
                    fluid -> fluid == tank.type(),
                    output -> canPlaceOutput(output), this::placeOutput);
            if (moved) {
                if (input.isEmpty()) this.items.set(SLOT_FUEL_IN, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private boolean updateTower() {
        RideableRocketData rocket = rocketData();
        if (rocket == null) {
            if (this.towerHeight != 0) {
                clearDynamicTower();
                return true;
            }
            return false;
        }
        int newHeight = (int) Math.floor(rocket.height() - RideableRocketData.partHeight(rocket.capsule()) + 1.0D);
        if (newHeight <= 8) newHeight = 0;
        if (newHeight == this.towerHeight) return false;
        this.canSeeSky = padUnobstructed();
        if (!this.canSeeSky) {
            this.towerHeight = newHeight;
            return true;
        }
        Direction facing = facing();
        if (this.towerHeight >= 8) clearTowerLayer(facing, this.towerHeight + 2);
        if (newHeight > this.towerHeight) {
            for (int y = this.towerHeight + 3; y < newHeight + 3; y++) placeTowerLayer(facing, y, false);
        } else {
            for (int y = this.towerHeight + 3; y >= newHeight + 3; y--) clearTowerLayer(facing, y);
        }
        if (newHeight >= 8) placeTowerLayer(facing, newHeight + 2, true);
        this.towerHeight = newHeight;
        return true;
    }

    private boolean padUnobstructed() {
        // Literal TileEntityLaunchPadRocket#isPadObstructed: it tests the
        // controller's single y+2 column, not the entire moving tower.
        return this.level != null && this.level.canSeeSky(this.worldPosition.above(2));
    }

    private void placeTowerLayer(Direction facing, int y, boolean platform) {
        for (BlockPos authored : platform ? PLATFORM : TOWER_COLUMNS) {
            BlockPos pos = this.worldPosition.offset(RocketLaunchPadBlock.mapAuthoredOffset(facing, authored.offset(0, y, 0)));
            this.level.setBlock(pos, HbmBlocks.LAUNCH_PAD_ROCKET_TOWER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void clearTowerLayer(Direction facing, int y) {
        for (BlockPos authored : TOWER_COLUMNS) clearTowerPart(facing, authored.offset(0, y, 0));
        for (BlockPos authored : PLATFORM) clearTowerPart(facing, authored.offset(0, y, 0));
    }

    private void clearTowerPart(Direction facing, BlockPos authored) {
        BlockPos pos = this.worldPosition.offset(RocketLaunchPadBlock.mapAuthoredOffset(facing, authored));
        if (this.level.getBlockState(pos).is(HbmBlocks.LAUNCH_PAD_ROCKET_TOWER.get())) {
            this.level.removeBlock(pos, false);
        }
    }

    private boolean tanksFull() {
        for (HbmFluidTank tank : this.tanks) {
            if (!tank.type().isNone() && tank.amount() < tank.capacity()) return false;
        }
        return this.solidFuel >= this.solidFuelMax;
    }

    private boolean canReachDestination() {
        if (!(this.level instanceof ServerLevel serverLevel) || !VotvDriveItem.processed(this.items.get(SLOT_DRIVE))) return false;
        RideableRocketData rocket = rocketData();
        if (rocket == null) return false;
        boolean stationCore = isStationCore(rocket.capsule());
        VotvDriveItem.Destination destination = VotvDriveItem.destination(this.items.get(SLOT_DRIVE));
        if (destination.body() == OrbitalStationSavedData.CelestialBodyId.ORBIT
                && !isCapsule(rocket.capsule()) && !stationCore) return false;
        VotvDriveItem.Target to = VotvDriveItem.target(this.items.get(SLOT_DRIVE), serverLevel);
        if (!to.valid() && !stationCore) return false;
        if (to.valid() && stationCore) return false;
        OrbitalStationSavedData.CelestialBodyId fromBody = LegacySolarSystem.forLevel(serverLevel)
                .map(profile -> OrbitalStationSavedData.CelestialBodyId.fromSerializedName(profile.name()))
                .orElse(OrbitalStationSavedData.CelestialBodyId.KERBIN);
        boolean fromOrbit = CelestialDimensionEnvironment.forLevel(serverLevel)
                .map(environment -> environment == CelestialDimensionEnvironment.ORBIT).orElse(false);
        if (isPod(rocket.capsule())) return fromBody == to.body() && (fromOrbit || to.inOrbit());
        if (rocket.stages().isEmpty()) return fromBody == to.body() && fromOrbit && !to.inOrbit();
        int needed = LegacyRocketFlightMath.fuelCost(fromBody, to.body(), rocket.launchMass(),
                rocket.thrustNewtons(), rocket.specificImpulseSeconds(), fromOrbit, to.inOrbit());
        return rocket.fuelCapacity(0) >= needed;
    }

    @Nullable
    private RideableRocketData rocketData() {
        return RideableRocketData.read(this.items.get(SLOT_ROCKET));
    }

    private boolean canDrainIntoAnyTank(ItemStack stack) {
        for (HbmFluidTank tank : this.tanks) {
            if (HbmFluidContainerTransfer.canInsertIntoInputSlot(stack, tank,
                    fluid -> fluid == tank.type(), this::canPlaceOutput)) return true;
        }
        return false;
    }

    private boolean canPlaceOutput(ItemStack stack) {
        ItemStack output = this.items.get(SLOT_FUEL_OUT);
        return output.isEmpty() || ItemStack.isSameItemSameComponents(output, stack)
                && output.getCount() + stack.getCount() <= output.getMaxStackSize();
    }

    private void placeOutput(ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack output = this.items.get(SLOT_FUEL_OUT);
        if (output.isEmpty()) this.items.set(SLOT_FUEL_OUT, stack.copy());
        else output.grow(stack.getCount());
    }

    private Direction facing() {
        return getBlockState().hasProperty(LargeMachineBlock.FACING)
                ? getBlockState().getValue(LargeMachineBlock.FACING) : Direction.EAST;
    }

    private List<BlockPos> servicePortHosts() {
        ensureServicePortCache();
        return this.servicePortHosts;
    }

    private void ensureServicePortCache() {
        Direction facing = facing();
        if (this.worldPosition.equals(this.servicePortCacheOrigin) && facing == this.servicePortCacheFacing) return;
        ArrayList<CapabilityPort> ports = new ArrayList<>(AUTHORED_PORTS.size());
        LinkedHashSet<BlockPos> hosts = new LinkedHashSet<>();
        LinkedHashSet<BlockPos> connectors = new LinkedHashSet<>();
        for (AuthoredPort authored : AUTHORED_PORTS) {
            BlockPos host = this.worldPosition.offset(RocketLaunchPadBlock.mapAuthoredOffset(facing, authored.offset())).immutable();
            Direction face = mapAuthoredFace(facing, authored.face());
            ports.add(new CapabilityPort(host, host.relative(face).immutable(), face));
            hosts.add(host);
            connectors.add(host.relative(face).immutable());
        }
        this.servicePortCacheOrigin = this.worldPosition.immutable();
        this.servicePortCacheFacing = facing;
        this.servicePorts = List.copyOf(ports);
        this.servicePortHosts = List.copyOf(hosts);
        this.powerConnectorPositions = List.copyOf(connectors);
    }

    /** Literal {@code getPorts}: twelve three-high interfaces plus the single offset interface. */
    private static List<AuthoredPort> authoredPorts() {
        ArrayList<AuthoredPort> ports = new ArrayList<>(13);
        for (int lateral = 1; lateral < 5; lateral++) {
            for (int height = 0; height < 3; height++) {
                // Match LaunchPadRocket#getPorts and its fillSpace proxy cells:
                // EAST's UP rotation is SOUTH, so subtracting it yields -Z.
                ports.add(new AuthoredPort(new BlockPos(-7, height, -lateral), Direction.WEST));
            }
        }
        ports.add(new AuthoredPort(new BlockPos(-7, 0, 3), Direction.WEST));
        return List.copyOf(ports);
    }

    private static Direction mapAuthoredFace(Direction facing, Direction authoredFace) {
        return switch (facing) {
            case EAST -> authoredFace;
            case WEST -> authoredFace.getOpposite();
            case SOUTH -> switch (authoredFace) {
                case EAST -> Direction.SOUTH; case WEST -> Direction.NORTH;
                case NORTH -> Direction.EAST; case SOUTH -> Direction.WEST;
                case UP, DOWN -> authoredFace;
            };
            case NORTH -> switch (authoredFace) {
                case EAST -> Direction.NORTH; case WEST -> Direction.SOUTH;
                case NORTH -> Direction.WEST; case SOUTH -> Direction.EAST;
                case UP, DOWN -> authoredFace;
            };
            case UP, DOWN -> throw new IllegalStateException("Rocket launch pad requires horizontal facing");
        };
    }

    private static boolean isStationCore(ItemStack stack) { return MissilePartItem.id(stack).equals("rp_sc_20"); }
    private static boolean isPod(ItemStack stack) { return MissilePartItem.id(stack).equals("rp_pod_20"); }
    private static boolean isCapsule(ItemStack stack) {
        String id = MissilePartItem.id(stack);
        return id.equals("rp_c_20") || id.equals("rp_pod_20");
    }
    private static boolean validSlot(int slot) { return slot >= 0 && slot < SLOT_COUNT; }

    private void sync() {
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.invalidateCapabilities(this.worldPosition);
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int index = 0; index < SLOT_COUNT; index++) tag.put("Slot" + index, this.items.get(index).saveOptional(registries));
        tag.putLong("power", this.power);
        tag.putInt("solid", this.solidFuel);
        tag.putInt("maxSolid", this.solidFuelMax);
        tag.putInt("height", this.towerHeight);
        tag.putBoolean("sky", this.canSeeSky);
        for (int index = 0; index < TANK_COUNT; index++) tag.put("t" + index, this.tanks[index].save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int index = 0; index < SLOT_COUNT; index++) this.items.set(index, ItemStack.parseOptional(registries, tag.getCompound("Slot" + index)));
        this.power = Math.max(0L, Math.min(MAX_POWER, tag.getLong("power")));
        this.solidFuel = Math.max(0, tag.getInt("solid"));
        this.solidFuelMax = Math.max(0, tag.getInt("maxSolid"));
        this.towerHeight = Math.max(0, tag.getInt("height"));
        this.canSeeSky = !tag.contains("sky") || tag.getBoolean("sky");
        for (int index = 0; index < TANK_COUNT; index++) this.tanks[index].load(tag.getCompound("t" + index));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private final class RocketFuelHandler implements IFluidHandler {
        @Override public int getTanks() { return TANK_COUNT; }
        @Override public FluidStack getFluidInTank(int tank) { return RocketLaunchPadBlockEntity.this.tank(tank).getFluidInTank(0); }
        @Override public int getTankCapacity(int tank) { return RocketLaunchPadBlockEntity.this.tank(tank).capacity(); }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return tank >= 0 && tank < TANK_COUNT && HbmFluids.fromNeoFluid(stack.getFluid())
                    .map(fluid -> fluid == RocketLaunchPadBlockEntity.this.tanks[tank].type()).orElse(false);
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            for (HbmFluidTank tank : RocketLaunchPadBlockEntity.this.tanks) {
                if (tank.type() == fluid) return tank.fill(fluid, resource.getAmount(), action.simulate());
            }
            return 0;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    }

    private record AuthoredPort(BlockPos offset, Direction face) { }
    private record CapabilityPort(BlockPos host, BlockPos connector, Direction face) { }
}

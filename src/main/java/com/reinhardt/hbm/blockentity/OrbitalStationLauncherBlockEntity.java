package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.entity.RideableRocketEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.CustomRocketItem;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.item.VotvDriveItem;
import com.reinhardt.hbm.menu.OrbitalStationLauncherMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.util.HbmFluidContainerTransfer;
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
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Literal modern counterpart of {@code TileEntityOrbitalStationLauncher}.
 * It is intentionally independent from the planetary launch pad: the source
 * station launcher has no electrical buffer, consumes no power, owns twenty-
 * nine fixed inventory slots, and launches an already docked craft from the
 * orbit dimension.
 */
public final class OrbitalStationLauncherBlockEntity extends BlockEntity
        implements WorldlyContainer, MenuProvider {
    public static final int SLOT_DRIVE = 0;
    public static final int SLOT_FUEL_IN = 1;
    public static final int SLOT_FUEL_OUT = 2;
    public static final int SLOT_CAPSULE = 3;
    public static final int STAGE_FIRST = 4;
    public static final int STAGE_COUNT = RideableRocketData.MAX_STAGES * 3;
    public static final int STAGE_DRIVE_FIRST = STAGE_FIRST + STAGE_COUNT;
    public static final int SLOT_COUNT = STAGE_DRIVE_FIRST + RideableRocketData.MAX_STAGES * 2;
    public static final int TANK_COUNT = RideableRocketData.MAX_STAGES * 2;
    public static final int TANK_CAPACITY = 64_000;
    public static final int DATA_COUNT = 3 + TANK_COUNT * 3;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final HbmFluidTank[] tanks = new HbmFluidTank[TANK_COUNT];
    private final RocketFuelHandler fluids = new RocketFuelHandler();
    @Nullable private UUID dockedRocket;
    /** The source synced a separate hasDocked boolean because clients cannot resolve entity UUIDs. */
    private boolean clientHasDockedRocket;
    private int solidFuel;
    private int solidFuelMax;
    private float armRotation;
    private float previousArmRotation;

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) return solidFuel;
            if (index == 1) return solidFuelMax;
            if (index == 2) return hasDockedRocket() ? 1 : 0;
            int tank = (index - 3) / 3;
            int field = (index - 3) % 3;
            if (tank < 0 || tank >= TANK_COUNT) return 0;
            return switch (field) {
                case 0 -> tanks[tank].amount();
                case 1 -> tanks[tank].capacity();
                case 2 -> tanks[tank].type().oldId();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) solidFuel = Math.max(0, value);
            else if (index == 1) solidFuelMax = Math.max(0, value);
            else if (index >= 3) {
                int tank = (index - 3) / 3;
                int field = (index - 3) % 3;
                if (tank >= 0 && tank < TANK_COUNT) {
                    if (field == 0) tanks[tank].setAmount(value);
                    else if (field == 2) tanks[tank].setType(HbmFluids.byOldId(value).orElse(HbmFluids.none()));
                }
            }
        }

        @Override public int getCount() { return DATA_COUNT; }
    };

    public OrbitalStationLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ORBITAL_STATION_LAUNCHER.get(), pos, state);
        for (int index = 0; index < TANK_COUNT; index++) tanks[index] = new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, OrbitalStationLauncherBlockEntity launcher) {
        if (level.isClientSide) {
            launcher.previousArmRotation = launcher.armRotation;
            launcher.armRotation = launcher.hasDockedRocket() ? Math.min(90.0F, launcher.armRotation + 2.25F)
                    : Math.max(0.0F, launcher.armRotation - 2.25F);
            return;
        }
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) return;
        boolean changed = launcher.compactStages();
        changed |= launcher.updateTanks();
        changed |= launcher.loadFuelContainer();
        boolean wasDocked = launcher.dockedRocket != null;
        RideableRocketEntity rocket = launcher.dockedRocket();
        if (rocket == null) launcher.dockedRocket = null;
        else if (rocket.state() == RideableRocketEntity.State.UNDOCKING || rocket.isRemoved()) launcher.dockedRocket = null;
        changed |= wasDocked != (launcher.dockedRocket != null);
        if (changed) launcher.sync();
    }

    public ContainerData menuData() { return menuData; }
    public HbmFluidTank tank(int index) { return index >= 0 && index < TANK_COUNT ? tanks[index] : new HbmFluidTank(0); }
    public int solidFuel() { return solidFuel; }
    public int solidFuelMax() { return solidFuelMax; }
    public float armRotation(float partialTick) { return previousArmRotation + (armRotation - previousArmRotation) * partialTick; }

    /** Rebuilds the source RocketStruct from capsule and contiguous stage triples. */
    @Nullable
    public RideableRocketData rocketData() {
        ItemStack capsule = items.get(SLOT_CAPSULE);
        if (capsule.isEmpty()) return null;
        RideableRocketData rocket = new RideableRocketData(capsule);
        for (int stage = 0; stage < RideableRocketData.MAX_STAGES; stage++) {
            int first = STAGE_FIRST + stage * 3;
            ItemStack fuselage = items.get(first);
            ItemStack fins = items.get(first + 1);
            ItemStack thruster = items.get(first + 2);
            if (fuselage.isEmpty() && fins.isEmpty() && thruster.isEmpty()) break;
            rocket = rocket.addStage(fuselage, fins, thruster, fuselage.getCount(), thruster.getCount());
        }
        return rocket;
    }

    public boolean canLaunch() {
        RideableRocketData rocket = rocketData();
        if (rocket == null || !rocket.validate() || !VotvDriveItem.isDrive(items.get(SLOT_DRIVE))
                || !VotvDriveItem.processed(items.get(SLOT_DRIVE)) || !tanksFull()) return false;
        if (!(level instanceof ServerLevel serverLevel)) return false;
        VotvDriveItem.Target target = VotvDriveItem.target(items.get(SLOT_DRIVE), serverLevel);
        if (target.body() == null) return false;
        boolean stationCore = MissilePartItem.id(rocket.capsule()).equals("rp_sc_20");
        if (target.body() == OrbitalStationSavedData.CelestialBodyId.ORBIT
                && !MissilePartItem.id(rocket.capsule()).equals("rp_c_20") && !stationCore) return false;
        if (!target.valid() && !stationCore) return false;
        if (target.valid() && stationCore) return false;
        int needed = com.reinhardt.hbm.worldgen.dimension.LegacyRocketFlightMath.fuelCost(
                OrbitalStationSavedData.CelestialBodyId.ORBIT, target.body(), rocket.launchMass(),
                rocket.thrustNewtons(), rocket.specificImpulseSeconds(), true, target.inOrbit());
        return rocket.fuelCapacity(0) >= needed;
    }

    /** Exact source launch clearing: tank fill, drive, capsule, parts and stage drives are consumed; fuel IO remains. */
    public boolean launch(@Nullable Player player) {
        if (!(level instanceof ServerLevel serverLevel) || hasDockedRocket() || !canLaunch()) return false;
        RideableRocketData rocketData = rocketData();
        if (rocketData == null) return false;
        ItemStack vehicle = CustomRocketItem.build(rocketData, true);
        RideableRocketEntity rocket = new RideableRocketEntity(serverLevel, Vec3.atBottomCenterOf(worldPosition.above()),
                vehicle, items.get(SLOT_DRIVE), player);
        rocket.setPos(rocket.getX(), rocket.getY() - rocketData.height(), rocket.getZ());
        if (!serverLevel.addFreshEntity(rocket)) return false;
        dockedRocket = rocket.getUUID();
        for (int index = 0; index < TANK_COUNT; index++) tanks[index] = new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY);
        solidFuel = solidFuelMax = 0;
        items.set(SLOT_DRIVE, ItemStack.EMPTY);
        for (int index = SLOT_CAPSULE; index < SLOT_COUNT; index++) items.set(index, ItemStack.EMPTY);
        sync();
        return true;
    }

    public boolean enterCapsule(Player player) {
        RideableRocketEntity rocket = dockedRocket();
        if (rocket == null || !rocket.getPassengers().isEmpty()) return false;
        return player.startRiding(rocket, true);
    }

    public boolean hasDockedRocket() {
        return level != null && level.isClientSide ? clientHasDockedRocket : dockedRocket() != null;
    }

    @Nullable
    private RideableRocketEntity dockedRocket() {
        if (!(level instanceof ServerLevel serverLevel) || dockedRocket == null) return null;
        return serverLevel.getEntity(dockedRocket) instanceof RideableRocketEntity rocket && !rocket.isRemoved() ? rocket : null;
    }

    public IFluidHandler fluidHandler(@Nullable Direction side) { return fluids; }

    /** Literal twelve y+1 outer-ring fluid ports from getPorts() in the source TE. */
    public boolean isFluidPort(BlockPos queriedPos, @Nullable Direction side) {
        int dx = queriedPos.getX() - worldPosition.getX();
        int dy = queriedPos.getY() - worldPosition.getY();
        int dz = queriedPos.getZ() - worldPosition.getZ();
        if (dy != 1) return false;
        return (dz == 2 && dx >= -1 && dx <= 1 && (side == null || side == Direction.NORTH))
                || (dz == -2 && dx >= -1 && dx <= 1 && (side == null || side == Direction.SOUTH))
                || (dx == 2 && dz >= -1 && dz <= 1 && (side == null || side == Direction.EAST))
                || (dx == -2 && dz >= -1 && dz <= 1 && (side == null || side == Direction.WEST));
    }

    private boolean compactStages() {
        boolean changed = false;
        for (int first = STAGE_FIRST; first < STAGE_FIRST + STAGE_COUNT; first += 3) {
            boolean empty = items.get(first).isEmpty() && items.get(first + 1).isEmpty() && items.get(first + 2).isEmpty();
            if (!empty) continue;
            int next = first + 3;
            if (next >= STAGE_FIRST + STAGE_COUNT
                    || (items.get(next).isEmpty() && items.get(next + 1).isEmpty() && items.get(next + 2).isEmpty())) break;
            for (int index = 0; index < 3; index++) {
                items.set(first + index, items.get(next + index));
                items.set(next + index, ItemStack.EMPTY);
            }
            changed = true;
        }
        return changed;
    }

    private boolean updateTanks() {
        RideableRocketData rocket = rocketData();
        if (rocket == null || !rocket.validate()) return false;
        Map<String, Integer> needed = new java.util.LinkedHashMap<>(rocket.fluidFillRequirements());
        List<HbmFluidTank> rebuilt = new ArrayList<>();
        for (HbmFluidTank current : tanks) {
            Integer capacity = needed.remove(current.type().name());
            if (capacity != null) {
                HbmFluidTank retained = new HbmFluidTank(current.type(), capacity);
                retained.setAmount(Math.min(current.amount(), capacity));
                rebuilt.add(retained);
            }
        }
        for (Map.Entry<String, Integer> entry : needed.entrySet()) {
            HbmFluidDefinition fluid = HbmFluids.byName(entry.getKey()).orElse(HbmFluids.none());
            if (!fluid.isNone()) rebuilt.add(new HbmFluidTank(fluid, entry.getValue()));
        }
        rebuilt.sort(Comparator.comparingInt((HbmFluidTank tank) -> tank.type().oldId()).reversed());
        while (rebuilt.size() < TANK_COUNT) rebuilt.add(new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY));
        boolean changed = solidFuel != Math.min(solidFuel, rocket.solidFuelRequirement())
                || solidFuelMax != rocket.solidFuelRequirement();
        solidFuel = Math.min(solidFuel, rocket.solidFuelRequirement());
        solidFuelMax = rocket.solidFuelRequirement();
        for (int index = 0; index < TANK_COUNT; index++) {
            HbmFluidTank old = tanks[index];
            HbmFluidTank next = rebuilt.get(index);
            changed |= old.type() != next.type() || old.amount() != next.amount() || old.capacity() != next.capacity();
            tanks[index] = next;
        }
        return changed;
    }

    private boolean loadFuelContainer() {
        ItemStack input = items.get(SLOT_FUEL_IN);
        if (input.isEmpty()) return false;
        if (input.is(HbmItems.ROCKET_FUEL.get()) && solidFuel < solidFuelMax) {
            input.shrink(1);
            solidFuel = Math.min(solidFuelMax, solidFuel + 250);
            if (input.isEmpty()) items.set(SLOT_FUEL_IN, ItemStack.EMPTY);
            return true;
        }
        for (HbmFluidTank tank : tanks) {
            if (tank.type().isNone()) continue;
            if (HbmFluidContainerTransfer.drainIntoTank(input, tank, fluid -> fluid == tank.type(),
                    this::canPlaceOutput, this::placeOutput)) {
                if (input.isEmpty()) items.set(SLOT_FUEL_IN, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private boolean tanksFull() {
        for (HbmFluidTank tank : tanks) if (!tank.type().isNone() && tank.amount() < tank.capacity()) return false;
        return solidFuel >= solidFuelMax;
    }

    private boolean canPlaceOutput(ItemStack output) {
        ItemStack current = items.get(SLOT_FUEL_OUT);
        return current.isEmpty() || (ItemStack.isSameItemSameComponents(current, output)
                && current.getCount() + output.getCount() <= Math.min(8, current.getMaxStackSize()));
    }

    private void placeOutput(ItemStack output) {
        ItemStack current = items.get(SLOT_FUEL_OUT);
        if (current.isEmpty()) items.set(SLOT_FUEL_OUT, output.copy());
        else current.grow(output.getCount());
    }

    @Override public int getContainerSize() { return SLOT_COUNT; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return validSlot(slot) ? items.get(slot) : ItemStack.EMPTY; }
    @Override public ItemStack removeItem(int slot, int amount) { ItemStack result = validSlot(slot) ? ContainerHelper.removeItem(items, slot, amount) : ItemStack.EMPTY; if (!result.isEmpty()) sync(); return result; }
    @Override public ItemStack removeItemNoUpdate(int slot) { return validSlot(slot) ? ContainerHelper.takeItem(items, slot) : ItemStack.EMPTY; }
    @Override public void setItem(int slot, ItemStack stack) {
        if (!validSlot(slot)) return;
        items.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        if (!items.get(slot).isEmpty()) items.get(slot).setCount(Math.min(8, items.get(slot).getCount()));
        sync();
    }
    @Override public boolean stillValid(Player player) { return player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64.0D; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (slot == SLOT_DRIVE) return VotvDriveItem.isDrive(stack);
        if (slot == SLOT_FUEL_IN) return stack.is(HbmItems.ROCKET_FUEL.get()) || canDrainIntoAnyTank(stack);
        if (slot == SLOT_FUEL_OUT) return false;
        if (slot == SLOT_CAPSULE) return RideableRocketData.isPayload(stack);
        if (slot >= STAGE_FIRST && slot < STAGE_FIRST + STAGE_COUNT) {
            MissilePartItem.Definition definition = MissilePartItem.definition(stack);
            return definition != null && definition.type() == switch ((slot - STAGE_FIRST) % 3) {
                case 0 -> MissilePartItem.Type.FUSELAGE;
                case 1 -> MissilePartItem.Type.FINS;
                default -> MissilePartItem.Type.THRUSTER;
            };
        }
        return slot >= STAGE_DRIVE_FIRST && VotvDriveItem.isDrive(stack);
    }
    @Override public void clearContent() { items.clear(); sync(); }
    @Override public int[] getSlotsForFace(Direction side) { return java.util.stream.IntStream.range(0, SLOT_COUNT).toArray(); }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return canPlaceItem(slot, stack); }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }
    @Override public Component getDisplayName() { return Component.translatable("container.reinhardtshbm.orbital_station_launcher"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new OrbitalStationLauncherMenu(id, inventory, this, menuData); }

    private boolean canDrainIntoAnyTank(ItemStack stack) {
        for (HbmFluidTank tank : tanks) {
            if (HbmFluidContainerTransfer.canInsertIntoInputSlot(
                    stack, tank, fluid -> fluid == tank.type(), output -> true)) return true;
        }
        return false;
    }
    private boolean validSlot(int slot) { return slot >= 0 && slot < SLOT_COUNT; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("solidFuel", solidFuel);
        tag.putInt("solidFuelMax", solidFuelMax);
        tag.putFloat("armRotation", armRotation);
        tag.putFloat("previousArmRotation", previousArmRotation);
        if (dockedRocket != null) tag.putUUID("dockedRocket", dockedRocket);
        tag.putBoolean("hasDockedRocket", dockedRocket != null);
        for (int index = 0; index < TANK_COUNT; index++) tag.put("tank" + index, tanks[index].save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        solidFuel = tag.getInt("solidFuel");
        solidFuelMax = tag.getInt("solidFuelMax");
        armRotation = tag.getFloat("armRotation");
        previousArmRotation = tag.getFloat("previousArmRotation");
        dockedRocket = tag.hasUUID("dockedRocket") ? tag.getUUID("dockedRocket") : null;
        clientHasDockedRocket = tag.getBoolean("hasDockedRocket");
        for (int index = 0; index < TANK_COUNT; index++) if (tag.contains("tank" + index)) tanks[index].load(tag.getCompound("tank" + index));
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

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private final class RocketFuelHandler implements IFluidHandler {
        @Override public int getTanks() { return TANK_COUNT; }
        @Override public FluidStack getFluidInTank(int tank) { return tank >= 0 && tank < TANK_COUNT ? tanks[tank].getFluidInTank(0) : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank >= 0 && tank < TANK_COUNT ? tanks[tank].capacity() : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank >= 0 && tank < TANK_COUNT && tanks[tank].isFluidValid(0, stack); }
        @Override public int fill(FluidStack stack, FluidAction action) {
            for (HbmFluidTank tank : tanks) {
                int filled = tank.fill(stack, action);
                if (filled > 0) { if (action.execute()) sync(); return filled; }
            }
            return 0;
        }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    }
}

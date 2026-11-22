package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.TransporterRocketBlock;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.menu.TransporterRocketMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import com.reinhardt.hbm.worldgen.dimension.LegacyRocketFlightMath;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData.CelestialBodyId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Strict port of {@code TileEntityTransporterRocket}.
 *
 * <p>It deliberately has no power cost.  The original cargo platform was
 * driven entirely by its two propellant tanks and by the paired platform's
 * single virtual rocket state.</p>
 */
public final class TransporterRocketBlockEntity extends BlockEntity
        implements MachineInventory, WorldlyContainer, MenuProvider {
    public static final int INPUT_SLOT_COUNT = 8;
    public static final int OUTPUT_SLOT_START = 8;
    public static final int OUTPUT_SLOT_COUNT = 8;
    public static final int IDENTIFIER_SLOT_START = 16;
    public static final int FUEL_IDENTIFIER_SLOT_START = 20;
    public static final int SLOT_COUNT = 22;
    public static final int NORMAL_TANK_COUNT = 8;
    public static final int TANK_COUNT = 10;
    public static final int NORMAL_TANK_CAPACITY = 128_000;
    public static final int FUEL_TANK_CAPACITY = 64_000;
    public static final int DATA_COUNT = 3 + TANK_COUNT * 3;

    private static final int[] AUTOMATION_SLOTS = range(0, 16);
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final HbmFluidTank[] tanks = new HbmFluidTank[TANK_COUNT];
    private final IFluidHandler standardFluidHandler = new StandardFluidHandler();
    private final IFluidHandler fuelFluidHandler = new FuelFluidHandler();
    private final ContainerData menuData = new Data();
    private boolean hasRocket = true;
    private int launchTicks;
    private int threshold;
    private String transporterName = "Transporter";
    @Nullable private TransporterLocation linkedLocation;
    @Nullable private TransporterRocketBlockEntity linkedTransporter;

    public TransporterRocketBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.TRANSPORTER_ROCKET.get(), pos, state);
        for (int index = 0; index < NORMAL_TANK_COUNT; index++) {
            tanks[index] = new HbmFluidTank(NORMAL_TANK_CAPACITY);
        }
        tanks[8] = new HbmFluidTank(hydrogen(), FUEL_TANK_CAPACITY);
        tanks[9] = new HbmFluidTank(oxygen(), FUEL_TANK_CAPACITY);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TransporterRocketBlockEntity transporter) {
        if (level.isClientSide) {
            transporter.tickClient();
        } else {
            transporter.tickServer((ServerLevel) level);
        }
    }

    public ContainerData menuData() {
        return menuData;
    }

    public HbmFluidTank tank(int index) {
        return index >= 0 && index < TANK_COUNT ? tanks[index] : new HbmFluidTank(0);
    }

    public String transporterName() {
        return transporterName;
    }

    public int thresholdExponent() {
        return threshold;
    }

    public int threshold() {
        return threshold == 0 ? 0 : 1 << (threshold - 1);
    }

    public boolean hasRocket() {
        return hasRocket;
    }

    public int launchTicks() {
        return launchTicks;
    }

    @Nullable
    public TransporterLocation linkedLocation() {
        return linkedLocation;
    }

    /**
     * The linker may only clear the exact reciprocal target selected by the
     * player.  Keeping that check here, next to the actual link state, avoids
     * making a client-side list selection an authority over a different pad.
     */
    public boolean isLinkedTo(TransporterLocation location) {
        return linkedLocation != null && linkedLocation.dimension().equals(location.dimension())
                && linkedLocation.pos().equals(location.pos());
    }

    public void setTransporterName(String name) {
        String sanitized = name == null ? "" : name.strip();
        transporterName = sanitized.isEmpty() ? "Transporter" : sanitized.substring(0, Math.min(64, sanitized.length()));
        markAndSync();
    }

    public void setThresholdExponent(int exponent) {
        threshold = Math.clamp(exponent, 0, 10);
        markAndSync();
    }

    public boolean canLink(ServerLevel sourceLevel, TransporterLocation target) {
        if (!sourceLevel.getServer().levelKeys().contains(target.dimension())) {
            return false;
        }
        ServerLevel targetLevel = sourceLevel.getServer().getLevel(target.dimension());
        return targetLevel != null && targetLevel.getBlockEntity(target.pos()) instanceof TransporterRocketBlockEntity;
    }

    /**
     * The old linker only succeeded for a currently loaded destination.  Both
     * platforms own persistent controller chunk tickets, so this does not
     * weaken normal cross-dimensional operation.
     */
    public boolean linkTo(ServerLevel sourceLevel, TransporterLocation target) {
        if (!canLink(sourceLevel, target) || target.matches(sourceLevel, worldPosition)) {
            return false;
        }
        ServerLevel targetLevel = Objects.requireNonNull(sourceLevel.getServer().getLevel(target.dimension()));
        if (!(targetLevel.getBlockEntity(target.pos()) instanceof TransporterRocketBlockEntity destination)) {
            return false;
        }
        unlinkTransporter();
        destination.unlinkTransporter();
        this.linkedLocation = target;
        this.linkedTransporter = destination;
        destination.linkedLocation = TransporterLocation.of(sourceLevel, worldPosition);
        destination.linkedTransporter = this;
        this.hasRocket = true;
        destination.hasRocket = false;
        this.markAndSync();
        destination.markAndSync();
        return true;
    }

    public void unlinkTransporter() {
        TransporterRocketBlockEntity remote = resolveLinkedTransporter();
        linkedTransporter = null;
        linkedLocation = null;
        if (remote != null && remote.linkedLocation != null
                && remote.linkedLocation.matches(level, worldPosition)) {
            remote.linkedTransporter = null;
            remote.linkedLocation = null;
            remote.markAndSync();
        }
        markAndSync();
    }

    public boolean isFluidPort(BlockPos queriedPos, @Nullable Direction side) {
        return fluidPorts().stream().anyMatch(port -> port.pos().equals(queriedPos)
                && (side == null || side == port.face()));
    }

    public boolean isFuelPort(BlockPos queriedPos, @Nullable Direction side) {
        return fuelPorts().stream().anyMatch(port -> port.pos().equals(queriedPos)
                && (side == null || side == port.face()));
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        if (isFluidPort(queriedPos, side)) return standardFluidHandler;
        if (isFuelPort(queriedPos, side)) return fuelFluidHandler;
        return null;
    }

    public static void invalidatePorts(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide || !state.hasProperty(LargeMachineBlock.FACING)) return;
        Direction facing = state.getValue(LargeMachineBlock.FACING);
        for (Port port : ports(pos, facing, false)) {
            level.invalidateCapabilities(port.pos());
            level.invalidateCapabilities(port.pos().relative(port.face()));
        }
        for (Port port : ports(pos, facing, true)) {
            level.invalidateCapabilities(port.pos());
            level.invalidateCapabilities(port.pos().relative(port.face()));
        }
    }

    public List<Port> fluidPorts() {
        return ports(worldPosition, facing(), false);
    }

    public List<Port> fuelPorts() {
        return ports(worldPosition, facing(), true);
    }

    private static List<Port> ports(BlockPos core, Direction facing, boolean fuel) {
        Direction rot = facing.getCounterClockWise();
        if (fuel) {
            return List.of(
                    new Port(core.relative(facing).relative(rot.getOpposite(), 2), rot.getOpposite()),
                    new Port(core.relative(facing.getOpposite()).relative(rot.getOpposite(), 2), rot.getOpposite())
            );
        }
        return List.of(
                new Port(core.relative(facing).relative(rot.getOpposite()), facing),
                new Port(core.relative(facing).relative(rot), facing),
                new Port(core.relative(facing.getOpposite()).relative(rot.getOpposite()), facing.getOpposite()),
                new Port(core.relative(facing.getOpposite()).relative(rot), facing.getOpposite()),
                new Port(core.relative(facing).relative(rot.getOpposite()), Direction.UP),
                new Port(core.relative(facing).relative(rot), Direction.UP),
                new Port(core.relative(facing.getOpposite()).relative(rot.getOpposite()), Direction.UP),
                new Port(core.relative(facing.getOpposite()).relative(rot), Direction.UP)
        );
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < SLOT_COUNT ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_COUNT || !canPlaceItem(slot, stack)) return;
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize(stack)) stack.setCount(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < INPUT_SLOT_COUNT) return true;
        return slot >= IDENTIFIER_SLOT_START && slot < SLOT_COUNT && stack.getItem() instanceof FluidIdentifierItem;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return AUTOMATION_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot >= 0 && slot < INPUT_SLOT_COUNT && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= OUTPUT_SLOT_START && slot < OUTPUT_SLOT_START + OUTPUT_SLOT_COUNT;
    }

    @Override
    public boolean stillValid(Player player) {
        return MachineDummyMenuAccess.stillValid(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.reinhardtshbm.transporter_rocket");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TransporterRocketMenu(containerId, inventory, this);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, pos.getX() + .5D, pos.getY() + .5D, pos.getZ() + .5D, stack.copy()));
            }
        }
        clearContent();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putString("name", transporterName);
        tag.putBoolean("rocket", hasRocket);
        tag.putInt("launchTicks", launchTicks);
        tag.putInt("threshold", threshold);
        if (linkedLocation != null) tag.put("linked", linkedLocation.save());
        for (int index = 0; index < tanks.length; index++) tag.put("tank" + index, tanks[index].save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        transporterName = tag.getString("name");
        if (transporterName.isBlank()) transporterName = "Transporter";
        hasRocket = tag.getBoolean("rocket");
        launchTicks = tag.contains("launchTicks") ? Math.clamp(tag.getInt("launchTicks"), -20, 100) : 0;
        threshold = Math.clamp(tag.getInt("threshold"), 0, 10);
        linkedTransporter = null;
        linkedLocation = tag.contains("linked") ? TransporterLocation.load(tag.getCompound("linked")) : null;
        for (int index = 0; index < tanks.length; index++) {
            tanks[index].load(tag.getCompound("tank" + index));
            tanks[index].setCapacity(index < NORMAL_TANK_COUNT ? NORMAL_TANK_CAPACITY : FUEL_TANK_CAPACITY);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void tickClient() {
        launchTicks = Math.clamp(launchTicks + (hasRocket ? -1 : 1), hasRocket ? -20 : 0, 100);
    }

    private void tickServer(ServerLevel serverLevel) {
        boolean changed = configureTankTypes();
        changed |= normalizeTankPairs(0, 4);
        changed |= normalizeTankPairs(4, 8);
        TransporterRocketBlockEntity remote = resolveLinkedTransporter();
        if (remote != null && hasRocket == remote.hasRocket) {
            hasRocket = !hasRocket;
            changed = true;
        }
        int previousLaunch = launchTicks;
        launchTicks = Math.clamp(launchTicks + (hasRocket ? -1 : 1), hasRocket ? -20 : 0, 100);
        changed |= previousLaunch != launchTicks;
        changed |= pullOneItem();
        changed |= pushOneItem();
        if (remote != null && canSend(remote)) {
            changed |= transferTo(remote);
        }
        if (changed || serverLevel.getGameTime() % 10L == 0L) markAndSync();
    }

    private boolean configureTankTypes() {
        boolean changed = false;
        for (int index = 0; index < 4; index++) {
            HbmFluidDefinition selected = FluidIdentifierItem.primary(items.get(IDENTIFIER_SLOT_START + index));
            if (selected != tanks[index].type()) {
                tanks[index].setType(selected);
                changed = true;
            }
        }
        for (int index = 0; index < 2; index++) {
            HbmFluidDefinition selected = FluidIdentifierItem.primary(items.get(FUEL_IDENTIFIER_SLOT_START + index));
            int tank = 8 + index;
            // TileEntityTransporterBase set the fuel type from its two
            // identifier slots unconditionally.  In particular, removing an
            // identifier deliberately clears the corresponding propellant
            // tank instead of silently retaining its previous fuel.
            if (selected != tanks[tank].type()) {
                tanks[tank].setType(selected);
                changed = true;
            }
        }
        return changed;
    }

    private boolean normalizeTankPairs(int start, int endExclusive) {
        boolean changed = false;
        for (int from = start; from < endExclusive; from++) {
            for (int to = from + 1; to < endExclusive; to++) {
                changed |= splitFill(tanks[from], tanks[to]);
            }
        }
        return changed;
    }

    private static boolean splitFill(HbmFluidTank input, HbmFluidTank output) {
        if (input.type() != output.type()) return false;
        int previousInput = input.amount();
        int previousOutput = output.amount();
        int amount = input.amount() + output.amount();
        int inputFill = (int) Math.ceil((double) input.capacity() / (input.capacity() + output.capacity()) * amount);
        int outputFill = (int) Math.floor((double) output.capacity() / (input.capacity() + output.capacity()) * amount);
        input.setAmount(inputFill);
        output.setAmount(outputFill);
        if (output.amount() == output.capacity() - 1) output.setAmount(output.capacity());
        return previousInput != input.amount() || previousOutput != output.amount();
    }

    private boolean pullOneItem() {
        Level level = getLevel();
        if (level == null) return false;
        BlockPos target = worldPosition.relative(facing().getOpposite(), 2);
        IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, target, facing());
        if (source == null) return false;
        for (int sourceSlot = 0; sourceSlot < source.getSlots(); sourceSlot++) {
            ItemStack extracted = source.extractItem(sourceSlot, 1, true);
            if (extracted.isEmpty()) continue;
            ItemStack remainder = insertIntoRange(extracted.copy(), 0, INPUT_SLOT_COUNT, true);
            if (remainder.getCount() == extracted.getCount()) continue;
            ItemStack actual = source.extractItem(sourceSlot, 1, false);
            if (actual.isEmpty()) return false;
            insertIntoRange(actual, 0, INPUT_SLOT_COUNT, false);
            return true;
        }
        return false;
    }

    private boolean pushOneItem() {
        Level level = getLevel();
        if (level == null) return false;
        BlockPos target = worldPosition.relative(facing(), 2);
        IItemHandler destination = level.getCapability(Capabilities.ItemHandler.BLOCK, target, facing().getOpposite());
        if (destination == null) return false;
        for (int slot = OUTPUT_SLOT_START; slot < OUTPUT_SLOT_START + OUTPUT_SLOT_COUNT; slot++) {
            ItemStack stack = items.get(slot);
            if (stack.isEmpty()) continue;
            ItemStack one = stack.copyWithCount(1);
            ItemStack remainder = insertIntoHandler(destination, one, true);
            if (!remainder.isEmpty()) continue;
            remainder = insertIntoHandler(destination, one, false);
            if (remainder.isEmpty()) {
                stack.shrink(1);
                if (stack.isEmpty()) items.set(slot, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private boolean canSend(TransporterRocketBlockEntity destination) {
        if (launchTicks > -20 || destination.launchTicks < 100 || !hasRocket || itemCount() < threshold()) return false;
        HbmFluidDefinition.RocketFuelProperties stats = rocketFuelStats();
        if (stats == null) return false;
        int cost = fuelCost(destination, itemCount(), stats);
        return tanks[8].amount() >= cost && tanks[9].amount() >= cost;
    }

    private boolean transferTo(TransporterRocketBlockEntity destination) {
        int sentItems = 0;
        int sentFluid = 0;
        for (int slot = 0; slot < INPUT_SLOT_COUNT; slot++) {
            ItemStack before = items.get(slot);
            if (before.isEmpty()) continue;
            int count = before.getCount();
            ItemStack remaining = destination.insertIntoRange(before, OUTPUT_SLOT_START,
                    OUTPUT_SLOT_START + OUTPUT_SLOT_COUNT, false);
            items.set(slot, remaining);
            sentItems += count - remaining.getCount();
        }
        for (int input = 0; input < 4; input++) {
            HbmFluidTank source = tanks[input];
            HbmFluidTank output = destination.tanks[input + 4];
            if (source.type().isNone()) continue;
            output.setType(source.type());
            int moved = Math.min(source.amount(), output.capacity() - output.amount());
            if (moved > 0) {
                source.setAmount(source.amount() - moved);
                output.setAmount(output.amount() + moved);
                sentFluid += moved;
            }
        }
        HbmFluidDefinition.RocketFuelProperties stats = rocketFuelStats();
        if (stats != null) {
            int cost = fuelCost(destination, sentItems + sentFluid / 1000, stats);
            tanks[8].setAmount(Math.max(0, tanks[8].amount() - cost));
            tanks[9].setAmount(Math.max(0, tanks[9].amount() - cost));
            hasRocket = false;
            destination.hasRocket = true;
            destination.markAndSync();
        }
        // TileEntityTransporterBase calls hasSent even for an empty flight.
        // The rocket therefore travels on schedule after the mass threshold
        // is met, and the state transition itself is a persistent change.
        return true;
    }

    @Nullable
    private HbmFluidDefinition.RocketFuelProperties rocketFuelStats() {
        return tanks[8].type().rocketFuelProperties()
                .or(() -> tanks[9].type().rocketFuelProperties())
                .orElse(null);
    }

    private int fuelCost(TransporterRocketBlockEntity destination, int mass, HbmFluidDefinition.RocketFuelProperties stats) {
        CelestialBodyId sourceBody = bodyFor(level);
        CelestialBodyId targetBody = bodyFor(destination.level);
        boolean sourceOrbit = isOrbit(level);
        boolean targetOrbit = isOrbit(destination.level);
        return Math.min(FUEL_TANK_CAPACITY, LegacyRocketFlightMath.fuelCost(sourceBody, targetBody,
                Math.max(0, mass) * 100, Math.toIntExact(stats.thrustNewtons()),
                stats.specificImpulseSeconds(), sourceOrbit, targetOrbit));
    }

    private int itemCount() {
        int count = 0;
        for (int slot = 0; slot < INPUT_SLOT_COUNT; slot++) count += items.get(slot).getCount();
        for (int tank = 0; tank < 4; tank++) count += tanks[tank].amount() / 1_000;
        return count;
    }

    @Nullable
    private TransporterRocketBlockEntity resolveLinkedTransporter() {
        if (linkedTransporter != null && !linkedTransporter.isRemoved()) return linkedTransporter;
        if (!(level instanceof ServerLevel sourceLevel) || linkedLocation == null) return null;
        ServerLevel targetLevel = sourceLevel.getServer().getLevel(linkedLocation.dimension());
        if (targetLevel == null) return null;
        BlockEntity entity = targetLevel.getBlockEntity(linkedLocation.pos());
        linkedTransporter = entity instanceof TransporterRocketBlockEntity transporter ? transporter : null;
        return linkedTransporter;
    }

    private ItemStack insertIntoRange(ItemStack source, int start, int endExclusive, boolean simulate) {
        ItemStack remaining = source.copy();
        for (int slot = start; slot < endExclusive && !remaining.isEmpty(); slot++) {
            ItemStack existing = items.get(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int moved = Math.min(remaining.getCount(), existing.getMaxStackSize() - existing.getCount());
                if (moved > 0) {
                    if (!simulate) existing.grow(moved);
                    remaining.shrink(moved);
                }
            }
        }
        for (int slot = start; slot < endExclusive && !remaining.isEmpty(); slot++) {
            if (!items.get(slot).isEmpty()) continue;
            int moved = Math.min(remaining.getCount(), remaining.getMaxStackSize());
            if (!simulate) items.set(slot, remaining.copyWithCount(moved));
            remaining.shrink(moved);
        }
        return remaining;
    }

    private static ItemStack insertIntoHandler(IItemHandler handler, ItemStack stack, boolean simulate) {
        ItemStack remaining = stack;
        for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = handler.insertItem(slot, remaining, simulate);
        }
        return remaining;
    }

    private Direction facing() {
        return getBlockState().hasProperty(LargeMachineBlock.FACING)
                ? getBlockState().getValue(LargeMachineBlock.FACING) : Direction.SOUTH;
    }

    private void markAndSync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static CelestialBodyId bodyFor(@Nullable Level level) {
        if (level == null) return CelestialBodyId.KERBIN;
        return LegacySolarSystem.forLevel(level)
                .map(profile -> CelestialBodyId.fromSerializedName(profile.name()))
                .orElse(CelestialBodyId.KERBIN);
    }

    private static boolean isOrbit(@Nullable Level level) {
        return level != null && CelestialDimensionEnvironment.forLevel(level)
                .map(environment -> environment == CelestialDimensionEnvironment.ORBIT).orElse(false);
    }

    private static HbmFluidDefinition hydrogen() {
        return HbmFluids.byName("hydrogen").orElse(HbmFluids.none());
    }

    private static HbmFluidDefinition oxygen() {
        return HbmFluids.byName("oxygen").orElse(HbmFluids.none());
    }

    private static int[] range(int start, int endExclusive) {
        int[] result = new int[endExclusive - start];
        for (int index = 0; index < result.length; index++) result[index] = start + index;
        return result;
    }

    public record Port(BlockPos pos, Direction face) {
    }

    public record TransporterLocation(ResourceKey<Level> dimension, BlockPos pos) {
        public static TransporterLocation of(ServerLevel level, BlockPos pos) {
            return new TransporterLocation(level.dimension(), pos.immutable());
        }

        public boolean matches(@Nullable Level level, BlockPos other) {
            return level != null && level.dimension().equals(dimension) && pos.equals(other);
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("dimension", dimension.location().toString());
            tag.putLong("position", pos.asLong());
            return tag;
        }

        @Nullable
        public static TransporterLocation load(CompoundTag tag) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("dimension"));
            return id == null ? null : new TransporterLocation(ResourceKey.create(Registries.DIMENSION, id),
                    BlockPos.of(tag.getLong("position")));
        }
    }

    private final class Data implements ContainerData {
        @Override
        public int get(int index) {
            if (index == 0) return hasRocket ? 1 : 0;
            if (index == 1) return launchTicks;
            if (index == 2) return threshold;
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
            if (index == 0) hasRocket = value != 0;
            else if (index == 1) launchTicks = Math.clamp(value, -20, 100);
            else if (index == 2) threshold = Math.clamp(value, 0, 10);
            else {
                int tank = (index - 3) / 3;
                int field = (index - 3) % 3;
                if (tank < 0 || tank >= TANK_COUNT) return;
                if (field == 0) tanks[tank].setAmount(value);
                else if (field == 2) tanks[tank].setType(HbmFluids.byOldId(value).orElse(HbmFluids.none()));
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    }

    private final class StandardFluidHandler implements IFluidHandler {
        @Override public int getTanks() { return NORMAL_TANK_COUNT; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank >= 0 && tank < NORMAL_TANK_COUNT ? tanks[tank].getFluidInTank(0) : FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank) {
            return tank >= 0 && tank < NORMAL_TANK_COUNT ? tanks[tank].capacity() : 0;
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return tank >= 0 && tank < 4 && HbmFluids.fromNeoFluid(stack.getFluid()).isPresent();
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            HbmFluidDefinition type = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (type.isNone()) return 0;
            int remaining = resource.getAmount();
            for (int tank = 0; tank < 4 && remaining > 0; tank++) {
                remaining -= tanks[tank].fill(type, remaining, action.simulate());
            }
            return resource.getAmount() - remaining;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            HbmFluidDefinition requested = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (requested.isNone()) return FluidStack.EMPTY;
            for (int tank = 4; tank < 8; tank++) {
                HbmFluidStack drained = tanks[tank].drain(requested, resource.getAmount(), action.simulate());
                if (!drained.isEmpty()) return HbmFluids.toNeoStack(drained.type(), drained.amount());
            }
            return FluidStack.EMPTY;
        }
        @Override public FluidStack drain(int amount, FluidAction action) {
            for (int tank = 4; tank < 8; tank++) {
                HbmFluidStack drained = tanks[tank].drain(null, amount, action.simulate());
                if (!drained.isEmpty()) return HbmFluids.toNeoStack(drained.type(), drained.amount());
            }
            return FluidStack.EMPTY;
        }
    }

    private final class FuelFluidHandler implements IFluidHandler {
        @Override public int getTanks() { return 2; }
        @Override public FluidStack getFluidInTank(int tank) {
            return tank >= 0 && tank < 2 ? tanks[8 + tank].getFluidInTank(0) : FluidStack.EMPTY;
        }
        @Override public int getTankCapacity(int tank) {
            return tank >= 0 && tank < 2 ? tanks[8 + tank].capacity() : 0;
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return tank >= 0 && tank < 2 && HbmFluids.fromNeoFluid(stack.getFluid()).isPresent();
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            HbmFluidDefinition type = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (type.isNone()) return 0;
            int remaining = resource.getAmount();
            for (int tank = 8; tank < 10 && remaining > 0; tank++) {
                remaining -= tanks[tank].fill(type, remaining, action.simulate());
            }
            return resource.getAmount() - remaining;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }
    }
}

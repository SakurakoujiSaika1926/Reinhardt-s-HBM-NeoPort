package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.OrbitalStationPortBlock;
import com.reinhardt.hbm.entity.RideableRocketEntity;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.CustomRocketItem;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

import javax.annotation.Nullable;

/**
 * Persistent endpoint for both the hidden first port and player-built orbital
 * station ports.  The original TE registers a port every tick; the modern
 * saved-data equivalent resolves the same station grid cell without retaining
 * stale block-entity references across chunk unloads.
 */
public final class OrbitalStationPortBlockEntity extends BlockEntity implements WorldlyContainer {
    private static final int STORAGE_SLOTS = 16;
    private static final int[] ALL_SLOTS = java.util.stream.IntStream.range(0, STORAGE_SLOTS).toArray();
    private float armRotation;
    private float previousArmRotation;
    private final net.minecraft.core.NonNullList<ItemStack> storedItems =
            net.minecraft.core.NonNullList.withSize(STORAGE_SLOTS, ItemStack.EMPTY);
    private final HbmFluidTank hydrazine = new HbmFluidTank(
            HbmFluids.byName("hydrazine").orElse(HbmFluids.none()), 16_000);
    @Nullable private UUID dockedRocket;
    /** Synced render state; the UUID can only be resolved on the logical server. */
    private boolean clientHasDockedRocket;
    private boolean reserved;

    public OrbitalStationPortBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ORBITAL_STATION_PORT.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, OrbitalStationPortBlockEntity port) {
        if (level.isClientSide) {
            port.previousArmRotation = port.armRotation;
            // Source TileEntityOrbitalStation opens from 0 to 90 degrees at
            // 2.25 degrees/tick whenever a craft is docked. The UUID remains
            // server-only, so hasDockedRocket resolves to the synced boolean
            // on this client path.
            port.armRotation = port.hasDockedRocket()
                    ? Math.min(90.0F, port.armRotation + 2.25F)
                    : Math.max(0.0F, port.armRotation - 2.25F);
            return;
        }
        if (!(level instanceof ServerLevel serverLevel) || !isInOrbit(level)) {
            return;
        }

        RideableRocketEntity rocket = port.dockedRocket();
        if (rocket == null) {
            port.dockedRocket = null;
            port.reserved = false;
        } else {
            port.reserved = false;
            int requirement = rocket.isReusable() ? port.refuelRequirement(rocket) : 0;
            boolean fueled = !rocket.isReusable() || port.hydrazine.amount() >= requirement;
            rocket.setDockFuelState(fueled);
            if (rocket.state() == RideableRocketEntity.State.UNDOCKING || rocket.isRemoved()) {
                if (!rocket.isRemoved() && rocket.isReusable() && fueled) {
                    port.hydrazine.setAmount(port.hydrazine.amount() - requirement);
                }
                port.dockedRocket = null;
            }
        }

        OrbitalStationSavedData data = OrbitalStationSavedData.get(serverLevel);
        int gridX = Math.floorDiv(pos.getX(), OrbitalStationSavedData.STATION_SIZE);
        int gridZ = Math.floorDiv(pos.getZ(), OrbitalStationSavedData.STATION_SIZE);
        boolean mainPort = state.getBlock() instanceof OrbitalStationPortBlock block
                && block.kind() == OrbitalStationPortBlock.Kind.MAIN;
        OrbitalStationSavedData.Station station = data.stationAt(pos.getX(), pos.getZ());
        if (station == null) {
            station = data.addStation(gridX, gridZ, OrbitalStationSavedData.CelestialBodyId.KERBIN);
        }
        if (mainPort && !station.hasStation()) {
            // This is the direct modern equivalent of OrbitalStation.addStation
            // followed by OrbitalStation.spawn's hidden, unbreakable root port.
            station = data.deployStation(gridX, gridZ, station.orbiting());
        }
        // Only the hidden root drove OrbitalStation#update in 1.7.10.  Keep
        // that single-tick authority here so secondary docking ports cannot
        // accelerate state timers or consume propulsion twice.
        if (mainPort) {
            com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationTravelController.tick(
                    serverLevel, pos, data, station);
        }
    }

    public float armRotation(float partialTick) {
        return previousArmRotation + (armRotation - previousArmRotation) * partialTick;
    }

    public boolean hasDockedRocket() {
        return level != null && level.isClientSide ? clientHasDockedRocket : dockedRocket() != null;
    }
    public boolean hasStoredItems() { return !isEmpty(); }
    public boolean reserved() { return reserved; }
    public HbmFluidTank hydrazineTank() { return hydrazine; }

    /** Source TileEntityOrbitalStation#dockRocket. */
    public void dockRocket(RideableRocketEntity rocket) {
        if (this.level == null || this.level.isClientSide) return;
        despawnRocket();
        this.dockedRocket = rocket.getUUID();
        this.reserved = false;
        rocket.dockAt(this.worldPosition);
        sync();
    }

    /** Source TileEntityOrbitalStation#reservePort. */
    public void reservePort() {
        this.reserved = true;
        setChanged();
    }

    /** Source TileEntityOrbitalStation#enterCapsule. */
    public boolean enterCapsule(Player player) {
        RideableRocketEntity rocket = dockedRocket();
        if (rocket == null || !rocket.getPassengers().isEmpty()) return false;
        player.startRiding(rocket, true);
        return true;
    }

    /** Source TileEntityOrbitalStation#despawnRocket, including vehicle/drive recovery. */
    public void despawnRocket() {
        RideableRocketEntity rocket = dockedRocket();
        if (rocket == null) return;
        RideableRocketData data = RideableRocketData.read(rocket.rocketStack());
        if (data != null && !data.stages().isEmpty()) {
            store(CustomRocketItem.build(data, true));
        } else if (data != null) {
            store(data.capsule());
        }
        if (!rocket.driveStack().isEmpty()) store(rocket.driveStack());
        rocket.discard();
        this.dockedRocket = null;
        sync();
    }

    /** Source main-port right-click placement contract. */
    public boolean spawnRocket(ItemStack stack, @Nullable Player owner) {
        if (!(this.level instanceof ServerLevel serverLevel) || hasDockedRocket() || stack.isEmpty()) return false;
        RideableRocketData data = RideableRocketData.read(stack);
        if (data == null || !(data.validate() || RideableRocketEntity.isReusablePayload(data))) return false;
        RideableRocketEntity rocket = new RideableRocketEntity(serverLevel,
                Vec3.atBottomCenterOf(this.worldPosition.above()), stack.copyWithCount(1), ItemStack.EMPTY, owner);
        if (!serverLevel.addFreshEntity(rocket)) return false;
        dockRocket(rocket);
        return true;
    }

    /**
     * Exact source activation ordering: first give previously recovered
     * material back, then allow a vacant port to receive a rocket.  A docked
     * capsule is entered with an empty-hand click; crouch + empty hand stows
     * it instead.  The caller already ensures this is a usable central port
     * surface and in the orbit dimension.
     */
    public boolean activateEmptyHand(Player player) {
        if (hasStoredItems()) {
            giveStoredItems(player);
            return true;
        }
        if (hasDockedRocket()) {
            RideableRocketEntity rocket = dockedRocket();
            if (rocket != null && rocket.getPassengers().isEmpty()) {
                if (player.isShiftKeyDown()) {
                    despawnRocket();
                    giveStoredItems(player);
                } else {
                    enterCapsule(player);
                }
            }
        }
        return true;
    }

    /** Source held-item branch of BlockOrbitalStation#onBlockActivated. */
    public boolean activateHeldItem(Player player, ItemStack held) {
        if (hasStoredItems()) {
            giveStoredItems(player);
            return true;
        }
        if (hasDockedRocket() || held.isEmpty()) return true;

        if (held.getItem() instanceof CustomRocketItem && RideableRocketData.hasFuel(held)) {
            if (spawnRocket(held, player) && !player.getAbilities().instabuild) held.shrink(1);
            return true;
        }
        String id = com.reinhardt.hbm.item.MissilePartItem.id(held);
        if (id.equals("rp_c_20") || id.equals("rp_pod_20")) {
            ItemStack vehicle = CustomRocketItem.build(new RideableRocketData(held));
            if (spawnRocket(vehicle, player) && !player.getAbilities().instabuild) held.shrink(1);
            return true;
        }
        return true;
    }

    public void giveStoredItems(Player player) {
        for (int slot = 0; slot < storedItems.size(); slot++) {
            ItemStack stack = storedItems.get(slot);
            if (stack.isEmpty()) continue;
            if (!player.getInventory().add(stack.copy())) player.drop(stack.copy(), false);
            storedItems.set(slot, ItemStack.EMPTY);
        }
        sync();
    }

    @Nullable
    public RideableRocketEntity dockedRocket() {
        if (!(this.level instanceof ServerLevel serverLevel) || this.dockedRocket == null) return null;
        return serverLevel.getEntity(this.dockedRocket) instanceof RideableRocketEntity rocket && !rocket.isRemoved()
                ? rocket : null;
    }

    private int refuelRequirement(RideableRocketEntity rocket) {
        // TileEntityOrbitalStation#getFillRequirement: 500 mB for inter-station
        // transfers, otherwise the single hydrazine tank follows the return-to-
        // orbit requirement. The current data layer does not retain spent
        // capsule mass, so its source default is 4,000 kg.
        return rocket.targetIsOrbit() ? 500 : 16_000;
    }

    private void store(ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < storedItems.size() && !remaining.isEmpty(); slot++) {
            ItemStack current = storedItems.get(slot);
            if (current.isEmpty()) {
                storedItems.set(slot, remaining.copy());
                return;
            }
            if (ItemStack.isSameItemSameComponents(current, remaining)) {
                int move = Math.min(remaining.getCount(), current.getMaxStackSize() - current.getCount());
                if (move > 0) { current.grow(move); remaining.shrink(move); }
            }
        }
        if (!remaining.isEmpty() && this.level != null) {
            Block.popResource(this.level, this.worldPosition, remaining);
        }
    }

    public static boolean isInOrbit(Level level) {
        return CelestialDimensionEnvironment.forLevel(level)
                .map(environment -> environment == CelestialDimensionEnvironment.ORBIT)
                .orElse(false);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putFloat("armRotation", armRotation);
        tag.putFloat("previousArmRotation", previousArmRotation);
        ContainerHelper.saveAllItems(tag, storedItems, registries);
        tag.put("hydrazine", hydrazine.save());
        if (dockedRocket != null) tag.putUUID("dockedRocket", dockedRocket);
        tag.putBoolean("hasDockedRocket", dockedRocket != null);
        tag.putBoolean("reserved", reserved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        armRotation = tag.getFloat("armRotation");
        previousArmRotation = tag.getFloat("previousArmRotation");
        ContainerHelper.loadAllItems(tag, storedItems, registries);
        if (tag.contains("hydrazine")) hydrazine.load(tag.getCompound("hydrazine"));
        dockedRocket = tag.hasUUID("dockedRocket") ? tag.getUUID("dockedRocket") : null;
        clientHasDockedRocket = tag.getBoolean("hasDockedRocket");
        reserved = tag.getBoolean("reserved");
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

    @Override public int getContainerSize() { return STORAGE_SLOTS; }
    @Override public boolean isEmpty() { return storedItems.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return slot >= 0 && slot < STORAGE_SLOTS ? storedItems.get(slot) : ItemStack.EMPTY; }
    @Override public ItemStack removeItem(int slot, int amount) { ItemStack result = ContainerHelper.removeItem(storedItems, slot, amount); if (!result.isEmpty()) sync(); return result; }
    @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(storedItems, slot); }
    @Override public void setItem(int slot, ItemStack stack) { if (slot >= 0 && slot < STORAGE_SLOTS) { storedItems.set(slot, stack); sync(); } }
    @Override public boolean stillValid(Player player) { return player.distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64.0D; }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) { return false; }
    @Override public void clearContent() { storedItems.clear(); sync(); }
    @Override public int[] getSlotsForFace(net.minecraft.core.Direction side) { return ALL_SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable net.minecraft.core.Direction side) { return false; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, net.minecraft.core.Direction side) { return true; }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
}

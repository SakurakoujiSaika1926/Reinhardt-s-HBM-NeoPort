package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.OrbitalStationPortBlock;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.item.SatelliteChipItem;
import com.reinhardt.hbm.item.VotvDriveItem;
import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.satellite.SatelliteSavedData;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Modern state-machine port of the legacy assembled rideable rocket.
 *
 * <p>It is deliberately an entity distinct from missile/launcher projectiles:
 * the old object carried an assembled {@link RideableRocketData}, a VOTV drive
 * and an optional passenger through a celestial transfer.  Launch-pad code
 * never treats it as a generic missile.</p>
 */
public final class RideableRocketEntity extends Entity {
    private static final EntityDataAccessor<ItemStack> ROCKET =
            SynchedEntityData.defineId(RideableRocketEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> STATE =
            SynchedEntityData.defineId(RideableRocketEntity.class, EntityDataSerializers.INT);
    private static final int TARGET_ALTITUDE = 600;

    private ItemStack drive = ItemStack.EMPTY;
    private double rocketVelocity;
    private int stateTimer;
    @Nullable private java.util.UUID launcher;
    @Nullable private RideableRocketDummyEntity capDummy;

    public RideableRocketEntity(EntityType<? extends RideableRocketEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public RideableRocketEntity(Level level, Vec3 start, ItemStack rocket, ItemStack drive, @Nullable Player owner) {
        this(HbmEntityTypes.RIDEABLE_ROCKET.get(), level);
        setPos(start.x, start.y, start.z);
        this.entityData.set(ROCKET, rocket.copyWithCount(1));
        this.drive = drive.copyWithCount(1);
        this.launcher = owner == null ? null : owner.getUUID();
        RideableRocketData data = RideableRocketData.read(rocket);
        if (data != null) refreshDimensionsFor(data);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ROCKET, ItemStack.EMPTY);
        builder.define(STATE, State.AWAITING.ordinal());
    }

    public ItemStack rocketStack() { return this.entityData.get(ROCKET).copy(); }
    public ItemStack driveStack() { return this.drive.copy(); }
    public State state() {
        int raw = this.entityData.get(STATE);
        return raw >= 0 && raw < State.values().length ? State.values()[raw] : State.AWAITING;
    }

    private void setState(State next) {
        if (state() != next) {
            this.entityData.set(STATE, next.ordinal());
            this.stateTimer = 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        RideableRocketData rocket = RideableRocketData.read(rocketStack());
        if (rocket == null || !(rocket.validate() || isReusablePayload(rocket))) {
            if (!level().isClientSide) discard();
            return;
        }
        refreshDimensionsFor(rocket);
        updateCapDummy(rocket);
        if (level().isClientSide) return;

        this.stateTimer++;
        if (state() == State.AWAITING) {
            // Source rockets carrying a satellite or station core start as
            // soon as the pad creates them; player capsules require a rider
            // jump, preserving the old two-step boarding interaction.
            if (!canRide(rocket)) attemptLaunch(rocket);
            return;
        }
        if (state() != State.LAUNCHING) return;

        double acceleration = this.stateTimer / 120.0D;
        if (this.rocketVelocity < 4.0D) this.rocketVelocity += Mth.clamp(acceleration * acceleration * 0.05D, 0.0D, 0.05D);
        setDeltaMovement(0.0D, this.rocketVelocity, 0.0D);
        move(MoverType.SELF, getDeltaMovement());
        if (getY() >= TARGET_ALTITUDE) completeLaunch(rocket);
    }

    /**
     * EntityRideableRocket creates a broad, invisible cap proxy only when the
     * assembled rocket exceeds eight blocks. It forwards clicks and attacks
     * to the real rocket, preserving the source's high-capsule hit target.
     */
    private void updateCapDummy(RideableRocketData rocket) {
        if (level().isClientSide) return;
        if (rocket.height() <= 8.0D || isRemoved()) {
            if (capDummy != null && !capDummy.isRemoved()) capDummy.discard();
            capDummy = null;
            return;
        }
        if (capDummy == null || capDummy.isRemoved()) {
            capDummy = new RideableRocketDummyEntity(HbmEntityTypes.RIDEABLE_ROCKET_DUMMY.get(), level(), this);
            level().addFreshEntity(capDummy);
        } else {
            capDummy.setPos(getX(), getY() + Math.max(0.0D, rocket.height() - 4.0D), getZ());
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player && canRide(RideableRocketData.read(rocketStack()));
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        RideableRocketData rocket = RideableRocketData.read(rocketStack());
        ItemStack held = player.getItemInHand(hand);
        // The original rocket accepts a processed VOTV drive while its rider
        // is seated.  Keeping the drive as entity state (rather than inside
        // the rocket item) is vital: it is recovered separately by a docking
        // port and can be exchanged after each landing.
        if (rocket != null && getFirstPassenger() == player
                && (state() == State.AWAITING || state() == State.LANDED)
                && VotvDriveItem.isDrive(held) && VotvDriveItem.processed(held)) {
            if (!level().isClientSide) {
                ItemStack previous = this.drive;
                this.drive = held.copyWithCount(1);
                if (!player.getAbilities().instabuild) held.shrink(1);
                if (!previous.isEmpty() && !player.getInventory().add(previous)) {
                    player.drop(previous, false);
                }
                setState(State.AWAITING);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (rocket != null && state() == State.AWAITING && canRide(rocket) && !player.isSecondaryUseActive()) {
            if (!level().isClientSide) player.startRiding(this);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        moveFunction.accept(passenger, getX(), getY() + getBbHeight() * 0.65D, getZ());
    }

    private void attemptLaunch(RideableRocketData rocket) {
        if (!(level() instanceof ServerLevel serverLevel) || !VotvDriveItem.isDrive(this.drive) || !VotvDriveItem.processed(this.drive)) return;
        VotvDriveItem.Target to = VotvDriveItem.target(this.drive, serverLevel);
        if (to.body() == null) return;
        OrbitalStationSavedData.CelestialBodyId from = LegacySolarSystem.forLevel(serverLevel)
                .map(profile -> OrbitalStationSavedData.CelestialBodyId.fromSerializedName(profile.name()))
                .orElse(OrbitalStationSavedData.CelestialBodyId.KERBIN);
        boolean fromOrbit = serverLevel.dimension().location().equals(ReinhardtsHBM.id("orbit"));
        if (canTravel(rocket, from, to)) setState(State.LAUNCHING);
    }

    /**
     * Called by the VOTV drive's in-rocket use path.  1.7.10 also accepted a
     * jump while mounted; the modern input hook is installed on that same
     * drive path so launch never becomes an unintended auto-start.
     */
    public boolean requestLaunch(Player player) {
        if (state() != State.AWAITING || getFirstPassenger() != player) return false;
        RideableRocketData rocket = RideableRocketData.read(rocketStack());
        if (rocket == null || !canRide(rocket)) return false;
        State before = state();
        attemptLaunch(rocket);
        return state() != before;
    }

    /** Source rp_c_20/rp_pod_20 may exist as a station craft without stages. */
    public static boolean isReusablePayload(@Nullable RideableRocketData rocket) {
        return rocket != null && (MissilePartItem.id(rocket.capsule()).equals("rp_c_20")
                || isPod(rocket.capsule()));
    }

    /** Called by an orbital docking port after it has checked its hydrazine tank. */
    public void setDockFuelState(boolean fueled) {
        if (state() != State.AWAITING && state() != State.NEEDS_FUEL && state() != State.LANDED) return;
        if (!isReusable()) {
            setState(State.LANDED);
            return;
        }
        setState(fueled && VotvDriveItem.isDrive(this.drive) && VotvDriveItem.processed(this.drive)
                ? State.AWAITING : fueled ? State.LANDED : State.NEEDS_FUEL);
    }

    /** Source docking endpoint: the port owns horizontal position and fuel state. */
    public void dockAt(BlockPos port) {
        RideableRocketData rocket = RideableRocketData.read(rocketStack());
        if (rocket == null) return;
        setDeltaMovement(Vec3.ZERO);
        setPos(port.getX() + 0.5D, port.getY() + 1.5D - rocket.height(), port.getZ() + 0.5D);
        setState(State.NEEDS_FUEL);
    }

    public boolean targetIsOrbit() {
        return VotvDriveItem.destination(this.drive).body() == OrbitalStationSavedData.CelestialBodyId.ORBIT;
    }

    /** Old {@code isReusable}: only the small pod uses a station's hydrazine supply. */
    public boolean isReusable() {
        RideableRocketData rocket = RideableRocketData.read(rocketStack());
        return rocket != null && isPod(rocket.capsule());
    }

    private static boolean canTravel(RideableRocketData rocket, OrbitalStationSavedData.CelestialBodyId from,
                                     VotvDriveItem.Target to) {
        if (isPod(rocket.capsule())) return from == to.body() && (to.inOrbit() || from == OrbitalStationSavedData.CelestialBodyId.ORBIT);
        if (rocket.stages().isEmpty()) return from == to.body() && from == OrbitalStationSavedData.CelestialBodyId.ORBIT && !to.inOrbit();
        // The launch pad has already checked the exact cost using the same
        // LegacyRocketFlightMath utility. The entity still rechecks against
        // the stage's source capacity so a manually-spawned entity cannot
        // bypass the old flight constraint.
        int needed = com.reinhardt.hbm.worldgen.dimension.LegacyRocketFlightMath.fuelCost(
                from, to.body(), rocket.launchMass(), rocket.thrustNewtons(), rocket.specificImpulseSeconds(),
                from == OrbitalStationSavedData.CelestialBodyId.ORBIT, to.inOrbit());
        return rocket.fuelCapacity(0) >= needed;
    }

    private void completeLaunch(RideableRocketData rocket) {
        if (!(level() instanceof ServerLevel sourceLevel)) return;
        VotvDriveItem.Destination destination = VotvDriveItem.destination(this.drive);
        VotvDriveItem.Target target = VotvDriveItem.target(this.drive, sourceLevel);
        if (target.body() == null) {
            discard();
            return;
        }

        if (isStationCore(rocket.capsule())) {
            // Source OrbitalStation.addStation marks the drive's grid cell as
            // travelable but defers the actual root-port placement until a
            // player first arrives there. `deployStation` represents exactly
            // that durable hasStation transition in the modern data owner.
            OrbitalStationSavedData.get(sourceLevel).deployStation(destination.x(), destination.z(), target.body());
            discard();
            return;
        }

        if (!canRide(rocket)) {
            ServerLevel targetLevel = levelFor(sourceLevel, destination.body());
            if (targetLevel != null && destination.body() != OrbitalStationSavedData.CelestialBodyId.ORBIT
                    && rocket.capsule().getItem() instanceof SatelliteChipItem) {
                SatelliteSavedData.get(targetLevel).orbit(targetLevel, rocket.capsule(), getX(), getZ());
            }
            discard();
            return;
        }

        if (!(getFirstPassenger() instanceof ServerPlayer rider)) {
            discard();
            return;
        }
        ServerLevel targetLevel = levelFor(sourceLevel, destination.body());
        if (targetLevel == null) {
            discard();
            return;
        }
        int x = destination.x();
        int z = destination.z();
        int y;
        if (destination.body() == OrbitalStationSavedData.CelestialBodyId.ORBIT) {
            x = destination.x() * OrbitalStationSavedData.STATION_SIZE + OrbitalStationSavedData.STATION_SIZE / 2;
            z = destination.z() * OrbitalStationSavedData.STATION_SIZE + OrbitalStationSavedData.STATION_SIZE / 2;
            y = 127;
            OrbitalStationPortBlock.spawnMainPort(targetLevel, new BlockPos(x, y, z));
            BlockPos portPos = new BlockPos(x, y, z);
            if (!(targetLevel.getBlockEntity(portPos) instanceof com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity port)) {
                discard();
                return;
            }
            rider.stopRiding();
            rider.teleportTo(targetLevel, x + 0.5D, y + 1.0D, z + 0.5D, rider.getYRot(), rider.getXRot());
            RideableRocketEntity arrived = new RideableRocketEntity(targetLevel,
                    Vec3.atBottomCenterOf(portPos.above()), rocketStack(), this.drive, rider);
            if (targetLevel.addFreshEntity(arrived)) {
                port.dockRocket(arrived);
                rider.startRiding(arrived, true);
            }
            discard();
            return;
        } else {
            y = targetLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
        }
        rider.stopRiding();
        rider.teleportTo(targetLevel, x + 0.5D, y, z + 0.5D, rider.getYRot(), rider.getXRot());
        discard();
    }

    @Nullable
    private static ServerLevel levelFor(ServerLevel context, OrbitalStationSavedData.CelestialBodyId body) {
        if (body == OrbitalStationSavedData.CelestialBodyId.KERBIN) return context.getServer().overworld();
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, ReinhardtsHBM.id(body.serializedName()));
        return context.getServer().getLevel(key);
    }

    private void refreshDimensionsFor(RideableRocketData rocket) {
        float height = Math.max(1.0F, (float) rocket.height() + 1.0F);
        if (getBbHeight() != height) refreshDimensions();
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(Pose pose) {
        RideableRocketData data = RideableRocketData.read(rocketStack());
        return net.minecraft.world.entity.EntityDimensions.scalable(2.0F,
                Math.max(1.0F, data == null ? 1.0F : (float) data.height() + 1.0F));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 500_000.0D; }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Rocket", rocketStack().saveOptional(registryAccess()));
        tag.put("Drive", this.drive.saveOptional(registryAccess()));
        tag.putDouble("Velocity", this.rocketVelocity);
        tag.putInt("State", state().ordinal());
        tag.putInt("StateTimer", this.stateTimer);
        if (this.launcher != null) tag.putUUID("Launcher", this.launcher);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(ROCKET, ItemStack.parseOptional(registryAccess(), tag.getCompound("Rocket")));
        this.drive = ItemStack.parseOptional(registryAccess(), tag.getCompound("Drive"));
        this.rocketVelocity = tag.getDouble("Velocity");
        this.entityData.set(STATE, Math.max(0, Math.min(State.values().length - 1, tag.getInt("State"))));
        this.stateTimer = Math.max(0, tag.getInt("StateTimer"));
        this.launcher = tag.hasUUID("Launcher") ? tag.getUUID("Launcher") : null;
    }

    private static boolean canRide(@Nullable RideableRocketData rocket) {
        return rocket != null && (MissilePartItem.id(rocket.capsule()).equals("rp_c_20") || isPod(rocket.capsule()));
    }
    private static boolean isPod(ItemStack stack) { return MissilePartItem.id(stack).equals("rp_pod_20"); }
    private static boolean isStationCore(ItemStack stack) { return MissilePartItem.id(stack).equals("rp_sc_20"); }

    public enum State { AWAITING, LAUNCHING, LANDED, NEEDS_FUEL, UNDOCKING }
}

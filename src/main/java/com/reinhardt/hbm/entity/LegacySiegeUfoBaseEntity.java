package com.reinhardt.hbm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/** Shared movement, target scan, and tier mitigation from EntityUFOBase. */
public abstract class LegacySiegeUfoBaseEntity extends Monster {
    private static final EntityDataAccessor<Integer> WAYPOINT_X =
            SynchedEntityData.defineId(LegacySiegeUfoBaseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WAYPOINT_Y =
            SynchedEntityData.defineId(LegacySiegeUfoBaseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WAYPOINT_Z =
            SynchedEntityData.defineId(LegacySiegeUfoBaseEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TIER =
            SynchedEntityData.defineId(LegacySiegeUfoBaseEntity.class, EntityDataSerializers.INT);

    protected int scanCooldown;
    protected int courseChangeCooldown;
    @Nullable protected Entity target;

    protected LegacySiegeUfoBaseEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.5D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WAYPOINT_X, 0);
        builder.define(WAYPOINT_Y, 0);
        builder.define(WAYPOINT_Z, 0);
        builder.define(TIER, SiegeTier.CLAY.ordinal());
    }

    public SiegeTier tier() {
        int raw = entityData.get(TIER);
        SiegeTier[] tiers = SiegeTier.values();
        return raw >= 0 && raw < tiers.length ? tiers[raw] : SiegeTier.CLAY;
    }

    public void setTier(SiegeTier tier) {
        entityData.set(TIER, tier.ordinal());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(tier.speed());
        onTierChanged(tier);
    }

    protected void onTierChanged(SiegeTier tier) {
    }

    protected void setTierHealth(double multiplier) {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(tier().health() * multiplier);
        setHealth(getMaxHealth());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        SiegeTier tier = tier();
        if (tier.fireProof() && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            clearFire();
            return false;
        }
        if (tier.noFriendlyFire() && source.getEntity() != null && !(source.getEntity() instanceof Player)) {
            return false;
        }
        amount -= tier.damageThreshold();
        if (amount < 0.0F) return false;
        return super.hurt(source, amount * (1.0F - tier.damageReduction()));
    }

    @Override
    public void tick() {
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setNoGravity(true);
        if (level().isClientSide || isDeadOrDying()) return;
        if (level().getDifficulty() == Difficulty.PEACEFUL) {
            discard();
            return;
        }
        if (scanCooldown > 0) scanCooldown--;
        if (courseChangeCooldown > 0) courseChangeCooldown--;
        if (target != null && !target.isAlive()) target = null;
        if (!isRetreating() && scanCooldown <= 0) scanForTarget();
        if (!isRetreating() && courseChangeCooldown <= 0) setCourse();

        tickSiegeBehavior();
        if (courseChangeCooldown > 0) {
            approachPosition(movementSpeed());
        }
    }

    protected void tickSiegeBehavior() {
    }

    protected boolean isRetreating() {
        return false;
    }

    protected double movementSpeed() {
        return target == null ? 0.5D : 1.0D + getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    protected int scanRange() {
        return 50;
    }

    protected int targetHeightOffset() {
        return 2 + random.nextInt(2);
    }

    protected int wanderHeightOffset() {
        return 2 + random.nextInt(3);
    }

    private void scanForTarget() {
        double range = scanRange();
        target = level().getEntities(this,
                        getBoundingBox().inflate(range, range / 2.0D, range),
                        entity -> entity instanceof Player player && player.isAlive()
                                && !player.isCreative() && !player.isSpectator() && !player.isInvisible())
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        scanCooldown = 100;
    }

    private void setCourse() {
        if (target != null) {
            Vec3 away = new Vec3(getX() - target.getX(), 0.0D, getZ() - target.getZ());
            if (away.lengthSqr() < 1.0E-8D) away = new Vec3(1.0D, 0.0D, 0.0D);
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double dx = away.x * Math.cos(angle) - away.z * Math.sin(angle);
            double dz = away.x * Math.sin(angle) + away.z * Math.cos(angle);
            double length = Math.sqrt(dx * dx + dz * dz);
            double overshoot = 10.0D + random.nextDouble() * 10.0D;
            int x = (int) Math.floor(target.getX() - dx / length * overshoot);
            int z = (int) Math.floor(target.getZ() - dz / length * overshoot);
            int surface = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            setWaypoint(x, Math.max(surface, (int) target.getY()) + targetHeightOffset(), z);
            courseChangeCooldown = 20 + random.nextInt(20);
        } else {
            int x = (int) Math.floor(getX() + random.nextGaussian() * 5.0D);
            int z = (int) Math.floor(getZ() + random.nextGaussian() * 5.0D);
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + wanderHeightOffset();
            setWaypoint(x, y, z);
            courseChangeCooldown = 60 + random.nextInt(20);
        }
    }

    protected void setWaypoint(int x, int y, int z) {
        entityData.set(WAYPOINT_X, x);
        entityData.set(WAYPOINT_Y, y);
        entityData.set(WAYPOINT_Z, z);
    }

    protected Vec3 waypoint() {
        return new Vec3(entityData.get(WAYPOINT_X), entityData.get(WAYPOINT_Y), entityData.get(WAYPOINT_Z));
    }

    protected void approachPosition(double speed) {
        Vec3 delta = waypoint().subtract(position());
        double distance = delta.length();
        if (distance <= 5.0D) return;
        Vec3 motion = delta.scale(speed / distance);
        for (int step = 1; step < Math.max(2, (int) distance); step++) {
            if (!level().noCollision(this, getBoundingBox().move(motion.scale(step)))) {
                courseChangeCooldown = 0;
                return;
            }
        }
        setDeltaMovement(motion);
        move(net.minecraft.world.entity.MoverType.SELF, motion);
        setYRot((float) (Math.toDegrees(Math.atan2(motion.x, motion.z))));
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty,
                                        MobSpawnType reason, @Nullable SpawnGroupData spawnData) {
        setTier(SiegeTier.values()[random.nextInt(SiegeTier.values().length)]);
        return super.finalizeSpawn(level, difficulty, reason, spawnData);
    }

    protected void addTierToTag(CompoundTag tag) {
        tag.putInt("siegeTier", tier().ordinal());
    }

    protected void readTierFromTag(CompoundTag tag) {
        int raw = tag.getInt("siegeTier");
        setTier(raw >= 0 && raw < SiegeTier.values().length ? SiegeTier.values()[raw] : SiegeTier.CLAY);
    }
}

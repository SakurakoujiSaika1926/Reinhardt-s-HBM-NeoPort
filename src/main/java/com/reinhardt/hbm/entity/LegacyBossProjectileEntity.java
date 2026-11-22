package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.explosion.MukeExplosion;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * NPC bullet configuration port for worm bolts, UFO lasers and UFO rockets.
 * The values are the corresponding 1.7.10 GunNPCFactory values, rather than
 * reusing a player-ammo profile.
 */
public final class LegacyBossProjectileEntity extends Entity {
    private static final EntityDataAccessor<Integer> TYPE =
            SynchedEntityData.defineId(LegacyBossProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DAMAGE =
            SynchedEntityData.defineId(LegacyBossProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR =
            SynchedEntityData.defineId(LegacyBossProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> BREAK_CHANCE =
            SynchedEntityData.defineId(LegacyBossProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> INCENDIARY =
            SynchedEntityData.defineId(LegacyBossProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid;
    private UUID targetUuid;

    public LegacyBossProjectileEntity(EntityType<? extends LegacyBossProjectileEntity> type, Level level) {
        super(type, level);
    }

    public LegacyBossProjectileEntity(Level level, Entity owner, Vec3 origin, Vec3 direction, Type type, Entity target) {
        this(level, owner, origin, direction, type, target, 0.0F);
    }

    public LegacyBossProjectileEntity(Level level, Entity owner, Vec3 origin, Vec3 direction,
                                      Type type, Entity target, float spread) {
        this(HbmEntityTypes.LEGACY_BOSS_PROJECTILE.get(), level);
        setPos(origin.x, origin.y, origin.z);
        this.ownerUuid = owner.getUUID();
        this.targetUuid = target == null ? null : target.getUUID();
        entityData.set(TYPE, type.ordinal());
        entityData.set(DAMAGE, type.damage(level.random));
        // EntityBulletBaseNT#setThrowableHeading normalizes the requested
        // heading, adds Gaussian noise (0.0075 * inaccuracy), and then
        // applies the velocity without renormalizing the noisy vector.
        Vec3 normalized = direction.normalize();
        Vec3 motion = new Vec3(
                normalized.x + random.nextGaussian() * 0.0075D * spread,
                normalized.y + random.nextGaussian() * 0.0075D * spread,
                normalized.z + random.nextGaussian() * 0.0075D * spread
        ).scale(type.speed());
        setDeltaMovement(motion);
        updateRotation(motion);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TYPE, Type.WORM_BOLT.ordinal());
        builder.define(DAMAGE, 15.0F);
        builder.define(COLOR, 0xFFFFFF);
        builder.define(BREAK_CHANCE, 0.0F);
        builder.define(INCENDIARY, false);
    }

    public Type projectileType() {
        int id = entityData.get(TYPE);
        return id >= 0 && id < Type.values().length ? Type.values()[id] : Type.WORM_BOLT;
    }

    public int projectileColor() {
        return entityData.get(COLOR);
    }

    public void configureSiegeLaser(float damage, int color, float breakChance, boolean incendiary) {
        entityData.set(TYPE, Type.SIEGE_LASER.ordinal());
        entityData.set(DAMAGE, damage);
        entityData.set(COLOR, color);
        entityData.set(BREAK_CHANCE, Math.max(0.0F, Math.min(1.0F, breakChance)));
        entityData.set(INCENDIARY, incendiary);
    }

    @Override
    public void tick() {
        super.tick();
        xo = getX();
        yo = getY();
        zo = getZ();
        Vec3 motion = getDeltaMovement();
        if (projectileType() == Type.UFO_ROCKET) {
            Entity target = target();
            if (target == null) {
                target = chooseHomingTarget();
                targetUuid = target == null ? null : target.getUUID();
            }
            if (target != null) {
                // GunNPCFactory.getRocketUFOConfig detonates once the homing
                // rocket is within sqrt(5) blocks, even without a collision
                // ray crossing the target's box.
                if (distanceToSqr(target) < 5.0D) {
                    impact(target.position(), null);
                    return;
                }
                motion = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                        .subtract(position()).normalize().scale(Math.max(2.0D, motion.length()));
                setDeltaMovement(motion);
            }
        }
        updateRotation(motion);
        Vec3 start = position();
        Vec3 end = start.add(motion);
        HitResult blockHit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 entityEnd = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getLocation();
        EntityHitResult entityHit = findEntityHit(start, entityEnd);
        if (entityHit != null) {
            impact(entityHit.getLocation(), entityHit.getEntity());
            return;
        }
        if (blockHit instanceof BlockHitResult block && blockHit.getType() != HitResult.Type.MISS) {
            impact(block.getLocation(), null);
            return;
        }
        setPos(end);
        double gravity = projectileType().gravity();
        setDeltaMovement(new Vec3(motion.x, motion.y - gravity, motion.z));
        if (!level().isClientSide && (tickCount > projectileType().maxAge() || getY() < level().getMinBuildHeight() - 16)) {
            discard();
        }
    }

    private void impact(Vec3 hit, Entity directHit) {
        if (level().isClientSide) {
            discard();
            return;
        }
        if (projectileType() == Type.UFO_ROCKET) {
            level().playSound(null, hit.x, hit.y, hit.z, HbmSoundEvents.ENTITY_UFO_BLAST.get(),
                    SoundSource.HOSTILE, 5.0F, 0.9F + level().random.nextFloat() * 0.2F);
            level().playSound(null, hit.x, hit.y, hit.z, SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.HOSTILE, 5.0F, 0.5F);
            MukeExplosion.detonateUfoRocket((ServerLevel) level(), this, hit);
            if (level() instanceof ServerLevel serverLevel) {
                for (int index = 0; index < 3; index++) {
                    serverLevel.sendParticles(com.reinhardt.hbm.registry.HbmParticleTypes.LEGACY_PLASMA_BLAST.get(),
                            hit.x, hit.y, hit.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
        } else if (directHit != null) {
            if (directHit.hurt(damageSources().indirectMagic(this, owner()), entityData.get(DAMAGE))
                    && entityData.get(INCENDIARY)) {
                directHit.setRemainingFireTicks(60);
            }
        } else if (projectileType() == Type.SIEGE_LASER && level() instanceof ServerLevel serverLevel) {
            BlockPos blockPos = BlockPos.containing(hit);
            if (entityData.get(INCENDIARY)) {
                net.minecraft.core.Direction face = net.minecraft.core.Direction.getNearest(
                        getDeltaMovement().x, getDeltaMovement().y, getDeltaMovement().z);
                BlockPos firePos = blockPos.relative(face);
                if (serverLevel.getBlockState(firePos).isAir()) {
                    serverLevel.setBlockAndUpdate(firePos, net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());
                }
            }
            if (random.nextFloat() < entityData.get(BREAK_CHANCE)) {
                serverLevel.destroyBlock(blockPos, false, this);
            }
        }
        discard();
    }

    private EntityHitResult findEntityHit(Vec3 start, Vec3 end) {
        AABB area = getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0D);
        List<EntityHitResult> hits = level().getEntities(this, area, entity -> entity.isAlive() && entity.isPickable()
                        && entity != owner())
                .stream()
                .map(entity -> entity.getBoundingBox().inflate(0.3D).clip(start, end)
                        .map(point -> new EntityHitResult(entity, point)))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparingDouble(hit -> start.distanceToSqr(hit.getLocation())))
                .toList();
        return hits.isEmpty() ? null : hits.getFirst();
    }

    private Entity chooseHomingTarget() {
        Vec3 motion = getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-8D) {
            return null;
        }
        Entity owner = owner();
        Entity best = null;
        double bestAngle = 90.0D;
        AABB area = new AABB(position(), position()).inflate(100.0D);
        for (LivingEntity candidate : level().getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity.isAlive() && entity != owner)) {
            Vec3 delta = candidate.position().add(0.0D, candidate.getBbHeight() * 0.5D, 0.0D)
                    .subtract(position());
            if (delta.lengthSqr() < 1.0E-8D) {
                continue;
            }
            HitResult sight = level().clip(new ClipContext(position(), position().add(delta),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (sight.getType() != HitResult.Type.MISS) {
                continue;
            }
            double cosine = motion.normalize().dot(delta.normalize());
            double angle = Math.toDegrees(Math.acos(Mth.clamp(cosine, -1.0D, 1.0D)));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = candidate;
            }
        }
        return best;
    }

    private Entity owner() {
        return ownerUuid == null || !(level() instanceof ServerLevel serverLevel) ? null : serverLevel.getEntity(ownerUuid);
    }

    private Entity target() {
        return targetUuid == null || !(level() instanceof ServerLevel serverLevel) ? null : serverLevel.getEntity(targetUuid);
    }

    private void updateRotation(Vec3 motion) {
        double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        if (horizontal < 1.0E-7D && Math.abs(motion.y) < 1.0E-7D) {
            return;
        }
        setYRot((float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(motion.x, motion.z))));
        setXRot((float) Mth.wrapDegrees(-Math.toDegrees(Math.atan2(motion.y, horizontal))));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        // EntityBulletBaseNT used renderDistanceWeight = 10, i.e. the
        // vanilla 64-block base multiplied by ten.
        return distance < 102400.0D;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("type", entityData.get(TYPE));
        tag.putFloat("damage", entityData.get(DAMAGE));
        tag.putInt("color", entityData.get(COLOR));
        tag.putFloat("breakChance", entityData.get(BREAK_CHANCE));
        tag.putBoolean("incendiary", entityData.get(INCENDIARY));
        if (ownerUuid != null) tag.putUUID("owner", ownerUuid);
        if (targetUuid != null) tag.putUUID("target", targetUuid);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(TYPE, tag.getInt("type"));
        entityData.set(DAMAGE, tag.getFloat("damage"));
        entityData.set(COLOR, tag.contains("color") ? tag.getInt("color") : 0xFFFFFF);
        entityData.set(BREAK_CHANCE, tag.getFloat("breakChance"));
        entityData.set(INCENDIARY, tag.getBoolean("incendiary"));
        ownerUuid = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        targetUuid = tag.hasUUID("target") ? tag.getUUID("target") : null;
    }

    public enum Type {
        WORM_BOLT(0.5D, 60, 15.0F, 25.0F, 0.0D),
        WORM_LASER(1.0D, 100, 35.0F, 60.0F, 0.0D),
        UFO_LASER(2.0D, 100, 35.0F, 60.0F, 0.0D),
        UFO_ROCKET(2.0D, 300, 10.0F, 15.0F, 0.005D),
        CHOPPER_BULLET(3.0D, 250, 3.0F, 7.0F, 0.0D),
        // Appended to preserve the stored ordinals of the existing projectile types.
        SIEGE_LASER(1.0D, 60, 2.0F, 2.0F, 0.0D);

        private final double speed;
        private final int maxAge;
        private final float minDamage;
        private final float maxDamage;
        private final double gravity;

        Type(double speed, int maxAge, float minDamage, float maxDamage, double gravity) {
            this.speed = speed;
            this.maxAge = maxAge;
            this.minDamage = minDamage;
            this.maxDamage = maxDamage;
            this.gravity = gravity;
        }

        private double speed() { return speed; }
        private int maxAge() { return maxAge; }
        private double gravity() { return gravity; }
        private float damage(net.minecraft.util.RandomSource random) {
            if (this == CHOPPER_BULLET) {
                return minDamage + random.nextInt((int) (maxDamage - minDamage + 1.0F));
            }
            return minDamage + random.nextFloat() * (maxDamage - minDamage + 1.0F);
        }
    }
}

package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.radiation.HbmLivingRadiation;
import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Aerospace-only Siege Craft (entity_micro_ufo) attack and retreat port. */
public final class LegacySiegeCraftEntity extends LegacySiegeUfoBaseEntity {
    private static final EntityDataAccessor<Boolean> BEAM =
            SynchedEntityData.defineId(LegacySiegeCraftEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> LOCK_X =
            SynchedEntityData.defineId(LegacySiegeCraftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LOCK_Y =
            SynchedEntityData.defineId(LegacySiegeCraftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LOCK_Z =
            SynchedEntityData.defineId(LegacySiegeCraftEntity.class, EntityDataSerializers.FLOAT);
    private static final int MAX_LIFETIME = 60 * 4 * 20;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.reinhardtshbm.entity_micro_ufo"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private int attackCooldown;
    private int beamCountdown;
    private int lifetime;
    private boolean retreating;

    public LegacySiegeCraftEntity(EntityType<? extends LegacySiegeCraftEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setTier(SiegeTier.CLAY);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LegacySiegeUfoBaseEntity.createAttributes();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BEAM, false);
        builder.define(LOCK_X, 0.0F);
        builder.define(LOCK_Y, 0.0F);
        builder.define(LOCK_Z, 0.0F);
    }

    public boolean beamActive() { return entityData.get(BEAM); }
    public Vec3 lockPosition() { return new Vec3(entityData.get(LOCK_X), entityData.get(LOCK_Y), entityData.get(LOCK_Z)); }

    @Override
    protected void onTierChanged(SiegeTier tier) {
        setTierHealth(25.0D);
    }

    @Override
    protected boolean isRetreating() {
        return retreating;
    }

    @Override
    protected int scanRange() {
        return 100;
    }

    @Override
    protected int targetHeightOffset() {
        return 7 + random.nextInt(5);
    }

    @Override
    protected int wanderHeightOffset() {
        return 10 + random.nextInt(2);
    }

    @Override
    protected void tickSiegeBehavior() {
        lifetime++;
        if (lifetime > MAX_LIFETIME) retreating = true;
        if (retreating) {
            target = null;
            setWaypoint(getBlockX(), level().getMaxBuildHeight() - 1, getBlockZ());
            if (courseChangeCooldown <= 0) courseChangeCooldown = 20;
            if (getY() > level().getMaxBuildHeight() - 5 || lifetime > MAX_LIFETIME + 300) {
                discard();
                return;
            }
        }
        if (attackCooldown > 0) attackCooldown--;
        if (beamCountdown > 0) beamCountdown--;
        if (target == null || beamCountdown <= 0) {
            beamCountdown = 300;
            entityData.set(BEAM, false);
        } else {
            if (beamCountdown >= 60 && beamCountdown < 120) {
                Vec3 lock = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
                entityData.set(LOCK_X, (float) lock.x);
                entityData.set(LOCK_Y, (float) lock.y);
                entityData.set(LOCK_Z, (float) lock.z);
                if (beamCountdown == 110) {
                    level().playSound(null, lock.x, lock.y, lock.z,
                            HbmSoundEvents.TURRET_SENTRY_LOCKON.get(), SoundSource.HOSTILE, 2.0F, 0.75F);
                }
            }
            if (beamCountdown >= 40 && beamCountdown < 100) {
                Vec3 lock = lockPosition();
                if (level() instanceof ServerLevel server) {
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.WITCH,
                            lock.x, lock.y, lock.z, 5, 0.6D, 0.6D, 0.6D, 0.02D);
                }
            }
            if (beamCountdown < 40) {
                fireLockBeam();
                entityData.set(BEAM, true);
            } else {
                entityData.set(BEAM, false);
            }
        }

        if (level() instanceof ServerLevel server && random.nextInt(50) == 0) {
            server.sendParticles(HbmParticleTypes.TAU_SPARK.get(),
                    getX() + random.nextGaussian() * 2.0D, getY() + random.nextGaussian(),
                    getZ() + random.nextGaussian() * 2.0D, 3, 0.0D, 0.0D, 0.0D, 0.02D);
        }
        if (!retreating && attackCooldown <= 0 && target != null && level() instanceof ServerLevel server) {
            attackCooldown = 30 + random.nextInt(10);
            fireSpread(server);
        }
        bossEvent.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
    }

    private void fireLockBeam() {
        Vec3 lock = lockPosition();
        AABB box = new AABB(lock, lock).inflate(2.0D);
        for (Entity entity : level().getEntities(this, box, Entity::isAlive)) {
            if (entity instanceof LegacySiegeUfoBaseEntity) continue;
            entity.hurt(level().damageSources().mobAttack(this), 1000.0F);
            entity.setRemainingFireTicks(100);
            if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                HbmLivingRadiation.get(living).addRadiation(5.0F);
            }
        }
        if (level() instanceof ServerLevel server) {
            server.sendParticles(HbmParticleTypes.LEGACY_PLASMA_BLAST.get(),
                    lock.x, lock.y, lock.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            if (beamCountdown == 39) {
                level().playSound(null, lock.x, lock.y, lock.z, HbmSoundEvents.ENTITY_UFO_BLAST.get(),
                        SoundSource.HOSTILE, 5.0F, 0.9F + random.nextFloat() * 0.2F);
            }
        }
    }

    private void fireSpread(ServerLevel server) {
        Vec3 direction = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D)
                .subtract(position()).normalize();
        float health = getHealth() / getMaxHealth();
        int red = (int) (0xFF * (1.0F - health));
        int green = (int) (0xFF * health);
        int color = (red << 16) | (green << 8);
        for (int index = 0; index < 7; index++) {
            double angle = Math.toRadians((index - 3) * 5.0D);
            Vec3 spread = new Vec3(direction.x * Math.cos(angle) - direction.z * Math.sin(angle),
                    direction.y, direction.x * Math.sin(angle) + direction.z * Math.cos(angle));
            LegacyBossProjectileEntity laser = new LegacyBossProjectileEntity(server, this,
                    position(), spread, LegacyBossProjectileEntity.Type.SIEGE_LASER, target);
            laser.configureSiegeLaser(tier().damage(), color, tier().blockBreakChance() * 2.0F,
                    tier().fireProof());
            server.addFreshEntity(laser);
        }
        playSound(HbmSoundEvents.WEAPON_BALLS_LASER.get(), 2.0F, 1.0F);
    }

    @Override
    protected double movementSpeed() {
        double speed = target == null ? 0.5D : 1.0D + getAttributeValue(Attributes.MOVEMENT_SPEED) * 3.0D;
        return retreating ? speed * 2.0D : speed;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        entityData.set(BEAM, false);
    }

    @Override
    protected void tickDeath() {
        entityData.set(BEAM, false);
        setDeltaMovement(getDeltaMovement().add(0.0D, -0.05D, 0.0D));
        if (deathTime == 19 && level() instanceof ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                    getX(), getY() + 0.5D, getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level().playSound(null, getX(), getY(), getZ(), HbmSoundEvents.WEAPON_MUKE_EXPLOSION.get(),
                    SoundSource.HOSTILE, 15.0F, 1.0F);
        }
        super.tickDeath();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        if (source.getEntity() instanceof Player) {
            for (ItemStack drop : tier().drops()) if (!drop.isEmpty()) spawnAtLocation(drop);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        addTierToTag(tag);
        tag.putInt("lifetime", lifetime);
        tag.putInt("attackCooldown", attackCooldown);
        tag.putInt("beamCountdown", beamCountdown);
        tag.putBoolean("isRetreating", retreating);
        tag.putFloat("lockX", entityData.get(LOCK_X));
        tag.putFloat("lockY", entityData.get(LOCK_Y));
        tag.putFloat("lockZ", entityData.get(LOCK_Z));
        tag.putBoolean("beam", entityData.get(BEAM));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        readTierFromTag(tag);
        lifetime = tag.getInt("lifetime");
        attackCooldown = tag.getInt("attackCooldown");
        beamCountdown = tag.getInt("beamCountdown");
        retreating = tag.getBoolean("isRetreating");
        entityData.set(LOCK_X, tag.getFloat("lockX"));
        entityData.set(LOCK_Y, tag.getFloat("lockY"));
        entityData.set(LOCK_Z, tag.getFloat("lockZ"));
        entityData.set(BEAM, tag.getBoolean("beam"));
    }
}

package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.item.StandardAmmoItem;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;

/**
 * Direct gameplay port of 1.7.10's {@code EntityTankbot}.
 *
 * <p>The source deliberately registered this hostile machine in Thatmo's
 * {@code creatures} list.  Its hard target limit, slow 50-block path steps,
 * damage reduction, turret turn rate and two-range cannon are retained here.
 * Its ammunition states remain internal projectile states; no removed HBM
 * player weapon is reintroduced by this mob.</p>
 */
public final class LegacyTankbotEntity extends Monster {
    private static final EntityDataAccessor<Integer> TARGET_ID = SynchedEntityData.defineId(
            LegacyTankbotEntity.class, EntityDataSerializers.INT);
    private float turretYaw;
    private float turretYawO;

    public LegacyTankbotEntity(EntityType<? extends LegacyTankbotEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanFloat(false);
        // EntityTankbot begins its source death counter at -50 rather than
        // using Monster's immediate twenty-tick removal sequence.
        deathTime = -50;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 180.0D)
                .add(Attributes.FOLLOW_RANGE, 60.0D)
                .add(Attributes.ATTACK_DAMAGE, 15.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                // EntityMob's 1.7.10 default movement attribute is 0.25.
                .add(Attributes.MOVEMENT_SPEED, 0.25D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TARGET_ID, 0);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
        // The source selector excluded Tankbots themselves, but intentionally
        // did not exclude War Behemoths or ordinary hostile mobs.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class,
                0, true, true, entity -> !(entity instanceof LegacyTankbotEntity)));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
        goalSelector.addGoal(3, new StepTowardsTargetGoal(this, 50.0D, 0.2D, 220, 0.6D));
        goalSelector.addGoal(4, new TankCannonGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.2D));
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(target);
        entityData.set(TARGET_ID, target == null ? 0 : target.getId());
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof ThrownEgg && random.nextInt(10) == 0) {
            xpReward = 0;
            setHealth(0.0F);
            return true;
        }
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC)) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            amount *= 0.25F;
        }
        if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            amount *= 0.5F;
        }
        if (amount > 50.0F) {
            amount = 50.0F + (amount - 50.0F) * 0.25F;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return HbmSoundEvents.ENTITY_CYBERCRAB.get();
    }

    @Override
    protected void tickDeath() {
        // Literal EntityTankbot#onDeathUpdate timing: sound at -30, gas flame
        // every tick through -5, then the small non-terrain explosion/effect.
        if (deathTime == -30) {
            level().playSound(null, blockPosition(), HbmSoundEvents.ENTITY_CHOPPER_DAMAGE.get(),
                    SoundSource.HOSTILE, 10.0F, 1.0F);
        }
        if (deathTime >= -30 && level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(HbmParticleTypes.GAS_FLARE_FLAME.get(),
                    getX(), getY() + 1.0D, getZ(), 1,
                    random.nextGaussian(), 0.4D, random.nextGaussian(), 0.0D);
        }
        if (deathTime == -5 && level() instanceof ServerLevel) {
            level().explode(this, getX(), getY(), getZ(), 5.0F, true, Level.ExplosionInteraction.NONE);
            ProjectileUtil.sendSmallExplosionEffect(level(), position(), 10, 2.0F, 0.5F);
            discard();
        }
        super.tickDeath();
    }

    @Override
    public void tick() {
        super.tick();
        turretYawO = turretYaw;
        Entity target = level().getEntity(entityData.get(TARGET_ID));
        if (target != null) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            float wanted = (float) (Math.atan2(dz, dx) * Mth.RAD_TO_DEG - 90.0D);
            turretYaw += Mth.wrapDegrees(wanted - turretYaw) * 0.1F;
        }
        // EntityTankbot#onUpdate only permitted a one-degree chassis turn
        // toward its head each tick; it did not snap a walking tank to target.
        float yawDelta = Mth.wrapDegrees(getYHeadRot() - getYRot());
        setYRot(getYRot() + Mth.clamp(yawDelta, -1.0F, 1.0F));
    }

    public float turretYaw(float partialTick) {
        return Mth.rotLerp(partialTick, turretYawO, turretYaw);
    }

    private void fireRocket(LivingEntity target) {
        Vec3 origin = position().add(0.0D, 3.0D, 0.0D);
        Vec3 aim = target.position().add(0.0D, target.getEyeHeight(), 0.0D).subtract(position().add(0.0D, 10.0D, 0.0D));
        double distance = aim.length();
        if (distance < 1.0E-7D) return;
        Vec3 normalized = aim.scale(1.0D / distance);
        StandardAmmoItem.StandardAmmoType ammunition = getHealth() < 30.0F
                ? StandardAmmoItem.StandardAmmoType.ROCKET_INC
                : StandardAmmoItem.StandardAmmoType.ROCKET_HEAT;
        LegacyBulletEntity rocket = new LegacyBulletEntity(level(), origin.x, origin.y, origin.z,
                normalized, ammunition, 4.0F, this, 0.01F);
        rocket.setDeltaMovement(normalized.x * 0.5D, normalized.y * 0.1D, normalized.z * 0.5D);
        level().addFreshEntity(rocket);
    }

    private void fireExplosiveBarrage(LivingEntity target) {
        Vec3 origin = position().add(0.0D, 3.0D, 0.0D);
        Vec3 aim = target.position().add(0.0D, target.getEyeHeight(), 0.0D).subtract(position().add(0.0D, 10.0D, 0.0D));
        double distance = aim.length();
        if (distance < 1.0E-7D) return;
        Vec3 normalized = aim.scale(1.0D / distance);
        for (int index = 0; index < 8; index++) {
            LegacyBulletEntity shell = new LegacyBulletEntity(level(), origin.x, origin.y, origin.z,
                    normalized, StandardAmmoItem.StandardAmmoType.TANKBOT_G12_EXPLOSIVE,
                    4.0F, this, 0.01F);
            double velocity = 0.2D + random.nextDouble() * 0.5D;
            shell.setDeltaMovement(normalized.x * velocity, normalized.y * 0.1D, normalized.z * velocity);
            level().addFreshEntity(shell);
        }
    }

    private static final class StepTowardsTargetGoal extends Goal {
        private final LegacyTankbotEntity owner;
        private final double stepDistance;
        private final double speed;
        private final int cooldown;
        private final double minDistance;
        private int timer;

        private StepTowardsTargetGoal(LegacyTankbotEntity owner, double stepDistance, double speed,
                                      int cooldown, double minDistance) {
            this.owner = owner;
            this.stepDistance = stepDistance;
            this.speed = speed;
            this.cooldown = cooldown;
            this.minDistance = minDistance;
            // Source used setMutexBits(0): movement is deliberately shared
            // with the cannon and wandering goals.
        }

        @Override public boolean canUse() { return true; }
        @Override public boolean canContinueToUse() { return true; }
        @Override public void start() { timer = 0; }

        @Override
        public void tick() {
            if (timer-- > 0) return;
            LivingEntity target = owner.getTarget();
            if (target != null && target.isAlive()) {
                double dx = target.getX() - owner.getX();
                double dz = target.getZ() - owner.getZ();
                double distance = Math.sqrt(dx * dx + dz * dz);
                owner.playSound(HbmSoundEvents.ENTITY_BEEP.get(), 1.0F, 1.0F);
                if (distance > minDistance) {
                    owner.getNavigation().moveTo(owner.getX() + dx / distance * stepDistance,
                            owner.getY(), owner.getZ() + dz / distance * stepDistance, speed);
                }
            } else {
                owner.getNavigation().moveTo(Mth.floor(owner.getX()) + owner.random.nextInt(10) - 5,
                        Mth.floor(owner.getY()), Mth.floor(owner.getZ()) + owner.random.nextInt(10) - 5, speed);
            }
            timer = cooldown;
        }
    }

    private static final class TankCannonGoal extends Goal {
        private final LegacyTankbotEntity owner;
        private int attackTimer = 2;
        private int reloadTimer = 30;

        private TankCannonGoal(LegacyTankbotEntity owner) {
            this.owner = owner;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = owner.getTarget();
            return target != null && target.isAlive() && owner.distanceTo(target) > 2.0D && owner.distanceTo(target) < 50.0D;
        }

        @Override public boolean canContinueToUse() { return canUse() || !owner.getNavigation().isDone(); }

        @Override
        public void tick() {
            LivingEntity target = owner.getTarget();
            if (target == null) return;
            if (--attackTimer <= 0) {
                if (owner.distanceTo(target) > 10.0D && reloadTimer <= 0) {
                    if (owner.distanceTo(target) > 30.0D) owner.fireRocket(target);
                    else owner.fireExplosiveBarrage(target);
                    owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                            HbmSoundEvents.TURRET_JEREMY_FIRE.get(), SoundSource.HOSTILE, 25.0F, 1.0F);
                    reloadTimer = 30;
                } else if (reloadTimer > 0) {
                    reloadTimer--;
                    if (reloadTimer == 20) {
                        owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                                HbmSoundEvents.TURRET_JEREMY_RELOAD.get(), SoundSource.HOSTILE, 3.0F, 1.0F);
                    }
                }
                attackTimer = 2;
            }
        }
    }
}

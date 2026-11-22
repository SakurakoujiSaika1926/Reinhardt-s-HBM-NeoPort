package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.item.StandardAmmoItem;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownEgg;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Exact Thatmo {@code EntityWarBehemoth} combat envelope and resistances. */
public final class LegacyWarBehemothEntity extends Monster {
    private static final EntityDataAccessor<Integer> TARGET_ID = SynchedEntityData.defineId(
            LegacyWarBehemothEntity.class, EntityDataSerializers.INT);
    private float cannonPitch;
    private float cannonPitchO;

    public LegacyWarBehemothEntity(EntityType<? extends LegacyWarBehemothEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanFloat(false);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D)
                .add(Attributes.FOLLOW_RANGE, 50.0D)
                .add(Attributes.ATTACK_DAMAGE, 15.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.STEP_HEIGHT, 5.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TARGET_ID, 0);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 0, true, false, null));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class,
                0, true, true, entity -> !(entity instanceof LegacyWarBehemothEntity)));
        goalSelector.addGoal(3, new StepTowardsTargetGoal(this));
        goalSelector.addGoal(4, new BehemothGunGoal(this));
        targetSelector.addGoal(5, new HurtByTargetGoal(this));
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
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof ThrownEgg && random.nextInt(10) == 0) {
            xpReward = 0;
            setHealth(0.0F);
            return true;
        }
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC)) return false;
        if (source.is(DamageTypeTags.IS_PROJECTILE)) amount *= 0.25F;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) amount *= 0.5F;
        if (amount > 50.0F) amount = 50.0F + (amount - 50.0F) * 0.25F;
        return super.hurt(source, amount);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return HbmSoundEvents.ENTITY_CYBERCRAB.get(); }
    @Override protected SoundEvent getDeathSound() { return HbmSoundEvents.ENTITY_CYBERCRAB.get(); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            // EntityWarBehemoth applied this in addition to normal gravity.
            setDeltaMovement(getDeltaMovement().add(0.0D, -0.10D, 0.0D));
        }
        cannonPitchO = cannonPitch;
        Entity target = level().getEntity(entityData.get(TARGET_ID));
        if (target != null) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            double dy = (target.getY() - target.getEyeHeight()) - (getY() + getEyeHeight());
            float wanted = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
            cannonPitch += Mth.wrapDegrees(wanted - cannonPitch) * 0.1F;
        }
    }

    public float cannonPitch(float partialTick) {
        return Mth.lerp(partialTick, cannonPitchO, cannonPitch);
    }

    private void fireGatling(LivingEntity target) {
        double xOffset = Math.cos(Math.toRadians(getYRot())) * 1.5D;
        double zOffset = Math.sin(Math.toRadians(getYRot())) * 1.5D;
        Vec3 origin = new Vec3(getX() + xOffset, getY() + 10.0D, getZ() + zOffset);
        Vec3 direction = target.position().add(0.0D, target.getEyeHeight(), 0.0D).subtract(origin).normalize();
        LegacyBulletEntity bullet = new LegacyBulletEntity(level(), origin.x, origin.y, origin.z,
                direction, StandardAmmoItem.StandardAmmoType.R762_AP, 0.5F, this, 0.01F);
        bullet.setDeltaMovement(direction.scale(0.5D));
        level().addFreshEntity(bullet);
        playSound(HbmSoundEvents.WEAPON_CAL_SHOOT.get(), 15.0F, 1.0F);
    }

    private void fireChlorineShell(LivingEntity target) {
        Vec3 horizontal = new Vec3(target.getX() - getX(), 0.0D, target.getZ() - getZ());
        Vec3 heading = new Vec3(horizontal.x * 0.05D, (0.5D + random.nextDouble() * 0.5D) * 6.0D,
                horizontal.z * 0.05D).normalize().scale(5.0D);
        // The source's setTarget call intentionally supplied X, Z, Y.  The
        // target coordinate order is part of the old chlorine shell flight.
        LegacyArtilleryShellEntity shell = new LegacyArtilleryShellEntity(level(),
                position().add(0.0D, 14.0D, 0.0D), heading, 9,
                new Vec3(target.getX(), target.getZ(), target.getY()), false);
        level().addFreshEntity(shell);
        level().playSound(null, getX(), getY(), getZ(), HbmSoundEvents.TURRET_JEREMY_FIRE.get(),
                SoundSource.HOSTILE, 25.0F, 1.0F);
    }

    private static final class StepTowardsTargetGoal extends Goal {
        private final LegacyWarBehemothEntity owner;
        private int timer;
        private StepTowardsTargetGoal(LegacyWarBehemothEntity owner) { this.owner = owner; }
        @Override public boolean canUse() { return true; }
        @Override public boolean canContinueToUse() { return true; }
        @Override public void start() { timer = 0; }
        @Override public void tick() {
            if (timer-- > 0) return;
            LivingEntity target = owner.getTarget();
            if (target != null && target.isAlive()) {
                double dx = target.getX() - owner.getX();
                double dz = target.getZ() - owner.getZ();
                double distance = Math.sqrt(dx * dx + dz * dz);
                owner.playSound(HbmSoundEvents.ENTITY_BEEP.get(), 1.0F, 1.0F);
                if (distance > 0.6D) owner.getNavigation().moveTo(owner.getX() + dx / distance * 50.0D,
                        owner.getY(), owner.getZ() + dz / distance * 50.0D, 0.3D);
            } else {
                owner.getNavigation().moveTo(Mth.floor(owner.getX()) + owner.random.nextInt(10) - 5,
                        Mth.floor(owner.getY()), Mth.floor(owner.getZ()) + owner.random.nextInt(10) - 5, 0.3D);
            }
            timer = 60;
        }
    }

    private static final class BehemothGunGoal extends Goal {
        private final LegacyWarBehemothEntity owner;
        private int attackTimer = 3;
        private int reloadTimer = 30;
        private BehemothGunGoal(LegacyWarBehemothEntity owner) { this.owner = owner; }
        @Override public boolean canUse() {
            LivingEntity target = owner.getTarget();
            return target != null && target.isAlive() && owner.distanceTo(target) > 2.0D && owner.distanceTo(target) < 50.0D;
        }
        @Override public boolean canContinueToUse() { return canUse() || !owner.getNavigation().isDone(); }
        @Override public void tick() {
            LivingEntity target = owner.getTarget();
            if (target == null || --attackTimer > 0) return;
            if (owner.distanceTo(target) > 35.0D) {
                if (reloadTimer <= 0) {
                    owner.fireChlorineShell(target);
                    reloadTimer = 30;
                } else {
                    reloadTimer--;
                }
            } else {
                owner.fireGatling(target);
            }
            owner.setYRot(owner.getYHeadRot());
            attackTimer = 3;
        }
    }
}

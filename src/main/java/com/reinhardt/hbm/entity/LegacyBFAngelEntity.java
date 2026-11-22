package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.item.StandardAmmoItem;
import com.reinhardt.hbm.worldgen.dimension.CelestialInvasionSavedData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Aerospace branch EntityBFAngel combat loop and boss encounter state. */
public final class LegacyBFAngelEntity extends Monster {
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("entity.reinhardtshbm.entity_ntm_bfa"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private final List<LivingEntity> secondaries = new ArrayList<>();
    @Nullable private LivingEntity target;
    private int scanCooldown;
    private int courseChangeCooldown;
    private int hurtCooldown;
    private int gatlingCharge;
    private boolean chargingGatling;
    private int aoeCooldown;
    private final Vec3[] strikePositions = new Vec3[3];
    private final int[] strikeTimers = new int[3];
    private final boolean[] strikeArmed = new boolean[3];
    private Vec3 waypoint = Vec3.ZERO;
    private double lockedX;
    private double lockedY;
    private double lockedZ;

    public LegacyBFAngelEntity(EntityType<? extends LegacyBFAngelEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10_000.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.6D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (hurtCooldown > 0) return false;
        boolean damaged = super.hurt(source, amount);
        if (damaged) hurtCooldown = 5;
        return damaged;
    }

    @Override
    public void tick() {
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setNoGravity(true);
        if (level().isClientSide || isDeadOrDying()) return;
        if (level().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            discard();
            return;
        }
        if (hurtCooldown > 0) hurtCooldown--;
        if (scanCooldown > 0) scanCooldown--;
        if (courseChangeCooldown > 0) courseChangeCooldown--;
        if (target != null && !target.isAlive()) target = null;

        if (scanCooldown <= 0) scanTargets();
        if (target != null) {
            tickGatling();
            tickRocketBarrage();
            tickStrikeWarnings();
            tickFlight();
        } else {
            chargingGatling = false;
            gatlingCharge = 0;
            setDeltaMovement(Vec3.ZERO);
        }
        if (random.nextInt(50) == 0 && level() instanceof ServerLevel server) {
            server.sendParticles(com.reinhardt.hbm.registry.HbmParticleTypes.TAU_SPARK.get(),
                    getX() + random.nextGaussian() * 2.0D, getY() + random.nextGaussian(),
                    getZ() + random.nextGaussian() * 2.0D, 3, 0.0D, 0.0D, 0.0D, 0.02D);
        }
        bossEvent.setProgress(Math.max(0.0F, getHealth() / getMaxHealth()));
    }

    private void scanTargets() {
        secondaries.clear();
        List<LivingEntity> candidates = level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(100.0D, 50.0D, 100.0D), this::canTarget);
        target = candidates.stream().filter(Player.class::isInstance)
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        for (LivingEntity candidate : candidates) {
            if (candidate != target && distanceToSqr(candidate) < 10_000.0D && hasLineOfSight(candidate)) {
                secondaries.add(candidate);
            }
        }
        if (target == null && !secondaries.isEmpty()) {
            target = secondaries.get(random.nextInt(secondaries.size()));
        }
        scanCooldown = 50;
    }

    private boolean canTarget(LivingEntity candidate) {
        if (!candidate.isAlive() || candidate == this) return false;
        if (candidate instanceof Player player && (player.isCreative() || player.isSpectator() || player.isInvisible())) {
            return false;
        }
        return true;
    }

    private void tickGatling() {
        if (tickCount % 300 >= 200 || target == null || !(level() instanceof ServerLevel server)) return;
        if (!chargingGatling) {
            chargingGatling = true;
            gatlingCharge = 70;
        } else {
            if (gatlingCharge > 10) {
                lockedX = target.getX();
                lockedY = target.getY();
                lockedZ = target.getZ();
            }
            gatlingCharge--;
            if (gatlingCharge == 30) {
                server.playSound(null, getX(), getY(), getZ(), HbmSoundEvents.ENTITY_UFO_BEAM.get(),
                        SoundSource.HOSTILE, 10.0F, 1.0F);
            }
            if (gatlingCharge <= 0) {
                LegacyEntityBeamAttack.fire(server, this, position().add(-1.0D, 4.0D, 0.0D),
                        new Vec3(lockedX, lockedY, lockedZ), 250.0D, 8.0F, false);
                chargingGatling = false;
                gatlingCharge = 0;
            }
        }
    }

    private void tickRocketBarrage() {
        if (tickCount % 300 < 200 || !(level() instanceof ServerLevel server)) return;
        LivingEntity volleyTarget = target;
        if (!secondaries.isEmpty() && tickCount % 20 == 0) {
            LivingEntity candidate = secondaries.get(random.nextInt(secondaries.size()));
            if (candidate.isAlive()) volleyTarget = candidate;
        } else if (tickCount % 4 == 2 && target != null) {
            volleyTarget = target;
        } else {
            return;
        }
        Vec3 origin = position().add(0.0D, 0.5D, 0.0D);
        Vec3 heading = volleyTarget.position().add(0.0D, volleyTarget.getBbHeight() * 0.5D, 0.0D)
                .subtract(origin).normalize();
        LegacyBulletEntity bolt = new LegacyBulletEntity(server, origin.x, origin.y, origin.z,
                heading, StandardAmmoItem.StandardAmmoType.FLAME_DIESEL, 0.5F, this, 0.0F);
        bolt.setBalefire(true);
        bolt.setNoProjectileGravity(true);
        server.addFreshEntity(bolt);
        playSound(HbmSoundEvents.TURRET_RICHARD_FIRE.get(), 5.0F, 1.0F);
    }

    private void tickStrikeWarnings() {
        if (aoeCooldown <= 0 && noArmedStrikes()) {
            for (int index = 0; index < 3; index++) {
                strikePositions[index] = target.position().add(
                        (random.nextDouble() - 0.5D) * 12.0D, 0.0D,
                        (random.nextDouble() - 0.5D) * 12.0D);
                strikeTimers[index] = -index * 4;
                strikeArmed[index] = true;
            }
            aoeCooldown = 200;
        }
        for (int index = 0; index < 3; index++) {
            if (!strikeArmed[index]) continue;
            int timer = ++strikeTimers[index];
            Vec3 strike = strikePositions[index];
            if (timer >= 0 && timer < 60 && timer % 5 == 0 && level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.CRIT, strike.x, strike.y, strike.z,
                        35, 0.5D, 0.5D, 0.5D, 0.2D);
                server.playSound(null, strike.x, strike.y, strike.z,
                        HbmSoundEvents.TURRET_SENTRY_LOCKON.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
            }
            if (timer >= 60) {
                if (level() instanceof ServerLevel server) {
                    LegacyEntityBeamAttack.fire(server, this,
                            strike.add(0.0D, 40.0D, 0.0D), strike, 250.0D, 6.0F, false);
                }
                strikeArmed[index] = false;
            }
        }
        if (aoeCooldown > 0) aoeCooldown--;
    }

    private boolean noArmedStrikes() {
        for (boolean armed : strikeArmed) if (armed) return false;
        return true;
    }

    private void tickFlight() {
        if (courseChangeCooldown <= 0) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = 15.0D + random.nextInt(10);
            waypoint = new Vec3(target.getX() + Math.cos(angle) * radius,
                    target.getY() + 5.0D + random.nextInt(5),
                    target.getZ() + Math.sin(angle) * radius);
            courseChangeCooldown = 85;
        }
        if (courseChangeCooldown <= 10) {
            Vec3 delta = waypoint.subtract(position());
            Vec3 motion = delta.normalize().scale(2.0D * courseChangeCooldown / 15.0D);
            setDeltaMovement(motion);
            move(net.minecraft.world.entity.MoverType.SELF, motion);
        }
        double dx = target.getX() - getX();
        double dy = target.getY() + target.getBbHeight() * 0.5D - (getY() + 1.0D);
        double dz = target.getZ() - getZ();
        float targetYaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) + 90.0F;
        setYRot(getYRot() + net.minecraft.util.Mth.wrapDegrees(targetYaw - getYRot()) * 0.15F);
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float targetPitch = (float) (-Math.atan2(dy, horizontal) * 180.0D / Math.PI);
        setXRot(getXRot() + (targetPitch - getXRot()) * 0.1F);
    }

    private void detonateAt(Vec3 position, double height, float damage) {
        if (level() instanceof ServerLevel server) {
            LegacyEntityBeamAttack.fire(server, this, position.add(0.0D, height, 0.0D),
                    position, 250.0D, damage, false);
        }
    }

    @Override
    protected void tickDeath() {
        setDeltaMovement(getDeltaMovement().add(0.0D, -0.05D, 0.0D));
        if (deathTime == 19 && level() instanceof ServerLevel server) {
            CelestialInvasionSavedData.start(server);
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5D, getZ(), 1,
                    0.0D, 0.0D, 0.0D, 0.0D);
            level().playSound(null, getX(), getY(), getZ(), HbmSoundEvents.WEAPON_MUKE_EXPLOSION.get(),
                    SoundSource.HOSTILE, 15.0F, 1.0F);
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                    com.reinhardt.hbm.ReinhardtsHBM.id("core_angel"))
                    .ifPresent(item -> spawnAtLocation(new ItemStack(item)));
            AABB nearby = getBoundingBox().inflate(200.0D);
            for (Player player : level().getEntitiesOfClass(Player.class, nearby)) {
                player.sendSystemMessage(Component.translatable("message.reinhardtshbm.invasion.stars_flicker")
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
        }
        super.tickDeath();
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
    public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("scanCooldown", scanCooldown);
        tag.putInt("courseChangeCooldown", courseChangeCooldown);
        tag.putInt("hurtCooldown", hurtCooldown);
        tag.putInt("gatlingCharge", gatlingCharge);
        tag.putBoolean("chargingGatling", chargingGatling);
        tag.putInt("aoeCooldown", aoeCooldown);
        tag.putDouble("waypointX", waypoint.x);
        tag.putDouble("waypointY", waypoint.y);
        tag.putDouble("waypointZ", waypoint.z);
        tag.putDouble("lockedX", lockedX);
        tag.putDouble("lockedY", lockedY);
        tag.putDouble("lockedZ", lockedZ);
        for (int index = 0; index < 3; index++) {
            tag.putInt("strikeTimer" + index, strikeTimers[index]);
            tag.putBoolean("strikeArmed" + index, strikeArmed[index]);
            Vec3 strike = strikePositions[index];
            if (strike != null) {
                tag.putDouble("strikeX" + index, strike.x);
                tag.putDouble("strikeY" + index, strike.y);
                tag.putDouble("strikeZ" + index, strike.z);
            }
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        scanCooldown = tag.getInt("scanCooldown");
        courseChangeCooldown = tag.getInt("courseChangeCooldown");
        hurtCooldown = tag.getInt("hurtCooldown");
        gatlingCharge = tag.getInt("gatlingCharge");
        chargingGatling = tag.getBoolean("chargingGatling");
        aoeCooldown = tag.getInt("aoeCooldown");
        waypoint = new Vec3(tag.getDouble("waypointX"), tag.getDouble("waypointY"), tag.getDouble("waypointZ"));
        lockedX = tag.getDouble("lockedX");
        lockedY = tag.getDouble("lockedY");
        lockedZ = tag.getDouble("lockedZ");
        for (int index = 0; index < 3; index++) {
            strikeTimers[index] = tag.getInt("strikeTimer" + index);
            strikeArmed[index] = tag.getBoolean("strikeArmed" + index);
            if (tag.contains("strikeX" + index)) {
                strikePositions[index] = new Vec3(tag.getDouble("strikeX" + index),
                        tag.getDouble("strikeY" + index), tag.getDouble("strikeZ" + index));
            }
        }
    }
}

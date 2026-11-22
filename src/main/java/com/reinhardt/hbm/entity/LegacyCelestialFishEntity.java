package com.reinhardt.hbm.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Shared movement code from the 1.7.10 {@code EntityFish} superclass.
 *
 * <p>The source did not use the vanilla squid controller: every fish chose a
 * point in a 20×8×20 volume every 200 ticks and added its own tiny, noisy
 * impulse towards it.  Keeping that controller here is important because it
 * is what made the Laythe fauna school through open water rather than merely
 * bob in place.</p>
 */
public abstract class LegacyCelestialFishEntity extends WaterAnimal {
    private Vec3 swimTarget = Vec3.ZERO;

    protected LegacyCelestialFishEntity(EntityType<? extends LegacyCelestialFishEntity> type, Level level) {
        super(type, level);
        swimTarget = position();
        getNavigation().setCanFloat(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // EntityFish explicitly set max health to 15 and follow range to 10.
        return WaterAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 15.0D)
                .add(Attributes.FOLLOW_RANGE, 10.0D);
    }

    @Override
    protected void registerGoals() {
        // These are the two non-movement goals from EntityFish.  Movement is
        // deliberately handled by tick()/travel(), as in the source class.
        goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, watchDistance()));
        goalSelector.addGoal(1, new RandomLookAroundGoal(this));
    }

    protected abstract float watchDistance();

    @Override
    public void tick() {
        super.tick();
        if (isInWater()) {
            updateSwimTarget();
            moveTowardsTarget();
        } else {
            // Literal EntityFish#updateAITasks land flop behaviour.
            setXRot(getXRot() + 0.2F);
            setYRot(0.0F);
            if (onGround()) {
                setDeltaMovement(getDeltaMovement().add(
                        0.4D * random.nextDouble() - 0.4D * random.nextDouble(),
                        0.0D,
                        0.4D * random.nextDouble() - 0.4D * random.nextDouble()));
            }
        }
    }

    @Override
    public void travel(Vec3 ignored) {
        if (!isInWater()) {
            super.travel(ignored);
            return;
        }

        // EntityFish#moveEntityWithHeading: it used the accumulated velocity
        // directly and only damped vertical motion before the move.
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(motion.x, motion.y * 0.8D, motion.z);
        move(MoverType.SELF, getDeltaMovement());
    }

    protected final int legacyLootingLevel(ServerLevel level) {
        if (getLastHurtByMob() == null || getLastHurtByMob().getMainHandItem().isEmpty()) {
            return 0;
        }
        return EnchantmentHelper.getItemEnchantmentLevel(
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.LOOTING),
                getLastHurtByMob().getMainHandItem());
    }

    protected final void dropWaterMobItem(ServerLevel level, net.minecraft.world.item.Item item) {
        // EntityWaterMob#dropFewItems, including its intentionally possible
        // zero-drop result and the independently rolled looting bonus.
        int count = random.nextInt(3) + random.nextInt(1 + legacyLootingLevel(level));
        for (int index = 0; index < count; index++) {
            spawnAtLocation(item);
        }
    }

    private void updateSwimTarget() {
        if (random.nextInt(200) != 0) {
            return;
        }
        double targetX = getX() + (random.nextDouble() - 0.5D) * 20.0D;
        double targetY = Math.clamp(getY() + (random.nextDouble() - 0.5D) * 8.0D,
                level().getMinBuildHeight(), level().getMaxBuildHeight() - 1);
        double targetZ = getZ() + (random.nextDouble() - 0.5D) * 20.0D;
        swimTarget = new Vec3(targetX, targetY, targetZ);
    }

    private void moveTowardsTarget() {
        Vec3 delta = swimTarget.subtract(position());
        double distance = delta.length();
        if (distance < 1.0E-7D) {
            return;
        }

        Vec3 direction = delta.scale(1.0D / distance);
        setDeltaMovement(getDeltaMovement().add(
                direction.x * 0.01D + (random.nextDouble() - 0.5D) * 0.02D,
                direction.y * 0.01D + (random.nextDouble() - 0.5D) * 0.02D,
                direction.z * 0.01D + (random.nextDouble() - 0.5D) * 0.02D));

        // EntityFish's private updateRotation(float, float, float).
        float targetYaw = (float) (Math.atan2(direction.z, direction.x) * 180.0D / Math.PI) - 90.0F;
        float targetPitch = (float) -Math.toDegrees(Math.atan2(direction.y,
                Math.sqrt(direction.x * direction.x + direction.z * direction.z)));
        setYRot(approachRotation(getYRot(), targetYaw, 10.0F));
        setXRot(approachRotation(getXRot(), targetPitch, 10.0F));
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    private static float approachRotation(float current, float target, float maximum) {
        float delta = net.minecraft.util.Mth.wrapDegrees(target - current);
        return current + Math.clamp(delta, -maximum, maximum);
    }
}

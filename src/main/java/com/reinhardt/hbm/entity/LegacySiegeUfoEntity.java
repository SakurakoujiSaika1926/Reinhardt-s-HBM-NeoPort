package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Aerospace-only Siege UFO (entity_meme_ufo) port. */
public final class LegacySiegeUfoEntity extends LegacySiegeUfoBaseEntity {
    private static final int MAX_LIFETIME = 60 * 2 * 20;
    private int attackCooldown;
    private int lifetime;
    private boolean retreating;
    private Vec3 lastTarget = Vec3.ZERO;

    public LegacySiegeUfoEntity(EntityType<? extends LegacySiegeUfoEntity> type, Level level) {
        super(type, level);
        setTier(SiegeTier.CLAY);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return LegacySiegeUfoBaseEntity.createAttributes();
    }

    @Override
    protected void onTierChanged(SiegeTier tier) {
        setTierHealth(0.25D);
    }

    @Override
    protected boolean isRetreating() {
        return retreating;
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
        if (!retreating && target != null) {
            if (lastTarget.equals(Vec3.ZERO) || random.nextInt(10) == 0) {
                lastTarget = target.position().add(0.0D, target.getBbHeight(), 0.0D);
            }
            if (attackCooldown <= 0 && level() instanceof ServerLevel server) {
                attackCooldown = 20 + random.nextInt(25);
                LegacyEntityBeamAttack.fire(server, this,
                        position(), lastTarget, 250.0D, 8.0F, false);
            }
        }
    }

    @Override
    protected double movementSpeed() {
        double speed = target == null ? 0.5D : 1.0D + getAttributeValue(Attributes.MOVEMENT_SPEED);
        return retreating ? speed * 2.0D : speed;
    }

    @Override
    protected int scanRange() {
        return 50;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        addTierToTag(tag);
        tag.putInt("lifetime", lifetime);
        tag.putBoolean("isRetreating", retreating);
        tag.putInt("attackCooldown", attackCooldown);
        tag.putDouble("lastTargetX", lastTarget.x);
        tag.putDouble("lastTargetY", lastTarget.y);
        tag.putDouble("lastTargetZ", lastTarget.z);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        readTierFromTag(tag);
        lifetime = tag.getInt("lifetime");
        retreating = tag.getBoolean("isRetreating");
        attackCooldown = tag.getInt("attackCooldown");
        lastTarget = new Vec3(tag.getDouble("lastTargetX"), tag.getDouble("lastTargetY"), tag.getDouble("lastTargetZ"));
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, net.minecraft.world.damagesource.DamageSource source,
                                       boolean recentlyHit) {
        for (ItemStack drop : tier().drops()) {
            if (!drop.isEmpty()) spawnAtLocation(drop);
        }
    }
}

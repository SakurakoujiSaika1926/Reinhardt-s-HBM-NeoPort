package com.reinhardt.hbm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Persistent visual counterpart of 1.7.10 EntityCloudTom. */
public final class LegacyTomCloudEntity extends Entity {
    private static final EntityDataAccessor<Integer> MAX_AGE =
            SynchedEntityData.defineId(LegacyTomCloudEntity.class, EntityDataSerializers.INT);

    public LegacyTomCloudEntity(EntityType<? extends LegacyTomCloudEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerLevel level, double x, double y, double z, int maxAge) {
        LegacyTomCloudEntity cloud = new LegacyTomCloudEntity(
                com.reinhardt.hbm.registry.HbmEntityTypes.LEGACY_TOM_CLOUD.get(), level);
        cloud.setPos(x, y, z);
        cloud.entityData.set(MAX_AGE, Math.max(1, maxAge));
        level.addFreshEntity(cloud);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MAX_AGE, 500);
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount >= entityData.get(MAX_AGE)) {
            discard();
        }
    }

    public float age(float partialTick) {
        return Math.min(entityData.get(MAX_AGE), tickCount + partialTick);
    }

    public int maxAge() {
        return entityData.get(MAX_AGE);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("maxAge", entityData.get(MAX_AGE));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(MAX_AGE, Math.max(1, tag.getInt("maxAge")));
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return true; }
}

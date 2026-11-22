package com.reinhardt.hbm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** 1.7.10 EntitySifterEel, including its six original cosmetic variants. */
public final class LegacySifterEelEntity extends LegacyCelestialFishEntity {
    public enum Variant { PLAIN, FAST, EXOTIC, PHASED, ELEMENTAL, PERFECT }

    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(
            LegacySifterEelEntity.class, EntityDataSerializers.BYTE);

    public LegacySifterEelEntity(EntityType<? extends LegacySifterEelEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            setVariant(Variant.values()[random.nextInt(Variant.values().length)]);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, (byte) 0);
    }

    public Variant getVariant() {
        int index = entityData.get(VARIANT);
        Variant[] variants = Variant.values();
        return variants[Math.floorMod(index, variants.length)];
    }

    public void setVariant(Variant variant) {
        entityData.set(VARIANT, (byte) variant.ordinal());
    }

    @Override
    protected float watchDistance() {
        return 8.0F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        // EntityFish inherited EntityWaterMob's pre-flattening fish drop.
        dropWaterMobItem(level, Items.COD);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("LegacyVariant", (byte) getVariant().ordinal());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("LegacyVariant")) {
            setVariant(Variant.values()[Math.floorMod(tag.getByte("LegacyVariant"), Variant.values().length)]);
        }
    }
}

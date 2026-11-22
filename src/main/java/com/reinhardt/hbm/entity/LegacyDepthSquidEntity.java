package com.reinhardt.hbm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.level.Level;

/** 1.7.10 EntityDepthSquid; vanilla squid logic plus the seven source skins. */
public final class LegacyDepthSquidEntity extends Squid {
    public enum Variant { AQUA, BLACK, ORANGE, OURPLE, RED, SILVER, VICIOUS }

    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(
            LegacyDepthSquidEntity.class, EntityDataSerializers.BYTE);

    public LegacyDepthSquidEntity(EntityType<? extends LegacyDepthSquidEntity> type, Level level) {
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
        Variant[] variants = Variant.values();
        return variants[Math.floorMod(entityData.get(VARIANT), variants.length)];
    }

    private void setVariant(Variant variant) {
        entityData.set(VARIANT, (byte) variant.ordinal());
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

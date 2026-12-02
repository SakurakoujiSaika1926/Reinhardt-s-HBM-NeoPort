package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.loot.HbmLootTables;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Laythe's 1.7.10 machine-parts fish. */
public final class LegacyScrapFishEntity extends LegacyCelestialFishEntity {
    public enum Variant { STEEL, ALUMINIUM, ISOTOPE, CADMIUM, TECH, BLOOD, HORROR }

    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(
            LegacyScrapFishEntity.class, EntityDataSerializers.BYTE);

    public LegacyScrapFishEntity(EntityType<? extends LegacyScrapFishEntity> type, Level level) {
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
    protected float watchDistance() {
        return 4.0F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        // Directly mirrors ItemPool.getPool(POOL_MACHINE_PARTS) and its count.
        int count = random.nextInt(3 + legacyLootingLevel(level)) + 1;
        for (int index = 0; index < count; index++) {
            ItemStack stack = HbmLootTables.randomStack(level, position(), "POOL_MACHINE_PARTS", random);
            if (!stack.isEmpty()) {
                spawnAtLocation(stack.copy());
            }
        }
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

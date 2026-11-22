package com.reinhardt.hbm.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The seafloor-walking 1.7.10 Scuttlecrab. */
public final class LegacyScuttlecrabEntity extends WaterAnimal {
    public enum Variant { TROPICAL, CLAYINFUSED }

    private static final EntityDataAccessor<Byte> VARIANT = SynchedEntityData.defineId(
            LegacyScuttlecrabEntity.class, EntityDataSerializers.BYTE);
    private float crabDirection = 1.0F;
    private int switchTimer;

    public LegacyScuttlecrabEntity(EntityType<? extends LegacyScuttlecrabEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            setVariant(random.nextInt(8) == 0 ? Variant.CLAYINFUSED : Variant.TROPICAL);
        }
        getNavigation().setCanFloat(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        // EntityWaterMob's unmodified 1.7.10 baseline.
        return WaterAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0D);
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
    public void tick() {
        super.tick();
        // EntityScuttlecrab#moveEntityWithHeading alternated the strafe axis
        // every 20–99 ticks.  The modern water locomotion uses its delta
        // vector, so apply that same sideways nudge before travel next tick.
        if (isInWater()) {
            if (--switchTimer <= 0) {
                crabDirection *= -1.0F;
                switchTimer = 20 + random.nextInt(80);
            }
            float radians = getYRot() * ((float) Math.PI / 180.0F);
            setDeltaMovement(getDeltaMovement().add(
                    Math.cos(radians) * 0.008D * crabDirection,
                    0.0D,
                    Math.sin(radians) * 0.008D * crabDirection));
        }
    }

    @Override
    public void travel(Vec3 ignored) {
        if (!isInWater()) {
            super.travel(ignored);
            return;
        }
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(motion.x, motion.y * 0.8D, motion.z);
        move(MoverType.SELF, getDeltaMovement());
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        int looting = 0;
        if (getLastHurtByMob() != null && !getLastHurtByMob().getMainHandItem().isEmpty()) {
            looting = EnchantmentHelper.getItemEnchantmentLevel(
                    level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.LOOTING), getLastHurtByMob().getMainHandItem());
        }
        int count = random.nextInt(3) + random.nextInt(1 + looting);
        for (int index = 0; index < count; index++) {
            spawnAtLocation(Items.CLAY_BALL);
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

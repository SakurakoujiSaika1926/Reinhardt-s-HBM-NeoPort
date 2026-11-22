package com.reinhardt.hbm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Non-persistent interaction/collision proxy used by tall legacy rockets. */
public final class RideableRocketDummyEntity extends Entity {
    private static final EntityDataAccessor<Integer> PARENT_ID =
            SynchedEntityData.defineId(RideableRocketDummyEntity.class, EntityDataSerializers.INT);
    @Nullable private RideableRocketEntity parent;

    public RideableRocketDummyEntity(EntityType<? extends RideableRocketDummyEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        setInvulnerable(true);
    }

    public RideableRocketDummyEntity(EntityType<? extends RideableRocketDummyEntity> type,
                                    Level level, RideableRocketEntity parent) {
        this(type, level);
        this.parent = parent;
        entityData.set(PARENT_ID, parent.getId());
        setPos(parent.getX(), parent.getY() + Math.max(0.0D, parent.getBbHeight() - 5.0D), parent.getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(PARENT_ID, 0);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(4.0F, 2.5F);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (parent == null && entityData.get(PARENT_ID) != 0) {
                Entity entity = level().getEntity(entityData.get(PARENT_ID));
                if (entity instanceof RideableRocketEntity rocket) parent = rocket;
            }
        } else if (parent == null || parent.isRemoved()) {
            discard();
            return;
        }
        if (parent != null && !parent.isRemoved()) {
            setPos(parent.getX(), parent.getY() + Math.max(0.0D, parent.getBbHeight() - 5.0D), parent.getZ());
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return parent == null ? InteractionResult.PASS : parent.interact(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return parent != null && parent.hurt(source, amount);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        // Source proxy explicitly refuses disk persistence.
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        discard();
    }

    @Override
    public boolean save(CompoundTag tag) {
        return false;
    }
}

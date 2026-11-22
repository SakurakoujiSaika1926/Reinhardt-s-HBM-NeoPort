package com.reinhardt.hbm.entity;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 1.7.10 EntityDepress port: a short-lived directional pressure impulse that
 * pulls entities on one side of the breach and pushes entities on the other.
 */
public final class DepressEntity extends Entity {
    private static final EntityDataAccessor<Byte> DIRECTION =
            SynchedEntityData.defineId(DepressEntity.class, EntityDataSerializers.BYTE);
    private static final double RANGE = 8.0D;
    private int timeToLive = 100;

    public DepressEntity(EntityType<? extends DepressEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    public DepressEntity(EntityType<? extends DepressEntity> type, Level level, Direction direction, int timeToLive) {
        this(type, level);
        setDirection(direction);
        this.timeToLive = Math.max(1, timeToLive);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DIRECTION, (byte) Direction.DOWN.get3DDataValue());
    }

    public void setDirection(Direction direction) {
        entityData.set(DIRECTION, (byte) direction.get3DDataValue());
    }

    private Direction direction() {
        return Direction.from3DDataValue(Byte.toUnsignedInt(entityData.get(DIRECTION)));
    }

    @Override
    public void tick() {
        super.tick();
        setNoGravity(true);
        noPhysics = true;
        if (level().isClientSide) {
            if (random.nextBoolean()) {
                Direction direction = direction();
                level().addParticle(ParticleTypes.PORTAL,
                        getX() + random.nextGaussian() * 0.25D,
                        getY() + random.nextGaussian() * 0.25D,
                        getZ() + random.nextGaussian() * 0.25D,
                        direction.getStepX() * 0.5D + random.nextGaussian() * 0.25D,
                        direction.getStepY() * 0.5D + random.nextGaussian() * 0.25D,
                        direction.getStepZ() * 0.5D + random.nextGaussian() * 0.25D);
            }
            return;
        }

        Direction direction = direction();
        AABB area = getBoundingBox().inflate(RANGE);
        for (Entity entity : level().getEntities(this, area, Entity::isAlive)) {
            // The old implementation excluded players carrying the legacy
            // gravity flag. That flag has no 1.21.1 counterpart, so other
            // entities retain the same unconditional pressure impulse.
            Vec3 towardCenter = position().subtract(entity.position());
            double distance = towardCenter.length();
            if (distance > RANGE || distance < 1.0E-8D) continue;
            boolean pull = switch (direction) {
                case UP -> entity.getY() < getY();
                case DOWN -> entity.getY() > getY();
                case EAST -> entity.getX() < getX();
                case WEST -> entity.getX() > getX();
                case SOUTH -> entity.getZ() < getZ();
                case NORTH -> entity.getZ() > getZ();
            };
            double impulse = pull ? 0.1D : -0.1D;
            entity.setDeltaMovement(entity.getDeltaMovement().add(towardCenter.scale(impulse / distance)));
            entity.hurtMarked = true;
        }
        if (--timeToLive <= 0) discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("ttl", timeToLive);
        tag.putByte("direction", entityData.get(DIRECTION));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        timeToLive = Math.max(1, tag.getInt("ttl"));
        entityData.set(DIRECTION, tag.getByte("direction"));
    }
}

package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Aerospace combat-pod carrier, including the delayed payload hatch sequence. */
public final class LegacyCombatDropPodEntity extends Entity {
    private static final EntityDataAccessor<Integer> COLOR =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HATCH_ONE =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HATCH_TWO =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> LANDED =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> YAW_JITTER =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH_JITTER =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ROLL_JITTER =
            SynchedEntityData.defineId(LegacyCombatDropPodEntity.class, EntityDataSerializers.FLOAT);

    private CompoundTag payload;
    private int amount;
    private int landingDelay = 40;
    private boolean landed;
    private boolean payloadReleased;

    public LegacyCombatDropPodEntity(EntityType<? extends LegacyCombatDropPodEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(false);
    }

    public LegacyCombatDropPodEntity(Level level, Vec3 position, CompoundTag payload, int amount, int color) {
        this(HbmEntityTypes.COMBAT_DROP_POD.get(), level);
        setPos(position);
        setPayload(payload, amount, color);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, 0);
        builder.define(HATCH_ONE, 0.0F);
        builder.define(HATCH_TWO, 0.0F);
        builder.define(LANDED, false);
        builder.define(YAW_JITTER, 0.0F);
        builder.define(PITCH_JITTER, 0.0F);
        builder.define(ROLL_JITTER, 0.0F);
    }

    public int color() { return entityData.get(COLOR); }
    public float hatchOne() { return entityData.get(HATCH_ONE); }
    public float hatchTwo() { return entityData.get(HATCH_TWO); }
    public float yawJitter() { return entityData.get(YAW_JITTER); }
    public float pitchJitter() { return entityData.get(PITCH_JITTER); }
    public float rollJitter() { return entityData.get(ROLL_JITTER); }
    public boolean landed() { return entityData.get(LANDED); }

    public void setPayload(CompoundTag entityData, int amount, int color) {
        payload = entityData == null ? null : entityData.copy();
        this.amount = Math.max(0, amount);
        this.entityData.set(COLOR, Math.max(0, Math.min(2, color)));
    }

    @Override
    public void tick() {
        super.tick();
        setNoGravity(true);
        if (!entityData.get(LANDED)) {
            if (level().isClientSide) {
                setPos(getX(), getY() - 4.0D, getZ());
            } else {
                tickDescent();
            }
            return;
        }
        if (level().isClientSide) return;
        if (landingDelay > 0) {
            landingDelay--;
            return;
        }
        entityData.set(HATCH_ONE, approach(entityData.get(HATCH_ONE), 90.0F));
        entityData.set(HATCH_TWO, approach(entityData.get(HATCH_TWO), -90.0F));
        if (!payloadReleased) releasePayload();
    }

    private void tickDescent() {
        for (int step = 0; step < 4; step++) {
            BlockPos obstruction = BlockPos.containing(getX() - 0.5D, getY() + 1.0D, getZ() - 0.5D);
            if (!level().getBlockState(obstruction).isAir()) {
                landed = true;
                entityData.set(LANDED, true);
                landingDelay = 40;
                setDeltaMovement(Vec3.ZERO);
                // BlockPos.getIdentity from the old renderer, preserving its
                // coordinate-seeded pose jitter rather than using a generic rotation.
                int seed = (obstruction.getY() + obstruction.getZ() * 27644437) * 27644437 + obstruction.getX();
                java.util.Random random = new java.util.Random(seed);
                entityData.set(YAW_JITTER, (float) (random.nextDouble() * 360.0D));
                entityData.set(PITCH_JITTER, (float) (random.nextDouble() * 8.0D));
                entityData.set(ROLL_JITTER, (float) (random.nextDouble() * 6.0D));
                setPos(obstruction.getX() + 0.5D, obstruction.getY() + 1.25D, obstruction.getZ() + 0.5D);
                level().playSound(null, getX(), getY(), getZ(), HbmSoundEvents.METAL_IMPACT.get(),
                        SoundSource.HOSTILE, 10.0F, 0.5F + random.nextFloat() * 0.5F);
                return;
            }
            setPos(getX(), getY() - 1.0D, getZ());
        }
        if (getY() < level().getMinBuildHeight() - 16.0D) discard();
    }

    private void releasePayload() {
        payloadReleased = true;
        if (payload != null && amount > 0 && level() instanceof ServerLevel server) {
            for (int index = 0; index < amount; index++) {
                Entity entity = loadPayloadEntity(server, payload);
                if (entity != null) {
                    if (index > 0) entity.setUUID(java.util.UUID.randomUUID());
                    entity.setPos(getX(), getY() - 0.25D, getZ());
                    server.addFreshEntity(entity);
                }
            }
        }
        amount = 0;
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.IRON_DOOR_OPEN,
                SoundSource.HOSTILE, 10.0F, 0.9F);
    }

    private static Entity loadPayloadEntity(ServerLevel level, CompoundTag tag) {
        if (!tag.contains("id", net.minecraft.nbt.Tag.TAG_STRING)) return null;
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(tag.getString("id"));
        if (id == null) return null;
        EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null) return null;
        Entity entity = type.create(level);
        if (entity == null) return null;
        entity.load(tag.copy());
        return entity;
    }

    private static float approach(float current, float target) {
        return current + (target - current) * 0.2F;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (payload != null) tag.put("payload", payload.copy());
        tag.putInt("amount", amount);
        tag.putInt("landingDelay", landingDelay);
        tag.putBoolean("landed", landed);
        tag.putBoolean("payloadReleased", payloadReleased);
        tag.putFloat("hatchOne", entityData.get(HATCH_ONE));
        tag.putFloat("hatchTwo", entityData.get(HATCH_TWO));
        tag.putFloat("yawJitter", entityData.get(YAW_JITTER));
        tag.putFloat("pitchJitter", entityData.get(PITCH_JITTER));
        tag.putFloat("rollJitter", entityData.get(ROLL_JITTER));
        tag.putInt("color", entityData.get(COLOR));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        payload = tag.contains("payload") ? tag.getCompound("payload").copy() : null;
        amount = Math.max(0, tag.getInt("amount"));
        landingDelay = Math.max(0, tag.getInt("landingDelay"));
        landed = tag.getBoolean("landed");
        entityData.set(LANDED, landed);
        payloadReleased = tag.getBoolean("payloadReleased");
        entityData.set(HATCH_ONE, tag.getFloat("hatchOne"));
        entityData.set(HATCH_TWO, tag.getFloat("hatchTwo"));
        entityData.set(YAW_JITTER, tag.getFloat("yawJitter"));
        entityData.set(PITCH_JITTER, tag.getFloat("pitchJitter"));
        entityData.set(ROLL_JITTER, tag.getFloat("rollJitter"));
        entityData.set(COLOR, Math.max(0, Math.min(2, tag.getInt("color"))));
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 250_000_000.0D;
    }
}

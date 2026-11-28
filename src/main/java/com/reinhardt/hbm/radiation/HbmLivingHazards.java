package com.reinhardt.hbm.radiation;

import com.mojang.serialization.Codec;
import com.reinhardt.hbm.network.PlayerInformPayload;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.integration.touhoulittlemaid.HbmTouhouLittleMaidCompat;
import com.reinhardt.hbm.registry.HbmDamageTypes;
import com.reinhardt.hbm.registry.HbmDataAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

public class HbmLivingHazards {
    public static final int MAX_ASBESTOS = 60 * 60 * 20;
    public static final int MAX_BLACK_LUNG = 2 * 60 * 60 * 20;

    public static final StreamCodec<RegistryFriendlyByteBuf, HbmLivingHazards> STREAM_CODEC = StreamCodec.of(
            (buffer, data) -> buffer.writeNbt(data.save()),
            buffer -> {
                HbmLivingHazards data = new HbmLivingHazards();
                data.load(buffer.readNbt());
                return data;
            }
    );

    public static final Codec<HbmLivingHazards> CODEC = CompoundTag.CODEC.xmap(
            tag -> {
                HbmLivingHazards data = new HbmLivingHazards();
                data.load(tag);
                return data;
            },
            HbmLivingHazards::save
    );

    private int asbestos;
    private int blackLung;
    private int fire;
    private int balefire;
    /** Legacy black-fire timer used by EntityFireLingering type BLACK. */
    private int blackFire;
    /** Mutable attachments only need an explicit setData call when their encoded state changed. */
    private transient boolean dirty;
    /**
     * Gas blocks and disease decay mutate this object every tick. Writing the
     * attachment back every tick dirties the entity (and its chunk) 20 times a
     * second, so unattended changes are committed at most once per second.
     */
    private transient long lastCommitAt = Long.MIN_VALUE;
    /** The legacy dust/asbestos warning toast is throttled to one per player per few seconds. */
    private transient long lastInformAt = Long.MIN_VALUE;
    private static final int COMMIT_INTERVAL_TICKS = 20;
    private static final int INFORM_INTERVAL_TICKS = 60;

    public static HbmLivingHazards get(LivingEntity entity) {
        return entity.getData(HbmDataAttachments.LIVING_HAZARDS);
    }

    public static void set(LivingEntity entity, HbmLivingHazards data) {
        if (!data.dirty) {
            return;
        }
        data.dirty = false;
        entity.setData(HbmDataAttachments.LIVING_HAZARDS, data);
    }

    /**
     * Persists an in-place mutation at most once per second. The live object is
     * still updated immediately, so gameplay logic keeps reading the exact
     * value; only the attachment write (and its save/network side effects) is
     * batched.
     */
    public void commitIfDue(LivingEntity entity) {
        if (!this.dirty || entity.level().isClientSide) {
            return;
        }
        long now = entity.level().getGameTime();
        if (this.lastCommitAt != Long.MIN_VALUE && now - this.lastCommitAt < COMMIT_INTERVAL_TICKS) {
            return;
        }
        this.lastCommitAt = now;
        set(entity, this);
    }

    /** Server-side disease decay that defers the attachment write to commitIfDue. */
    public void decayBlackLung(int amount) {
        if (this.blackLung > 0 && amount > 0) {
            updateBlackLung(Math.max(0, this.blackLung - amount));
        }
    }

    private boolean informDue(LivingEntity entity) {
        long now = entity.level().getGameTime();
        if (this.lastInformAt != Long.MIN_VALUE && now - this.lastInformAt < INFORM_INTERVAL_TICKS) {
            return false;
        }
        this.lastInformAt = now;
        return true;
    }

    public static boolean isLungDiseaseTarget(LivingEntity entity) {
        return entity instanceof Player || HbmTouhouLittleMaidCompat.isMaid(entity);
    }

    public static void clear(LivingEntity entity) {
        HbmLivingHazards data = get(entity);
        data.setAsbestos(entity, 0);
        data.setBlackLung(entity, 0);
        data.setFire(0);
        data.setBalefire(0);
        data.setBlackFire(0);
        set(entity, data);
    }

    public int getAsbestos() {
        return HbmConfig.ENABLE_ASBESTOS.get() ? asbestos : 0;
    }

    public void setAsbestos(LivingEntity entity, int asbestos) {
        if (!HbmConfig.ENABLE_ASBESTOS.get()) {
            updateAsbestos(0);
            return;
        }
        updateAsbestos(Math.max(0, asbestos));
        if (this.asbestos >= MAX_ASBESTOS) {
            updateAsbestos(0);
            entity.hurt(entity.damageSources().source(HbmDamageTypes.ASBESTOS), 1000.0F);
        }
    }

    public void addAsbestos(LivingEntity entity, int amount) {
        if (!isLungDiseaseTarget(entity) || !HbmConfig.ENABLE_ASBESTOS.get()) {
            return;
        }
        setAsbestos(entity, this.asbestos + amount);
        if (entity instanceof ServerPlayer player && informDue(entity)) {
            PacketDistributor.sendToPlayer(player, PlayerInformPayload.translated(
                    120,
                    "info.reinhardtshbm.asbestos",
                    0xFF5555,
                    3000
            ));
        }
    }

    public int getBlackLung() {
        return HbmConfig.ENABLE_COAL_DUST.get() ? blackLung : 0;
    }

    public void setBlackLung(LivingEntity entity, int blackLung) {
        if (!HbmConfig.ENABLE_COAL_DUST.get()) {
            updateBlackLung(0);
            return;
        }
        updateBlackLung(Math.max(0, blackLung));
        if (this.blackLung >= MAX_BLACK_LUNG) {
            updateBlackLung(0);
            entity.hurt(entity.damageSources().source(HbmDamageTypes.BLACK_LUNG), 1000.0F);
        }
    }

    public void addBlackLung(LivingEntity entity, int amount) {
        if (!isLungDiseaseTarget(entity) || !HbmConfig.ENABLE_COAL_DUST.get()) {
            return;
        }
        setBlackLung(entity, this.blackLung + amount);
        if (entity instanceof ServerPlayer player && informDue(entity)) {
            PacketDistributor.sendToPlayer(player, PlayerInformPayload.translated(
                    121,
                    "info.reinhardtshbm.coaldust",
                    0xFF5555,
                    3000
            ));
        }
    }

    public int getFire() {
        return fire;
    }

    public void extendFire(int duration) {
        setFire(Math.max(this.fire, Math.max(0, duration)));
    }

    public void clearFire() {
        setFire(0);
    }

    public void tickFire() {
        if (this.fire > 0) {
            setFire(this.fire - 1);
        }
    }

    public int getBalefire() {
        return balefire;
    }

    public void extendBalefire(int duration) {
        setBalefire(Math.max(this.balefire, Math.max(0, duration)));
    }

    public void tickBalefire() {
        if (this.balefire > 0) {
            setBalefire(this.balefire - 1);
        }
    }

    public int getBlackFire() {
        return blackFire;
    }

    /** EntityFireLingering's BLACK type starts at 200 ticks, then adds five per hit. */
    public void extendBlackFire() {
        setBlackFire(this.blackFire < 200 ? 200 : this.blackFire + 5);
    }

    public void tickBlackFire() {
        if (this.blackFire > 0) {
            setBlackFire(this.blackFire - 1);
        }
    }

    private void updateAsbestos(int value) {
        if (this.asbestos != value) {
            this.asbestos = value;
            this.dirty = true;
        }
    }

    private void updateBlackLung(int value) {
        if (this.blackLung != value) {
            this.blackLung = value;
            this.dirty = true;
        }
    }

    private void setFire(int value) {
        if (this.fire != value) {
            this.fire = value;
            this.dirty = true;
        }
    }

    private void setBalefire(int value) {
        if (this.balefire != value) {
            this.balefire = value;
            this.dirty = true;
        }
    }

    private void setBlackFire(int value) {
        if (this.blackFire != value) {
            this.blackFire = value;
            this.dirty = true;
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("asbestos", asbestos);
        tag.putInt("black_lung", blackLung);
        tag.putInt("fire", fire);
        tag.putInt("balefire", balefire);
        tag.putInt("black_fire", blackFire);
        return tag;
    }

    public void load(CompoundTag tag) {
        if (tag == null) {
            return;
        }
        this.asbestos = Math.max(0, tag.getInt("asbestos"));
        this.blackLung = Math.max(0, tag.getInt("black_lung"));
        this.fire = Math.max(0, tag.getInt("fire"));
        this.balefire = Math.max(0, tag.getInt("balefire"));
        this.blackFire = Math.max(0, tag.getInt("black_fire"));
        this.dirty = false;
    }
}

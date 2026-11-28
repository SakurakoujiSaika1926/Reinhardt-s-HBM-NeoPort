package com.reinhardt.hbm.registry;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.radiation.HbmLivingHazards;
import com.reinhardt.hbm.radiation.HbmLivingRadiation;
import com.reinhardt.hbm.item.HbmPlayerShield;
import com.reinhardt.hbm.player.HbmPlayerArmorState;
import com.reinhardt.hbm.player.HbmLegacyMobSpawnState;
import com.mojang.serialization.Codec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class HbmDataAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ReinhardtsHBM.MOD_ID);

    public static final Supplier<AttachmentType<HbmLivingRadiation>> LIVING_RADIATION = ATTACHMENTS.register(
            "living_radiation",
            () -> AttachmentType.builder(HbmLivingRadiation::new)
                    .serialize(HbmLivingRadiation.CODEC)
                    .sync(HbmLivingRadiation.STREAM_CODEC)
                    // Deliberately not copyOnDeath: the 1.7.10 death hook
                    // reset radiation, and carrying it into a respawn would
                    // re-enter the lethal threshold immediately.
                    .build()
    );
    /**
     * Serialized only: no client code reads the lung disease values, so syncing
     * this attachment would spend bandwidth on every disease decay tick without
     * a consumer. If a HUD ever needs it, send a throttled payload instead of
     * re-enabling per-tick attachment sync.
     */
    public static final Supplier<AttachmentType<HbmLivingHazards>> LIVING_HAZARDS = ATTACHMENTS.register(
            "living_hazards",
            () -> AttachmentType.builder(HbmLivingHazards::new)
                    .serialize(HbmLivingHazards.CODEC)
                    .build()
    );
    public static final Supplier<AttachmentType<HbmPlayerShield>> PLAYER_SHIELD = ATTACHMENTS.register(
            "player_shield",
            () -> AttachmentType.builder(HbmPlayerShield::new)
                    .serialize(HbmPlayerShield.CODEC)
                    .sync(HbmPlayerShield.STREAM_CODEC)
                    .copyOnDeath()
                    .build()
    );
    public static final Supplier<AttachmentType<HbmPlayerArmorState>> PLAYER_ARMOR_STATE = ATTACHMENTS.register(
            "player_armor_state",
            () -> AttachmentType.builder(HbmPlayerArmorState::new)
                    .serialize(HbmPlayerArmorState.CODEC)
                    .sync(HbmPlayerArmorState.STREAM_CODEC)
                    .copyOnDeath()
                    .build()
    );
    public static final Supplier<AttachmentType<Integer>> PLAYER_REPUTATION = ATTACHMENTS.register(
            "player_reputation",
            () -> AttachmentType.builder(() -> 0)
                    .serialize(Codec.INT)
                    .sync(ByteBufCodecs.VAR_INT)
                    .copyOnDeath()
                    .build()
    );
    public static final Supplier<AttachmentType<Boolean>> MUFFLED_MACHINE = ATTACHMENTS.register(
            "muffled_machine",
            () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL)
                    .sync(ByteBufCodecs.BOOL)
                    .build()
    );
    public static final Supplier<AttachmentType<Integer>> MKU_CONTAGION = ATTACHMENTS.register(
            "mku_contagion",
            () -> AttachmentType.builder(() -> 0)
                    .serialize(Codec.INT)
                    // Contagion is authoritative server state.  The old client
                    // never consumed the counter directly, so do not emit an
                    // attachment update every tick while it counts down.
                    .build()
    );
    public static final Supplier<AttachmentType<HbmLegacyMobSpawnState>> LEGACY_MOB_SPAWN_STATE = ATTACHMENTS.register(
            "legacy_mob_spawn_state",
            () -> AttachmentType.builder(() -> HbmLegacyMobSpawnState.EMPTY)
                    .serialize(HbmLegacyMobSpawnState.CODEC)
                    .copyOnDeath()
                    .build()
    );

    private HbmDataAttachments() {
    }

    public static void register(IEventBus eventBus) {
        ATTACHMENTS.register(eventBus);
    }
}

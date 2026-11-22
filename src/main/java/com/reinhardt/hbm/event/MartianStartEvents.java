package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.worldgen.dimension.MartianStartSavedData;
import com.reinhardt.hbm.worldgen.structure.HbmLegacyNbtTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modern, opt-in equivalent of the space branch's {@code WorldTypeTeleport.martian}.
 * NeoForge no longer has a per-save {@code WorldType} hook, therefore this is
 * deliberately a common-config switch instead of silently changing every
 * normal world's player spawn.
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class MartianStartEvents {
    private static final ResourceKey<Level> DUNA = ResourceKey.create(Registries.DIMENSION, ReinhardtsHBM.id("duna"));
    private static final Set<UUID> DIED_ON_DUNA = ConcurrentHashMap.newKeySet();

    private MartianStartEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!HbmConfig.ENABLE_MARTIAN_START.get() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel duna = player.server.getLevel(DUNA);
        if (duna == null) {
            ReinhardtsHBM.LOGGER.error("Martian start was enabled but the Duna dimension is unavailable");
            return;
        }
        MartianStartSavedData data = MartianStartSavedData.get(duna);
        ensureBase(duna, data);
        if (data.markPlayerWarped(player.getUUID())) {
            teleportToDunaOrigin(player, duna);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (HbmConfig.ENABLE_MARTIAN_START.get()
                && event.getEntity() instanceof ServerPlayer player
                && player.serverLevel().dimension().equals(DUNA)) {
            DIED_ON_DUNA.add(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!HbmConfig.ENABLE_MARTIAN_START.get() || !(event.getEntity() instanceof ServerPlayer player)
                || !DIED_ON_DUNA.remove(player.getUUID())) {
            return;
        }
        ServerLevel duna = player.server.getLevel(DUNA);
        if (duna != null) {
            teleportToDunaOrigin(player, duna);
        }
    }

    private static void ensureBase(ServerLevel duna, MartianStartSavedData data) {
        if (data.hasBasePlaced()) {
            return;
        }
        HbmLegacyNbtTemplate base = HbmLegacyNbtTemplate.get("martian-base");
        int y = duna.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0) - 1;
        BlockPos origin = new BlockPos(0, y, 0);
        int minChunkX = Math.floorDiv(origin.getX(), 16);
        int maxChunkX = Math.floorDiv(origin.getX() + base.sizeX() - 1, 16);
        int minChunkZ = Math.floorDiv(origin.getZ(), 16);
        int maxChunkZ = Math.floorDiv(origin.getZ() + base.sizeZ() - 1, 16);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                duna.getChunk(chunkX, chunkZ);
            }
        }
        base.placeRuntime(duna, origin);
        data.markBasePlaced();
    }

    private static void teleportToDunaOrigin(ServerPlayer player, ServerLevel duna) {
        int y = duna.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0) + 5;
        player.teleportTo(duna, 0.0D, y, 0.0D, player.getYRot(), player.getXRot());
    }
}

package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacySiegeCraftEntity;
import com.reinhardt.hbm.entity.LegacySiegeUfoEntity;
import com.reinhardt.hbm.entity.LegacyUfoEntity;
import com.reinhardt.hbm.entity.LegacyCombatDropPodEntity;
import com.reinhardt.hbm.entity.SiegeTier;
import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.worldgen.dimension.CelestialInvasionSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Server-side reproduction of the aerospace branch's CBT_Invasion encounter chain. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class CelestialInvasionEvents {
    private static final Map<ResourceLocation, ServerBossEvent> BOSS_BARS = new HashMap<>();

    private CelestialInvasionEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        CelestialInvasionSavedData data = CelestialInvasionSavedData.get(server.overworld());
        for (CelestialInvasionSavedData.Invasion invasion : List.copyOf(data.invasions())) {
            tickInvasion(server, data, invasion);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        for (ResourceLocation dimension : List.copyOf(BOSS_BARS.keySet())) removeBossBar(dimension);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        CelestialInvasionSavedData data = CelestialInvasionSavedData.get(level);
        CelestialInvasionSavedData.Invasion invasion = data.getInvasion(level.dimension().location());
        if (invasion == null) return;

        if (event.getEntity() instanceof LegacySiegeUfoEntity smallUfo) {
            // Legacy gold-tier craft and above count as two, matching the old 25 HP threshold.
            invasion.kills += smallUfo.getMaxHealth() >= 25.0F ? 2 : 1;
            data.markChanged();
        } else if (event.getEntity() instanceof LegacySiegeCraftEntity) {
            invasion.kills += 10;
            data.markChanged();
        } else if (invasion.wave >= 4 && invasion.bossSpawned
                && event.getEntity() instanceof LegacyUfoEntity) {
            broadcast(level, Component.translatable("message.reinhardtshbm.invasion.over")
                    .withStyle(ChatFormatting.YELLOW));
            data.removeInvasion(invasion.dimension);
            removeBossBar(invasion.dimension);
        }
    }

    private static void tickInvasion(MinecraftServer server, CelestialInvasionSavedData data,
                                     CelestialInvasionSavedData.Invasion invasion) {
        ResourceKey<Level> dimensionKey = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                invasion.dimension);
        ServerLevel level = server.getLevel(dimensionKey);

        if (!invasion.invading && invasion.waveTime >= 0.0D) {
            invasion.waveTime--;
            data.markChanged();
            if (!invasion.warningSent && invasion.waveTime <= 5.0D && level != null && !level.players().isEmpty()) {
                invasion.warningSent = true;
                data.markChanged();
                for (ServerPlayer player : level.players()) {
                    player.playNotifySound(HbmSoundEvents.ALARM_PING.get(), SoundSource.PLAYERS, 10.0F, 1.0F);
                    player.sendSystemMessage(Component.translatable("message.reinhardtshbm.invasion.incoming")
                            .withStyle(ChatFormatting.RED));
                }
            }
            if (invasion.waveTime <= 0.0D) {
                invasion.invading = true;
                data.markChanged();
            }
        }

        if (!invasion.invading || level == null || level.players().isEmpty()) {
            removeBossBar(invasion.dimension);
            return;
        }

        advanceByKillProgress(level, invasion, data);
        handlePodBursts(level, invasion, data);
        spawnSiegeAttempt(level, invasion);
        updateBossBar(level, invasion);
    }

    private static void advanceByKillProgress(ServerLevel level, CelestialInvasionSavedData.Invasion invasion,
                                               CelestialInvasionSavedData data) {
        switch (invasion.wave) {
            case 0 -> advanceWave(level, invasion, data, 1);
            case 1 -> {
                invasion.killRequirement = 20;
                if (invasion.kills >= invasion.killRequirement) advanceWave(level, invasion, data, 2);
            }
            case 2 -> {
                invasion.killRequirement = 100;
                if (invasion.kills >= invasion.killRequirement) advanceWave(level, invasion, data, 3);
            }
            case 3 -> {
                invasion.killRequirement = 150;
                if (invasion.kills >= invasion.killRequirement) advanceWave(level, invasion, data, 4);
            }
            case 4 -> {
                invasion.killRequirement = 1;
                if (!invasion.bossSpawned) {
                    if (spawnFinalBoss(level)) {
                        invasion.bossSpawned = true;
                        data.markChanged();
                    }
                }
            }
            default -> {
                // Invalid historic state should not create an unbounded encounter.
                invasion.wave = 4;
                invasion.killRequirement = 1;
                data.markChanged();
            }
        }
    }

    private static void advanceWave(ServerLevel level, CelestialInvasionSavedData.Invasion invasion,
                                    CelestialInvasionSavedData data, int wave) {
        invasion.wave = wave;
        invasion.kills = 0;
        invasion.killRequirement = wave == 1 ? 20 : wave == 2 ? 100 : wave == 3 ? 150 : 1;
        MutableComponent message = wave == 4
                ? Component.translatable("message.reinhardtshbm.invasion.final_wave")
                : Component.translatable("message.reinhardtshbm.invasion.wave", wave);
        broadcast(level, message.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        data.markChanged();
    }

    private static boolean spawnFinalBoss(ServerLevel level) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return false;
        ServerPlayer player = players.get(level.random.nextInt(players.size()));
        LegacyUfoEntity boss = HbmEntityTypes.LEGACY_UFO.get().create(level);
        if (boss == null) return false;
        float yaw = net.minecraft.util.Mth.wrapDegrees(level.random.nextFloat() * 360.0F);
        boss.moveTo(player.getX(), player.getY() + 50.0D, player.getZ(), yaw, 0.0F);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.EVENT, null);
        boss.setScanCooldown(100);
        return level.addFreshEntity(boss);
    }

    private static void handlePodBursts(ServerLevel level, CelestialInvasionSavedData.Invasion invasion,
                                        CelestialInvasionSavedData data) {
        if (invasion.wave > 3) return;
        if (invasion.podCooldown > 0) {
            invasion.podCooldown--;
            data.markChanged();
            return;
        }
        if (level.getGameTime() % 10L + level.random.nextInt(3) != 0L) return;

        spawnGlyphidPod(level, invasion.wave);
        invasion.podBurstCounter++;
        if (invasion.podBurstCounter >= 3 + invasion.wave - 1) {
            invasion.podBurstCounter = 0;
            invasion.podCooldown = 500;
        }
        data.markChanged();
    }

    private static void spawnGlyphidPod(ServerLevel level, int wave) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        ServerPlayer player = players.get(level.random.nextInt(players.size()));
        if (player.getY() < 50.0D && !isFlatWorld(level)) return;

        EntityType<?> payloadType = HbmEntityTypes.GLYPHID.get();
        int amount = 1;
        if (wave == 1) {
            amount = 2;
        } else if (wave == 2) {
            amount = Math.max(1, level.random.nextInt(4));
            payloadType = switch (level.random.nextInt(3)) {
                case 0 -> HbmEntityTypes.GLYPHID.get();
                case 1 -> HbmEntityTypes.GLYPHID_BRAWLER.get();
                default -> HbmEntityTypes.GLYPHID_DIGGER.get();
            };
        } else if (wave >= 3) {
            amount = Math.max(1, level.random.nextInt(6));
            switch (level.random.nextInt(5)) {
                case 0 -> payloadType = HbmEntityTypes.GLYPHID.get();
                case 1 -> payloadType = HbmEntityTypes.GLYPHID_BRAWLER.get();
                case 2 -> payloadType = HbmEntityTypes.GLYPHID_DIGGER.get();
                case 3 -> payloadType = HbmEntityTypes.GLYPHID_BLASTER.get();
                default -> {
                    payloadType = HbmEntityTypes.GLYPHID_BEHEMOTH.get();
                    amount = 1;
                }
            }
        }

        CompoundTag payload = new CompoundTag();
        ResourceLocation entityId = BuiltInRegistries.ENTITY_TYPE.getKey(payloadType);
        payload.putString("id", entityId.toString());
        LegacyCombatDropPodEntity pod = new LegacyCombatDropPodEntity(level,
                new Vec3(player.getX() + level.random.nextGaussian() * 15.0D, 250.0D,
                        player.getZ() + level.random.nextGaussian() * 15.0D), payload, amount, 2);
        pod.setDeltaMovement(0.0D, -1.5D, 0.0D);
        level.addFreshEntity(pod);
    }

    private static void spawnSiegeAttempt(ServerLevel level, CelestialInvasionSavedData.Invasion invasion) {
        if (invasion.wave > 3) return;
        int interval = invasion.wave == 2 ? 100 : invasion.wave == 3 ? 80 : 200;
        if (level.getGameTime() % interval != 0L) return;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;
        ServerPlayer player = players.get(level.random.nextInt(players.size()));
        if (player.getY() < 50.0D && !isFlatWorld(level)) return;

        double x = player.getX() + level.random.nextGaussian() * 30.0D;
        double y = player.getY() + 30.0D + level.random.nextInt(20);
        double z = player.getZ() + level.random.nextGaussian() * 30.0D;
        float bigChance = invasion.wave == 2 ? 0.1F : invasion.wave == 3 ? 0.2F : 0.0F;
        float waveFactor = Math.min(0.2F, invasion.wave * 0.05F);
        if (level.random.nextFloat() < bigChance) {
            LegacySiegeCraftEntity craft = HbmEntityTypes.SIEGE_CRAFT.get().create(level);
            if (craft == null) return;
            SiegeTier tier = level.random.nextFloat() < 0.5F - waveFactor ? SiegeTier.STONE : SiegeTier.IRON;
            craft.setTier(tier);
            craft.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(craft);
        } else {
            LegacySiegeUfoEntity ufo = HbmEntityTypes.SIEGE_UFO.get().create(level);
            if (ufo == null) return;
            ufo.setTier(rollSmallTier(level, waveFactor));
            ufo.moveTo(x, y, z, level.random.nextFloat() * 360.0F, 0.0F);
            level.addFreshEntity(ufo);
        }
    }

    private static SiegeTier rollSmallTier(ServerLevel level, float waveFactor) {
        float roll = level.random.nextFloat();
        if (roll < 0.15F - waveFactor * 1.5F) return SiegeTier.CLAY;
        if (roll < 0.35F - waveFactor * 1.2F) return SiegeTier.STONE;
        if (roll < 0.50F - waveFactor) return SiegeTier.IRON;
        if (roll < 0.65F - waveFactor * 0.8F) return SiegeTier.SILVER;
        if (roll < 0.80F - waveFactor * 0.5F) return SiegeTier.GOLD;
        if (roll < 0.90F - waveFactor * 0.2F) return SiegeTier.DESH;
        if (roll < 0.97F) return SiegeTier.SCHRAB;
        return SiegeTier.DNT;
    }

    private static void updateBossBar(ServerLevel level, CelestialInvasionSavedData.Invasion invasion) {
        if (invasion.wave < 1 || invasion.wave > 3) {
            removeBossBar(invasion.dimension);
            return;
        }
        ServerBossEvent bossBar = BOSS_BARS.computeIfAbsent(invasion.dimension, dimension ->
                new ServerBossEvent(Component.translatable("boss.reinhardtshbm.invasion.wave", invasion.wave),
                        BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS));
        bossBar.setName(Component.translatable("boss.reinhardtshbm.invasion.wave", invasion.wave));
        int requirement = Math.max(1, invasion.killRequirement);
        bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, 1.0F - invasion.kills / (float) requirement)));
        List<ServerPlayer> actualPlayers = level.players();
        for (ServerPlayer viewer : new ArrayList<>(bossBar.getPlayers())) {
            if (!actualPlayers.contains(viewer)) bossBar.removePlayer(viewer);
        }
        for (ServerPlayer player : actualPlayers) bossBar.addPlayer(player);
    }

    private static void removeBossBar(ResourceLocation dimension) {
        ServerBossEvent bossBar = BOSS_BARS.remove(dimension);
        if (bossBar == null) return;
        for (ServerPlayer player : new ArrayList<>(bossBar.getPlayers())) bossBar.removePlayer(player);
    }

    private static void broadcast(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) player.sendSystemMessage(message);
    }

    private static boolean isFlatWorld(ServerLevel level) {
        return level.getChunkSource().getGenerator() instanceof FlatLevelSource;
    }
}

package com.reinhardt.hbm.explosion;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.advancement.HbmAdvancements;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.entity.ChekhovBulletEntity;
import com.reinhardt.hbm.entity.JeremyShellEntity;
import com.reinhardt.hbm.entity.LegacyArtilleryShellEntity;
import com.reinhardt.hbm.entity.LegacyBossProjectileEntity;
import com.reinhardt.hbm.entity.LegacyBulletEntity;
import com.reinhardt.hbm.entity.LegacyGrenadeEntity;
import com.reinhardt.hbm.entity.LegacyHimarsRocketEntity;
import com.reinhardt.hbm.entity.ShrapnelEntity;
import com.reinhardt.hbm.entity.NukeTorexEntity;
import com.reinhardt.hbm.entity.TimedExplosiveEntity;
import com.reinhardt.hbm.pollution.HbmArmorProtection;
import com.reinhardt.hbm.entity.UniversalGrenadeEntity;
import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmDamageTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.radiation.ChunkRadiationData;
import com.reinhardt.hbm.radiation.HbmLivingRadiation;
import com.reinhardt.hbm.radiation.HbmRadiationWorlds;
import com.reinhardt.hbm.worldgen.NuclearFalloutTerrainEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.joml.Vector3f;

@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class NukeExplosionManager {
    private static final int DEFAULT_BOY_RADIUS = 120;
    private static final int DEFAULT_MISSILE_RADIUS = 100;
    private static final DustParticleOptions FIELD_SUPPRESSION_DUST =
            new DustParticleOptions(new Vector3f(0.0F, 0.75F, 1.0F), 7.5F);
    // Keep nuclear work bounded on the server thread, but spend more of the
    // available tick budget on terrain than the former 512-block / 5 ms cap.
    // Radius-100+ craters otherwise take disproportionately long to apply.
    private static final int MK5_RAY_STEPS_PER_TICK = 32_768;
    private static final int MK5_BLOCK_UPDATES_PER_TICK = 2_048;
    private static final int MK5_DESTROY_BATCH_SIZE = 2_048;
    private static final int MK5_RAY_DIRECTION_BATCH_SIZE = 4_096;
    private static final int MK5_RAY_DIRECTION_BATCHES_AHEAD = 8;
    private static final int MK5_RAY_DIRECTION_LAYOUT = 1;
    private static final int MK5_FLUID_PROBE_LAYOUT = 1;
    private static final int MK5_MAX_PAUSED_RAYS = 4_096;
    private static final int MK5_ASYNC_CHUNK_REQUESTS = 4;
    private static final int MK5_CHUNK_REQUESTS_DISPATCH_PER_TICK = 4;
    private static final long MK5_CHUNK_RETRY_DELAY_TICKS = 20L;
    private static final long MK5_RAY_NANOS_PER_TICK = 6_000_000L;
    private static final long MK5_BLOCK_UPDATE_NANOS_PER_TICK = 8_000_000L;
    private static final int MK5_DAMAGE_ENTITIES_PER_TICK = 256;
    private static final long MK5_DAMAGE_NANOS_PER_TICK = 500_000L;
    // High-version balance adjustment requested for heavily buffed players
    // and affix mobs. Range and the legacy linear falloff remain unchanged.
    private static final float MK5_MAX_DAMAGE = 5_000.0F;
    private static final long CACHE_MISS = Long.MIN_VALUE;
    private static final long SAMPLE_AIR = 1L << 32;
    private static final long SAMPLE_FLUID_EMPTY = 1L << 33;
    private static final Map<ServerLevel, Map<Long, Long>> FIELD_DISTURBERS = new IdentityHashMap<>();
    private static final ExecutorService PLANNER = Executors.newFixedThreadPool(
            Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() / 2)),
            task -> {
                Thread thread = new Thread(task, "RHbm-NukePlanner");
                thread.setDaemon(true);
                return thread;
            }
    );
    private static final ExecutorService RAY_PLANNER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "RHbm-NukeRayPlanner");
        thread.setDaemon(true);
        return thread;
    });
    private static final ExecutorService CHUNK_REQUESTER = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "RHbm-NukeChunkRequester");
        thread.setDaemon(true);
        return thread;
    });
    private static final Semaphore CHUNK_REQUEST_SLOTS = new Semaphore(MK5_ASYNC_CHUNK_REQUESTS);

    private NukeExplosionManager() {
    }

    /** Clears pending MK5 terrain work in the supplied dimension. */
    public static int clearMk5TaskQueue(ServerLevel level) {
        return PersistentTasks.get(level).clear();
    }

    private enum EntityEffectMode {
        NUCLEAR_BLAST,
        SOLINIUM_RADIATION
    }

    private enum CompletionMode {
        NONE,
        TOM
    }

    public static void scheduleLittleBoy(ServerLevel level, double x, double y, double z) {
        int radius = configuredInt(HbmConfig.NUKE_BOY_RADIUS, DEFAULT_BOY_RADIUS);
        // Little Boy is the one stationary nuke whose legacy cloud used a
        // fixed 1.5 scale instead of statFacStandard's radius formula.
        scheduleInternal(level, x, y, z, radius, false, true, true, 0);
        spawnTorex(level, x, y + 0.5D, z, 1.5F, 0);
    }

    public static void scheduleMissileNuke(ServerLevel level, double x, double y, double z) {
        scheduleLegacyNuke(level, x, y, z,
                configuredInt(HbmConfig.NUKE_MISSILE_RADIUS, DEFAULT_MISSILE_RADIUS));
    }

    public static void scheduleLegacyNuke(ServerLevel level, double x, double y, double z, int radius) {
        scheduleInternal(level, x, y, z, radius, true, true, true, 0);
    }

    public static void scheduleLegacyNukeMoreFallout(ServerLevel level, double x, double y, double z,
                                                     int radius, int falloutAdd) {
        scheduleInternal(level, x, y, z, radius, true, true, true, falloutAdd);
    }

    /** 1.7.10 EntityMissileMicro: PARAMS_HIGH delegates to MK5 directly and
     * does not create the ordinary missile Torex. MK5 still creates fallout. */
    public static void scheduleMicroNuke(ServerLevel level, double x, double y, double z, int radius) {
        scheduleInternal(level, x, y, z, radius, false, true, true, 0);
    }

    /** 1.7.10 EntityMissileSchrabidium: MK3 Fleija explosion.  The Fleija
     * cloud is emitted explicitly; no standard Torex is substituted. */
    public static void scheduleFleijaNuke(ServerLevel level, double x, double y, double z, int radius) {
        scheduleFleijaNuke(level, x, y, z, radius, true, false);
    }

    /** 1.7.10 EntityNukeExplosionMK3.makeSol: terrain destruction plus an
     * unobstructed 15,000..250,000 RAD pulse inside the configured radius;
     * unlike FLEIJA it does not apply ordinary nuclear-blast damage. */
    public static void scheduleSoliniumNuke(ServerLevel level, double x, double y, double z, int radius) {
        BlockPos center = BlockPos.containing(x, y, z);
        if (suppressFleija(level, x, y, z)) {
            return;
        }
        beginSpecialDetonation(level, x, y, z);
        LegacySpecialNukeExplosionData.schedule(
                level, center, new Vec3(x, y, z), radius, LegacySpecialNukeExplosionData.Mode.SOLINIUM);
    }

    /** EntityNukeExplosionMK5.statFac (ordinary nuclear/TX warheads). */
    public static void scheduleMk5Nuclear(ServerLevel level, double x, double y, double z, int radius) {
        scheduleInternal(level, x, y, z, radius, true, true, true, 0);
    }

    /** EntityNukeExplosionMK5.statFacNoRad used by custom N2. */
    public static void scheduleMk5NoRadiation(ServerLevel level, double x, double y, double z, int radius) {
        scheduleInternal(level, x, y, z, radius, true, false, false, 0);
    }

    /** TOM has its own legacy spiral-crater implementation; it is not an MK5 blast. */
    public static void scheduleTom(ServerLevel level, double x, double y, double z, int radius) {
        LegacyTomExplosionData.schedule(level, x, y, z, radius);
    }

    /**
     * Exact MK5 core created by {@code EntityDeathBlast}.  The old call is
     * {@code statFacNoRad(world, strength, ...)}: its ray length is half the
     * supplied strength and the death-blast entity itself owns the muke sound
     * and particle packet.  It therefore must not inherit the common modern
     * Torex, start sounds, or generic start particles.
     */
    public static void scheduleDeathBlastMk5NoRadiation(
            ServerLevel level, double x, double y, double z, int strength) {
        HbmAdvancements.awardAll(level, "manhattan");
        com.reinhardt.hbm.satellite.SatelliteEventTracker.reportRadiation(
                level,
                com.reinhardt.hbm.satellite.SatelliteEventTracker.DETECTOR_HIGH_DURATION,
                com.reinhardt.hbm.satellite.SatelliteEventTracker.BurstIntensity.HIGH,
                x, z);
        NukeTask task = new NukeTask(
                new Vec3(x, y, z),
                strength,
                strength / 2,
                false,
                0,
                EntityEffectMode.NUCLEAR_BLAST, CompletionMode.NONE);
        task.applyInitialDamage(level);
        PersistentTasks.get(level).add(task);
    }

    /** EntityMissileMirv doubles missileRadius and uses the normal MK5/Torex pair. */
    public static void scheduleMirv(ServerLevel level, double x, double y, double z, int radius) {
        int configured = configuredInt(HbmConfig.NUKE_MIRV_RADIUS, radius);
        scheduleInternal(level, x, y, z, configured * 2, true, true, true, 0);
    }

    /** EntityMissileDoomsday: MK5.moreFallout(100). */
    public static void scheduleDoomsday(ServerLevel level, double x, double y, double z, int radius) {
        scheduleInternal(level, x, y, z, radius, true, true, true, 100);
    }

    /** EntityMissileDoomsdayRusted uses missileRadius (not doubled) and the
     * same extra fallout modifier. */
    public static void scheduleRustedDoomsday(ServerLevel level, double x, double y, double z, int radius) {
        scheduleInternal(level, x, y, z, radius, true, true, true, 100);
    }

    private static void scheduleInternal(ServerLevel level, double x, double y, double z, int radius,
                                          boolean spawnTorex, boolean fallout, boolean radiation, int falloutAdd) {
        scheduleInternal(level, x, y, z, radius, spawnTorex, fallout, radiation, falloutAdd,
                EntityEffectMode.NUCLEAR_BLAST);
    }

    private static void scheduleInternal(ServerLevel level, double x, double y, double z, int radius,
                                          boolean spawnTorex, boolean fallout, boolean radiation, int falloutAdd,
                                          EntityEffectMode entityEffectMode) {
        scheduleInternal(level, x, y, z, radius, spawnTorex, fallout, radiation, falloutAdd,
                entityEffectMode, CompletionMode.NONE);
    }

    private static void scheduleInternal(ServerLevel level, double x, double y, double z, int radius,
                                         boolean spawnTorex, boolean fallout, boolean radiation, int falloutAdd,
                                         EntityEffectMode entityEffectMode,
                                         CompletionMode completionMode) {
        HbmAdvancements.awardAll(level, "manhattan");
        com.reinhardt.hbm.satellite.SatelliteEventTracker.reportRadiation(
                level,
                com.reinhardt.hbm.satellite.SatelliteEventTracker.DETECTOR_HIGH_DURATION,
                com.reinhardt.hbm.satellite.SatelliteEventTracker.BurstIntensity.HIGH,
                x, z);
        int falloutPercent = configuredInt(HbmConfig.NUKE_FALLOUT_RANGE_PERCENT, 100);
        int falloutScale = fallout ? Math.max(1,
                (int) ((radius * 2.5D + Math.max(0, falloutAdd)) * falloutPercent / 100.0D)) : 0;
        // The old MK5 starts irradiating nearby entities as soon as it begins
        // updating. Do not leave the persistent blast-site field behind the
        // much longer asynchronous terrain queue: players could otherwise
        // stand in a still-forming crater with an almost clean chunk readout.
        if (falloutScale > 0) {
            seedFalloutRadiation(level, BlockPos.containing(x, y, z), falloutScale);
        }
        NukeTask task = new NukeTask(new Vec3(x, y, z), radius * 2, radius, radiation, falloutScale,
                entityEffectMode, completionMode);
        // Terrain tasks are deliberately serialized per dimension, but blast
        // damage is not terrain work. Resolve the first legacy damage pass at
        // detonation time so a second nuke cannot sit harmlessly behind an
        // older crater task. Follow-up passes remain budgeted in tick().
        playInitialSound(level, x, y, z);
        if (spawnTorex) {
            spawnTorex(level, x, y, z, radius);
        }
        sendInitialParticles(level, x, y, z);
        task.applyInitialDamage(level);
        PersistentTasks.get(level).add(task);
    }

    private static void seedFalloutRadiation(ServerLevel level, BlockPos center, int scale) {
        ChunkRadiationData radiation = ChunkRadiationData.get(level);
        int chunkRadius = Math.max(2, Math.min(8, (int) Math.ceil(scale / 32.0D)));
        double scaleMultiplier = Math.max(1.0D, scale / 88.0D);
        for (int xOffset = -chunkRadius; xOffset <= chunkRadius; xOffset++) {
            for (int zOffset = -chunkRadius; zOffset <= chunkRadius; zOffset++) {
                double distance = Math.hypot(xOffset * 16.0D, zOffset * 16.0D);
                if (distance > scale) {
                    continue;
                }
                int manhattan = Math.abs(xOffset) + Math.abs(zOffset);
                double falloff = 1.0D - distance / Math.max(1.0D, scale);
                double amount = 50.0D / (manhattan + 1.0D) * scaleMultiplier * Math.max(0.25D, falloff);
                radiation.incrementRadiation(center.offset(xOffset * 16, 0, zOffset * 16), amount, 10_000.0D);
            }
        }
    }

    private static void sendFleijaCloud(ServerLevel level, double x, double y, double z, int radius) {
        int count = Math.max(64, radius * 10);
        level.sendParticles(com.reinhardt.hbm.registry.HbmParticleTypes.LEGACY_CLOUD.get(),
                x, y, z, count, radius * 0.05D, radius * 0.05D, radius * 0.05D, 0.35D);
    }

    private static boolean scheduleFleijaNuke(ServerLevel level, double x, double y, double z, int radius,
                                              boolean fieldSuppressible, boolean rainbow) {
        BlockPos center = BlockPos.containing(x, y, z);
        if (fieldSuppressible && suppressFleija(level, x, y, z)) {
            return false;
        }
        beginSpecialDetonation(level, x, y, z);
        sendFleijaCloud(level, x, y, z, radius);
        if (rainbow) {
            spawnTorex(level, x, y, z, torexScale(50), 2);
        }
        LegacySpecialNukeExplosionData.schedule(
                level, center, new Vec3(x, y, z), radius, LegacySpecialNukeExplosionData.Mode.FLEIJA);
        return true;
    }

    /**
     * Applies the old custom-nuke stage priority before entering the bounded
     * destruction queue. The world mutation remains on the server thread, so
     * this method is safe to call from a block entity update.
     */
    public static void scheduleCustomNuke(ServerLevel level, double x, double y, double z,
                                          float tnt, float nuke, float hydro, float amat,
                                          float dirty, float schrab, float euph) {
        dirty = Math.min(dirty, 100.0F);
        if (euph > 0.0F) {
            // Raw MK3, waste=false: exact Fleija sphere without the field
            // disturber factory check, plus the legacy rainbow cloud.
            scheduleFleijaNuke(level, x, y, z, 150, false, true);
            return;
        }
        if (schrab > 0.0F) {
            int strength = Math.min(250, (int) (schrab + amat / 2.0F + hydro / 4.0F + nuke / 8.0F + tnt / 16.0F));
            scheduleFleijaNuke(level, x + 0.5D, y + 0.5D, z + 0.5D,
                    Math.max(1, strength), true, false);
            return;
        }
        if (amat > 0.0F) {
            int strength = Math.min(350, (int) (amat + hydro / 2.0F + nuke / 4.0F + tnt / 8.0F));
            BalefireExplosionManager.schedule(level,
                    new Vec3(x + 0.5D, y + 0.5D, z + 0.5D),
                    new Vec3(x + 0.5D, y + 5.0D, z + 0.5D),
                    Math.max(1, strength));
            return;
        }
        if (hydro > 0.0F) {
            int strength = Math.min(350, (int) (hydro + nuke / 2.0F + tnt / 4.0F));
            dirty *= 0.25F;
            scheduleCustomMk5(level,
                    new Vec3(x + 0.5D, y + 0.5D, z + 0.5D),
                    new Vec3(x + 0.5D, y + 5.0D, z + 0.5D),
                    Math.max(1, strength), (int) dirty, true);
            return;
        }
        if (nuke > 0.0F) {
            int strength = Math.min(200, (int) (nuke + tnt / 2.0F));
            Vec3 center = new Vec3(x + 0.5D, y + 5.0D, z + 0.5D);
            scheduleCustomMk5(level, center, center,
                    Math.max(1, strength), (int) dirty, true);
            return;
        }
        if (tnt >= 75.0F) {
            scheduleCustomMk5(level,
                    new Vec3(x + 0.5D, y + 0.5D, z + 0.5D),
                    new Vec3(x + 0.5D, y + 5.0D, z + 0.5D),
                    Math.max(1, Math.min(150, (int) tnt)), 0, false);
        } else if (tnt > 0.0F) {
            level.explode(null, x + 0.5D, y + 0.5D, z + 0.5D,
                    tnt, true, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        }
    }

    private static void scheduleCustomMk5(ServerLevel level, Vec3 terrainCenter, Vec3 torexCenter,
                                          int radius, int falloutAdd, boolean radioactive) {
        scheduleInternal(level, terrainCenter.x, terrainCenter.y, terrainCenter.z,
                radius, false, radioactive, radioactive, falloutAdd);
        spawnTorex(level, torexCenter.x, torexCenter.y, torexCenter.z, radius);
    }

    /** Registers the 1.7.10 MachineFieldDisturber exclusion point for FLEIJA detonations. */
    public static void registerFieldDisturber(ServerLevel level, BlockPos pos, int lifetimeTicks) {
        FIELD_DISTURBERS.computeIfAbsent(level, ignored -> new HashMap<>())
                .put(pos.asLong(), level.getGameTime() + lifetimeTicks);
    }

    /** Matches EntityNukeExplosionMK3.statFacFleija's 300-block exclusion check. */
    public static boolean isFleijaSuppressed(ServerLevel level, BlockPos explosionCenter) {
        return findSuppressingField(level, explosionCenter.getX() + 0.5D,
                explosionCenter.getY() + 0.5D, explosionCenter.getZ() + 0.5D) != null;
    }

    /**
     * 1.7.10 DFC meltdown: a non-waste MK3/Fleija blast, blocked by the same
     * field-disturber radius as other Fleija detonations. Returns false when
     * the field absorbed the detonation.
     */
    public static boolean scheduleDfcCoreMeltdown(ServerLevel level, BlockPos corePos, int radius) {
        return scheduleFleijaNuke(level, corePos.getX() + 0.5D, corePos.getY() + 0.5D,
                corePos.getZ() + 0.5D, radius, true, true);
    }

    private static boolean suppressFleija(ServerLevel level, double x, double y, double z) {
        BlockPos field = findSuppressingField(level, x, y, z);
        if (field == null) {
            return false;
        }
        emitFieldSuppression(level, new Vec3(x, y, z));
        emitFieldSuppression(level, field.getCenter());
        return true;
    }

    private static BlockPos findSuppressingField(ServerLevel level, double x, double y, double z) {
        Map<Long, Long> fields = FIELD_DISTURBERS.get(level);
        if (fields == null || fields.isEmpty()) {
            return null;
        }
        long now = level.getGameTime();
        fields.entrySet().removeIf(entry -> entry.getValue() < now);
        if (fields.isEmpty()) {
            FIELD_DISTURBERS.remove(level);
            return null;
        }
        for (long serializedPos : fields.keySet()) {
            BlockPos field = BlockPos.of(serializedPos);
            double dx = x - field.getX();
            double dy = y - field.getY();
            double dz = z - field.getZ();
            if (dx * dx + dy * dy + dz * dz < 90_000.0D) {
                return field;
            }
        }
        return null;
    }

    private static void emitFieldSuppression(ServerLevel level, Vec3 pos) {
        level.playSound(null, pos.x, pos.y, pos.z, HbmSoundEvents.ENTITY_UFO_BLAST.get(),
                SoundSource.HOSTILE, 15.0F, 0.7F + level.random.nextFloat() * 0.2F);
        level.sendParticles(FIELD_SUPPRESSION_DUST, pos.x, pos.y, pos.z,
                80, 2.5D, 2.5D, 2.5D, 0.05D);
        level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z,
                3, 0.25D, 0.25D, 0.25D, 0.0D);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        PersistentTasks.get(level).tick(level);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        PersistentTasks.get(level).suspendRuntimeWork();
        FIELD_DISTURBERS.remove(level);
    }

    static void beginBalefireDetonation(ServerLevel level, Vec3 effectCenter, Vec3 torexCenter, int radius) {
        beginSpecialDetonation(level, effectCenter.x, effectCenter.y, effectCenter.z);
        spawnTorex(level, torexCenter.x, torexCenter.y, torexCenter.z, torexScale(radius), 1);
    }

    private static void beginSpecialDetonation(ServerLevel level, double x, double y, double z) {
        HbmAdvancements.awardAll(level, "manhattan");
        com.reinhardt.hbm.satellite.SatelliteEventTracker.reportRadiation(
                level,
                com.reinhardt.hbm.satellite.SatelliteEventTracker.DETECTOR_HIGH_DURATION,
                com.reinhardt.hbm.satellite.SatelliteEventTracker.BurstIntensity.HIGH,
                x, z);
        playInitialSound(level, x, y, z);
        sendInitialParticles(level, x, y, z);
    }

    /** One exact legacy dealDamage pulse for persistent MK3/Balefire tasks. */
    static void applySpecialBlastDamagePulse(ServerLevel level, Vec3 center, int destructionRange) {
        double range = destructionRange * 2.0D;
        AABB area = new AABB(center, center).inflate(range);
        for (Entity entity : level.getEntities((Entity) null, area, Entity::isAlive)) {
            if (NukeTask.isLegacyExplosionExempt(entity)) {
                continue;
            }
            double distance = Math.sqrt(entity.distanceToSqr(center));
            if (distance > range || level.clip(new ClipContext(
                    center,
                    new Vec3(entity.getX(), entity.getEyeY(), entity.getZ()),
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    entity)).getType() != HitResult.Type.MISS) {
                continue;
            }
            float damage = (float) (MK5_MAX_DAMAGE * (range - distance) / range);
            entity.invulnerableTime = 0;
            boolean hurt = entity.hurt(level.damageSources().source(HbmDamageTypes.NUCLEAR_BLAST), damage);
            entity.invulnerableTime = 0;
            entity.igniteForSeconds(5.0F);
            if (hurt) {
                Vec3 knockback = new Vec3(entity.getX() - center.x, entity.getEyeY() - center.y,
                        entity.getZ() - center.z);
                if (knockback.lengthSqr() > 0.0D) {
                    entity.setDeltaMovement(entity.getDeltaMovement().add(knockback.normalize().scale(0.2D)));
                    entity.hurtMarked = true;
                }
            }
        }
    }

    /** One exact legacy ExplosionHurtUtil.doRadiation pulse for Solinium. */
    static void applySoliniumRadiationPulse(ServerLevel level, Vec3 center, int radius) {
        AABB area = new AABB(center, center).inflate(radius);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            double distance = Math.sqrt(living.distanceToSqr(center));
            if (distance > radius) {
                continue;
            }
            double interpolation = 1.0D - distance / radius;
            float amount = (float) (15_000.0D + (250_000.0D - 15_000.0D) * interpolation);
            HbmLivingRadiation data = HbmLivingRadiation.get(living);
            data.addEnvironmentRadiation(amount);
            boolean protectedPlayer = living instanceof Player player
                    && (player.isCreative() || player.isSpectator() || player.tickCount < 200);
            if (!protectedPlayer && !com.reinhardt.hbm.radiation.RadiationEvents.isLegacyRadiationImmune(living)) {
                data.addRadiation((float) (amount * HbmArmorProtection.radiationMultiplier(living)));
            }
            HbmLivingRadiation.set(living, data);
        }
    }

    private static void playInitialSound(ServerLevel level, double x, double y, double z) {
        level.playSound(null, x, y, z, HbmSoundEvents.ENTITY_OLD_EXPLOSION.get(), SoundSource.HOSTILE, 10000.0F, 0.5F + level.random.nextFloat() * 0.1F);
        level.playSound(null, x, y, z, HbmSoundEvents.RBMK_EXPLOSION.get(), SoundSource.HOSTILE, 10000.0F, 0.8F + level.random.nextFloat() * 0.05F);
    }

    private static void spawnTorex(ServerLevel level, double x, double y, double z, int radius) {
        spawnTorex(level, x, y, z, torexScale(radius), 0);
    }

    private static float torexScale(int radius) {
        double scaledRadius = radius * 0.01D;
        double squirt = Math.sqrt(scaledRadius + 1.0D / ((scaledRadius + 2.0D) * (scaledRadius + 2.0D)))
                - 1.0D / (scaledRadius + 2.0D);
        return Mth.clamp((float) (squirt * 1.5D), 0.5F, 5.0F);
    }

    private static void spawnTorex(ServerLevel level, double x, double y, double z, float scale, int type) {
        NukeTorexEntity torex = new NukeTorexEntity(HbmEntityTypes.NUKE_TOREX.get(), level);
        torex.setPos(x, y, z);
        torex.setScale(scale);
        torex.setTorexType(type);
        level.addFreshEntity(torex);
    }

    private static int configuredInt(net.neoforged.neoforge.common.ModConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    private static void sendInitialParticles(ServerLevel level, double x, double y, double z) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) > 1000.0D * 1000.0D) {
                continue;
            }
            level.sendParticles(player, ParticleTypes.EXPLOSION_EMITTER, true, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(player, ParticleTypes.FLASH, true, x, y + 1.0D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(player, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, y + 8.0D, z, 120, 8.0D, 10.0D, 8.0D, 0.04D);
            level.sendParticles(player, ParticleTypes.LARGE_SMOKE, true, x, y + 2.0D, z, 96, 20.0D, 3.0D, 20.0D, 0.18D);
            level.sendParticles(player, ParticleTypes.FLAME, true, x, y + 1.0D, z, 80, 12.0D, 2.0D, 12.0D, 0.12D);
        }
    }

    /**
     * Exact per-dimension continuation state for ordinary MK5 explosions.
     * The legacy implementation persisted this state on an entity; using
     * SavedData keeps the same save/reload guarantee without leaving a hidden
     * entity or a JVM-global queue behind.
     */
    private static final class PersistentTasks extends SavedData {
        private static final String DATA_NAME = ReinhardtsHBM.MOD_ID + "_mk5_nuke_tasks";
        private static final Factory<PersistentTasks> FACTORY = new Factory<>(
                PersistentTasks::new, PersistentTasks::load);
        private final Queue<NukeTask> tasks = new ArrayDeque<>();

        private static PersistentTasks get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        }

        private void add(NukeTask task) {
            this.tasks.add(task);
            setDirty();
        }

        private int clear() {
            int cleared = this.tasks.size();
            this.tasks.forEach(NukeTask::suspend);
            this.tasks.clear();
            setDirty();
            return cleared;
        }

        private void tick(ServerLevel level) {
            NukeTask task = this.tasks.peek();
            if (task == null) {
                return;
            }
            if (task.tick(level)) {
                task.complete(level);
                this.tasks.remove();
            }
            setDirty();
        }

        private void suspendRuntimeWork() {
            this.tasks.forEach(NukeTask::suspend);
            setDirty();
        }

        private static PersistentTasks load(CompoundTag tag, HolderLookup.Provider registries) {
            PersistentTasks data = new PersistentTasks();
            ListTag list = tag.getList("tasks", Tag.TAG_COMPOUND);
            for (int index = 0; index < list.size(); index++) {
                NukeTask task = NukeTask.load(list.getCompound(index));
                if (task != null) {
                    data.tasks.add(task);
                }
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (NukeTask task : this.tasks) {
                list.add(task.save());
            }
            tag.put("tasks", list);
            return tag;
        }
    }

    private static final class NukeTask {
        private final Vec3 center;
        private final int strength;
        private final int length;
        private final boolean radiationEnabled;
        private final int falloutScale;
        private final EntityEffectMode entityEffectMode;
        private final CompletionMode completionMode;
        private final Long2LongOpenHashMap blockSampleCache = new Long2LongOpenHashMap();
        private final Queue<Long> pendingDestroy = new ArrayDeque<>();
        private final LongOpenHashSet queuedDestroy = new LongOpenHashSet();
        private final Queue<Long> pendingFluidCleanup = new ArrayDeque<>();
        private final LongOpenHashSet visitedFluidCleanup = new LongOpenHashSet();
        private final Map<Long, BitSet> destroyedBlockMasks = new HashMap<>();
        private final Queue<Long> pendingFluidProbeSections = new ArrayDeque<>();
        private final Queue<Long> pendingWaterloggedProbeSections = new ArrayDeque<>();
        private final Map<Long, ShortOpenHashSet> sectionUpdates = new HashMap<>();
        private final Queue<RayScan> readyRays = new ArrayDeque<>();
        private final Map<Long, Queue<RayScan>> pausedRaysByChunk = new HashMap<>();
        private final Queue<Long> chunkLoadQueue = new ArrayDeque<>();
        private final LongOpenHashSet queuedChunkLoads = new LongOpenHashSet();
        private final Map<Long, CompletableFuture<Boolean>> chunkLoadsInFlight = new HashMap<>();
        private final Map<Long, Long> chunkLoadRetryAt = new HashMap<>();
        private final Long2ObjectOpenHashMap<LevelChunk> loadedChunksThisTick = new Long2ObjectOpenHashMap<>();
        private final LongOpenHashSet missingChunksThisTick = new LongOpenHashSet();
        private final Long2ObjectOpenHashMap<LevelChunkSection> sectionsThisTick = new Long2ObjectOpenHashMap<>();
        private final BlockingQueue<RayBatch> directionBatches =
                new ArrayBlockingQueue<>(MK5_RAY_DIRECTION_BATCHES_AHEAD);
        private CompletableFuture<Void> directionPlanner;
        private CompletableFuture<List<Long>> sortFuture;
        private List<Long> sortingBatch;
        private RayBatch activeBatch;
        private int activeBatchIndex;
        private RayScan activeRay;
        private int rayDirectionsConsumed;
        private int pausedRayCount;
        private RayScan heldRayAtPauseLimit;
        private long heldRayChunkKey;
        private boolean hasMissingChunk;
        private long missingChunkKey;
        private DamagePulse activeDamagePulse;
        private boolean damageSweepRequested;
        private int damagePulseIndex;
        private boolean raysDone;
        private boolean terrainFinished;
        private boolean fluidBoundaryScanInitialized;
        private boolean resistanceCacheInvalidationPending;
        private boolean hasActiveFluidProbeSection;
        private long activeFluidProbeSection;
        private int activeFluidProbeIndex;
        private boolean hasActiveWaterloggedProbeSection;
        private long activeWaterloggedProbeSection;
        private int activeWaterloggedProbeIndex;
        private boolean falloutScheduled;
        private volatile boolean cancelled;
        private boolean completionDelivered;
        private long chunkRequestsStarted;
        private long lastOverrunLogMillis;

        private NukeTask(Vec3 center, int strength, int length, boolean radiationEnabled, int falloutScale,
                         EntityEffectMode entityEffectMode, CompletionMode completionMode) {
            this(center, strength, length, radiationEnabled, falloutScale, entityEffectMode, completionMode, true);
        }

        private NukeTask(Vec3 center, int strength, int length, boolean radiationEnabled, int falloutScale,
                         EntityEffectMode entityEffectMode, CompletionMode completionMode,
                         boolean startPlanner) {
            this.center = center;
            this.strength = strength;
            this.length = length;
            this.radiationEnabled = radiationEnabled;
            this.falloutScale = falloutScale;
            this.entityEffectMode = entityEffectMode;
            this.completionMode = completionMode;
            this.blockSampleCache.defaultReturnValue(CACHE_MISS);
            if (startPlanner) {
                startDirectionPlanner();
            }
        }

        private void startDirectionPlanner() {
            this.cancelled = false;
            if (this.raysDone) {
                this.directionPlanner = CompletableFuture.completedFuture(null);
            } else {
                this.directionPlanner = CompletableFuture.runAsync(this::createDirectionBatches, RAY_PLANNER);
            }
        }

        private boolean tick(ServerLevel level) {
            if (this.cancelled) {
                return true;
            }
            long tickStarted = System.nanoTime();
            long rayNanos = 0L;
            long destroyNanos = 0L;
            // The old MK5 runs one damage pass for every tick its terrain
            // explosion remains alive. Coalesce requests while a bounded pass
            // is still running: queuing one full snapshot per tick can build a
            // minutes-long backlog and make entities take the blast long after
            // detonation. The first pass was already completed synchronously
            // by scheduleInternal(), before this terrain task entered the
            // per-dimension queue.
            if (!this.terrainFinished) {
                this.damageSweepRequested = true;
            }
            processDamage(level);

            if (!this.terrainFinished) {
                this.loadedChunksThisTick.clear();
                this.missingChunksThisTick.clear();
                this.sectionsThisTick.clear();
                collectReadyChunkRays(level);
                dispatchChunkRequests(level);
                long rayStarted = System.nanoTime();
                if (!this.raysDone) {
                    scanRays(level, MK5_RAY_STEPS_PER_TICK);
                }
                rayNanos = System.nanoTime() - rayStarted;
                long destroyStarted = System.nanoTime();
                collectSortedDestroyBatch();
                applyPendingDestroy(level, MK5_BLOCK_UPDATES_PER_TICK);
                boolean structuralDestructionFinished = this.raysDone
                        && this.pendingDestroy.isEmpty()
                        && this.sortFuture == null;
                if (structuralDestructionFinished) {
                    applyPendingFluidCleanup(level, MK5_BLOCK_UPDATES_PER_TICK);
                }
                flushSectionUpdates(level);
                destroyNanos = System.nanoTime() - destroyStarted;
                this.terrainFinished = structuralDestructionFinished && fluidCleanupFinished();
                if (this.terrainFinished) {
                    this.visitedFluidCleanup.clear();
                    this.destroyedBlockMasks.clear();
                }
            }
            if (this.resistanceCacheInvalidationPending) {
                HbmRadiationWorlds.invalidateAllResistance(level);
                this.resistanceCacheInvalidationPending = false;
            }
            if (this.terrainFinished) {
                scheduleFallout(level);
            }
            long tickNanos = System.nanoTime() - tickStarted;
            long nowMillis = System.currentTimeMillis();
            if (tickNanos >= TimeUnit.MILLISECONDS.toNanos(50L)
                    && nowMillis - this.lastOverrunLogMillis >= 5_000L) {
                this.lastOverrunLogMillis = nowMillis;
                ReinhardtsHBM.LOGGER.warn(
                        "MK5 explosion tick overran 50 ms ({} ms total, {} ms rays, {} ms destruction; {} paused rays, {} chunk requests in flight, {} queued, {} requests started)",
                        TimeUnit.NANOSECONDS.toMillis(tickNanos),
                        TimeUnit.NANOSECONDS.toMillis(rayNanos),
                        TimeUnit.NANOSECONDS.toMillis(destroyNanos),
                        this.pausedRayCount,
                        this.chunkLoadsInFlight.size(),
                        this.chunkLoadQueue.size(),
                        this.chunkRequestsStarted);
            }
            return this.terrainFinished && this.activeDamagePulse == null && !this.damageSweepRequested;
        }

        private void complete(ServerLevel level) {
            if (completionDelivered) {
                return;
            }
            completionDelivered = true;
            if (completionMode == CompletionMode.TOM) {
                com.reinhardt.hbm.world.TomImpactSavedData.get(level).beginImpact();
            }
        }

        private void suspend() {
            this.cancelled = true;
            if (this.directionPlanner != null) {
                this.directionPlanner.cancel(true);
            }
            if (this.sortFuture != null) {
                this.sortFuture.cancel(true);
                this.sortFuture = null;
            }
            // clear() wakes a producer waiting for capacity. Logical progress
            // remains in rayDirectionsConsumed/activeRay and is persisted;
            // only derived asynchronous batches are discarded on unload.
            this.directionBatches.clear();
            this.activeBatch = null;
            this.activeDamagePulse = null;
            this.blockSampleCache.clear();
            this.loadedChunksThisTick.clear();
            this.missingChunksThisTick.clear();
            this.sectionsThisTick.clear();
            this.chunkLoadsInFlight.clear();
            this.chunkLoadQueue.clear();
            this.queuedChunkLoads.clear();
            for (long chunkKey : this.pausedRaysByChunk.keySet()) {
                enqueueChunkLoad(chunkKey);
            }
            if (this.heldRayAtPauseLimit != null) {
                enqueueChunkLoad(this.heldRayChunkKey);
            }
        }

        private void scheduleFallout(ServerLevel level) {
            if (this.falloutScheduled || this.falloutScale <= 0) {
                return;
            }
            this.falloutScheduled = true;
            BlockPos centerPos = BlockPos.containing(this.center);
            NuclearFalloutTerrainEffects.scheduleNuclearExplosion(level, centerPos, this.falloutScale);
        }

        private void processDamage(ServerLevel level) {
            long deadline = System.nanoTime() + MK5_DAMAGE_NANOS_PER_TICK;
            int processed = 0;
            while (processed < MK5_DAMAGE_ENTITIES_PER_TICK && System.nanoTime() < deadline) {
                if (this.activeDamagePulse == null) {
                    if (!this.damageSweepRequested) {
                        return;
                    }
                    this.damageSweepRequested = false;
                    this.activeDamagePulse = DamagePulse.capture(
                            level,
                            this.center,
                            entityEffectRange(),
                            this.damagePulseIndex++
                    );
                    if (System.nanoTime() >= deadline) {
                        return;
                    }
                }

                Entity entity = this.activeDamagePulse.next();
                if (entity == null) {
                    this.activeDamagePulse = null;
                    continue;
                }
                processed++;
                applyLegacyEntityEffect(level, entity, this.activeDamagePulse.index());
            }
        }

        private void applyInitialDamage(ServerLevel level) {
            DamagePulse initial = DamagePulse.capture(level, this.center, entityEffectRange(), 0);
            Entity entity;
            while ((entity = initial.next()) != null) {
                applyLegacyEntityEffect(level, entity, 0);
            }
            this.damagePulseIndex = 1;
        }

        private double entityEffectRange() {
            return this.entityEffectMode == EntityEffectMode.SOLINIUM_RADIATION
                    ? this.length
                    : this.length * 2.0D;
        }

        private void applyLegacyEntityEffect(ServerLevel level, Entity entity, int pulseIndex) {
            if (this.entityEffectMode == EntityEffectMode.SOLINIUM_RADIATION) {
                applySoliniumRadiation(entity);
            } else {
                applyLegacyDamage(level, entity, pulseIndex);
            }
        }

        private void applySoliniumRadiation(Entity entity) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                return;
            }
            double distance = Math.sqrt(living.distanceToSqr(this.center));
            if (distance > this.length) {
                return;
            }
            double interpolation = 1.0D - distance / this.length;
            float amount = (float) (15_000.0D + (250_000.0D - 15_000.0D) * interpolation);
            HbmLivingRadiation data = HbmLivingRadiation.get(living);
            // ContaminationUtil recorded the environmental reading before
            // checking creative mode, new-player protection, or immunity.
            data.addEnvironmentRadiation(amount);
            boolean protectedPlayer = living instanceof Player player
                    && (player.isCreative() || player.isSpectator() || player.tickCount < 200);
            if (!protectedPlayer
                    && !com.reinhardt.hbm.radiation.RadiationEvents.isLegacyRadiationImmune(living)) {
                data.addRadiation((float) (amount * HbmArmorProtection.radiationMultiplier(living)));
            }
            HbmLivingRadiation.set(living, data);
        }

        private void applyLegacyDamage(ServerLevel level, Entity entity, int pulseIndex) {
            if (!entity.isAlive() || isLegacyExplosionExempt(entity)) {
                return;
            }
            double range = this.length * 2.0D;
            double distance = Math.sqrt(entity.distanceToSqr(this.center));
            if (distance > range) {
                return;
            }
            // Legacy prompt radiation is resistance-attenuated independently
            // of the binary line-of-sight rule used by blast damage.
            if (pulseIndex == 0 && entity instanceof LivingEntity living) {
                applyPromptRadiation(level, living, distance, range);
            }
            if (isObstructed(level, entity)) {
                return;
            }

            float damage = (float) (MK5_MAX_DAMAGE * (range - distance) / range);
            // EntityDamageUtil.attackEntityFromNT(..., ignoreIFrame=true) in
            // 1.7.10 explicitly allowed every MK5 pulse through hurt immunity.
            entity.invulnerableTime = 0;
            boolean hurt = entity.hurt(level.damageSources().source(HbmDamageTypes.NUCLEAR_BLAST), damage);
            entity.invulnerableTime = 0;
            entity.igniteForSeconds(5.0F);

            if (hurt) {
                Vec3 knockback = new Vec3(
                        entity.getX() - this.center.x,
                        entity.getEyeY() - this.center.y,
                        entity.getZ() - this.center.z
                );
                if (knockback.lengthSqr() > 0.0D) {
                    entity.setDeltaMovement(entity.getDeltaMovement().add(knockback.normalize().scale(0.2D)));
                    entity.hurtMarked = true;
                }
            }
        }

        private boolean isObstructed(ServerLevel level, Entity entity) {
            Vec3 target = new Vec3(entity.getX(), entity.getEyeY(), entity.getZ());
            return level.clip(new ClipContext(
                    this.center,
                    target,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    entity
            )).getType() != HitResult.Type.MISS;
        }

        private void applyPromptRadiation(ServerLevel level, LivingEntity entity, double distance, double range) {
            if (!this.radiationEnabled || this.strength < 150) {
                return;
            }
            if (com.reinhardt.hbm.radiation.RadiationEvents.isLegacyRadiationImmune(entity)) {
                return;
            }
            Vec3 target = new Vec3(entity.getX(), entity.getEyeY(), entity.getZ());
            Vec3 ray = target.subtract(this.center);
            double lengthToEntity = ray.length();
            if (lengthToEntity <= 1.0D) {
                applyPromptDose(entity, HbmLivingRadiation.MAX_RADIATION);
                return;
            }
            Vec3 step = ray.normalize();
            float resistance = 1.0F;
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int i = 1; i < lengthToEntity; i++) {
                cursor.set(
                        (int) Math.floor(this.center.x + step.x * i),
                        (int) Math.floor(this.center.y + step.y * i),
                        (int) Math.floor(this.center.z + step.z * i)
                );
                if (!level.isLoaded(cursor) || cursor.getY() < level.getMinBuildHeight() || cursor.getY() >= level.getMaxBuildHeight()) {
                    continue;
                }
                resistance += Math.max(0.0F, level.getBlockState(cursor).getBlock().getExplosionResistance());
            }
            float rads = 2_500_000.0F;
            rads /= resistance;
            rads /= Math.max(1.0F, (float) (distance * distance));
            applyPromptDose(entity, Math.min(HbmLivingRadiation.MAX_RADIATION, rads));
        }

        /** Mirrors legacy RAD_BYPASS: the flash is visible in the received
         * radiation readout, bypasses armor, but creative/spectator/new-player
         * protection still prevents it from becoming accumulated body dose. */
        private static void applyPromptDose(LivingEntity entity, float amount) {
            HbmLivingRadiation data = HbmLivingRadiation.get(entity);
            data.addEnvironmentRadiation(amount);
            if (!(entity instanceof Player player
                    && (player.isCreative() || player.isSpectator() || player.tickCount < 200))) {
                data.addRadiation(amount);
            }
            HbmLivingRadiation.set(entity, data);
        }

        private static boolean isLegacyExplosionExempt(Entity entity) {
            return entity instanceof Cat
                    || entity instanceof Ocelot
                    || entity instanceof Player player && (player.isCreative() || player.isSpectator())
                    || entity instanceof JeremyShellEntity
                    || entity instanceof LegacyBulletEntity
                    || entity instanceof ChekhovBulletEntity
                    || entity instanceof LegacyBossProjectileEntity
                    || entity instanceof LegacyArtilleryShellEntity
                    || entity instanceof LegacyHimarsRocketEntity
                    || entity instanceof ShrapnelEntity
                    || entity instanceof LegacyGrenadeEntity
                    || entity instanceof UniversalGrenadeEntity
                    || entity instanceof TimedExplosiveEntity;
        }

        private void enqueueChunkLoad(long chunkKey) {
            if (this.chunkLoadsInFlight.containsKey(chunkKey) || !this.queuedChunkLoads.add(chunkKey)) {
                return;
            }
            this.chunkLoadQueue.add(chunkKey);
        }

        /**
         * Chunk requests are dispatched off-thread because ServerChunkCache's
         * synchronous getChunk path may wait for generation or disk IO. The
         * future only signals readiness: all block and section reads/writes
         * remain on the level tick thread.
         */
        private void dispatchChunkRequests(ServerLevel level) {
            int candidates = Math.min(this.chunkLoadQueue.size(), MK5_CHUNK_REQUESTS_DISPATCH_PER_TICK);
            while (candidates-- > 0 && !this.chunkLoadQueue.isEmpty()) {
                long chunkKey = this.chunkLoadQueue.remove();
                this.queuedChunkLoads.remove(chunkKey);
                if (this.chunkLoadsInFlight.containsKey(chunkKey)) {
                    continue;
                }
                int chunkX = ChunkPos.getX(chunkKey);
                int chunkZ = ChunkPos.getZ(chunkKey);
                LevelChunk loaded = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (loaded != null) {
                    this.loadedChunksThisTick.put(chunkKey, loaded);
                    readyRaysForChunk(chunkKey);
                    this.chunkLoadRetryAt.remove(chunkKey);
                    continue;
                }
                if (this.chunkLoadRetryAt.getOrDefault(chunkKey, Long.MIN_VALUE) > level.getGameTime()) {
                    enqueueChunkLoad(chunkKey);
                    continue;
                }
                CompletableFuture<Boolean> request = requestChunkAsync(level, chunkX, chunkZ);
                if (request == null) {
                    enqueueChunkLoad(chunkKey);
                    break;
                }
                this.chunkLoadsInFlight.put(chunkKey, request);
                this.chunkRequestsStarted++;
            }
        }

        private void collectReadyChunkRays(ServerLevel level) {
            if (this.heldRayAtPauseLimit != null) {
                long chunkKey = this.heldRayChunkKey;
                LevelChunk chunk = level.getChunkSource().getChunkNow(
                        ChunkPos.getX(chunkKey), ChunkPos.getZ(chunkKey));
                if (chunk != null) {
                    this.loadedChunksThisTick.put(chunkKey, chunk);
                    this.readyRays.add(this.heldRayAtPauseLimit);
                    this.heldRayAtPauseLimit = null;
                }
            }

            for (var iterator = this.chunkLoadsInFlight.entrySet().iterator(); iterator.hasNext();) {
                Map.Entry<Long, CompletableFuture<Boolean>> entry = iterator.next();
                CompletableFuture<Boolean> request = entry.getValue();
                long chunkKey = entry.getKey();
                int chunkX = ChunkPos.getX(chunkKey);
                int chunkZ = ChunkPos.getZ(chunkKey);
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk != null) {
                    this.loadedChunksThisTick.put(chunkKey, chunk);
                    readyRaysForChunk(chunkKey);
                    this.chunkLoadRetryAt.remove(chunkKey);
                }
                if (!request.isDone()) {
                    continue;
                }
                iterator.remove();
                if (chunk == null) {
                    this.chunkLoadRetryAt.put(chunkKey, level.getGameTime() + MK5_CHUNK_RETRY_DELAY_TICKS);
                }
            }
        }

        private void readyRaysForChunk(long chunkKey) {
            Queue<RayScan> paused = this.pausedRaysByChunk.remove(chunkKey);
            if (paused == null) {
                return;
            }
            this.pausedRayCount -= paused.size();
            this.readyRays.addAll(paused);
            this.chunkLoadRetryAt.remove(chunkKey);
        }

        private static CompletableFuture<Boolean> requestChunkAsync(ServerLevel level, int chunkX, int chunkZ) {
            if (!CHUNK_REQUEST_SLOTS.tryAcquire()) {
                return null;
            }
            CompletableFuture<ChunkResult<ChunkAccess>> request;
            try {
                request = CompletableFuture
                        .supplyAsync(() -> level.getChunkSource().getChunkFuture(
                                chunkX, chunkZ, ChunkStatus.FULL, true), CHUNK_REQUESTER)
                        .thenCompose(future -> future);
            } catch (RuntimeException exception) {
                CHUNK_REQUEST_SLOTS.release();
                return CompletableFuture.failedFuture(exception);
            }
            request.whenComplete((result, error) -> CHUNK_REQUEST_SLOTS.release());
            return request.handle((result, error) -> error == null
                    && result != null
                    && result.orElse(null) != null);
        }

        private static final class DamagePulse {
            private final List<Entity> entities;
            private final int index;
            private int cursor;

            private DamagePulse(List<Entity> entities, int index) {
                this.entities = entities;
                this.index = index;
            }

            private static DamagePulse capture(ServerLevel level, Vec3 center, double range, int index) {
                AABB area = new AABB(center, center).inflate(range);
                return new DamagePulse(level.getEntities((Entity) null, area, Entity::isAlive), index);
            }

            private Entity next() {
                return this.cursor < this.entities.size() ? this.entities.get(this.cursor++) : null;
            }

            private int index() {
                return this.index;
            }
        }

        private void scanRays(ServerLevel level, int maxSteps) {
            if (this.directionPlanner.isCompletedExceptionally() || this.directionPlanner.isCancelled()) {
                ReinhardtsHBM.LOGGER.error("Nuke ray planner failed; cancelling terrain destruction at {}", this.center);
                this.raysDone = true;
                this.blockSampleCache.clear();
                this.pendingDestroy.clear();
                this.queuedDestroy.clear();
                this.pendingFluidCleanup.clear();
                this.visitedFluidCleanup.clear();
                this.destroyedBlockMasks.clear();
                this.pendingFluidProbeSections.clear();
                this.hasActiveFluidProbeSection = false;
                this.pendingWaterloggedProbeSections.clear();
                this.hasActiveWaterloggedProbeSection = false;
                this.readyRays.clear();
                this.pausedRaysByChunk.clear();
                this.pausedRayCount = 0;
                this.heldRayAtPauseLimit = null;
                this.chunkLoadQueue.clear();
                this.queuedChunkLoads.clear();
                this.chunkLoadsInFlight.clear();
                this.sortFuture = null;
                return;
            }
            long deadline = System.nanoTime() + MK5_RAY_NANOS_PER_TICK;
            int steps = 0;
            while (steps < maxSteps) {
                if ((steps & 63) == 0 && System.nanoTime() >= deadline) {
                    return;
                }
                if (this.activeRay == null) {
                    if (!startNextRay()) {
                        if (allRayDirectionsConsumed()) {
                            this.raysDone = true;
                            this.blockSampleCache.clear();
                            flushDestroySort();
                        }
                        return;
                    }
                }
                int advanced = this.activeRay.step(level, this.center, this.blockSampleCache);
                if (advanced < 0) {
                    if (!this.hasMissingChunk) {
                        return;
                    }
                    long missingChunk = this.missingChunkKey;
                    this.hasMissingChunk = false;
                    if (this.pausedRayCount < MK5_MAX_PAUSED_RAYS) {
                        this.pausedRaysByChunk.computeIfAbsent(missingChunk, unused -> new ArrayDeque<>())
                                .add(this.activeRay);
                        this.pausedRayCount++;
                        this.activeRay = null;
                    } else {
                        // Keep one overflow ray in place. Ready rays still run;
                        // when one completes its chunk load it will free a
                        // bounded waiting slot and this ray can be parked too.
                        enqueueChunkLoad(missingChunk);
                        this.heldRayAtPauseLimit = this.activeRay;
                        this.heldRayChunkKey = missingChunk;
                        this.activeRay = null;
                    }
                    steps++;
                    continue;
                }
                steps += advanced;
                if (this.activeRay.done()) {
                    this.activeRay = null;
                }
                if (this.pendingDestroy.size() >= MK5_DESTROY_BATCH_SIZE) {
                    flushDestroySort();
                }
            }
        }

        private boolean startNextRay() {
            while (true) {
                if (!this.readyRays.isEmpty()) {
                    this.activeRay = this.readyRays.remove();
                    return true;
                }
                if (this.heldRayAtPauseLimit != null) {
                    if (this.pausedRayCount >= MK5_MAX_PAUSED_RAYS) {
                        return false;
                    }
                    long chunkKey = this.heldRayChunkKey;
                    this.pausedRaysByChunk.computeIfAbsent(chunkKey, unused -> new ArrayDeque<>())
                            .add(this.heldRayAtPauseLimit);
                    this.pausedRayCount++;
                    this.heldRayAtPauseLimit = null;
                    enqueueChunkLoad(chunkKey);
                }
                if (this.pausedRayCount >= MK5_MAX_PAUSED_RAYS) {
                    return false;
                }
                if (this.activeBatch != null && this.activeBatchIndex < this.activeBatch.count()) {
                    int index = this.activeBatchIndex++;
                    this.activeRay = new RayScan(
                            this.activeBatch.xs()[index],
                            this.activeBatch.ys()[index],
                            this.activeBatch.zs()[index],
                            this.strength,
                            this.length);
                    this.rayDirectionsConsumed++;
                    return true;
                }
                this.activeBatch = this.directionBatches.poll();
                this.activeBatchIndex = 0;
                if (this.activeBatch == null) {
                    return false;
                }
            }
        }

        private boolean allRayDirectionsConsumed() {
            return this.directionPlanner.isDone()
                    && this.activeBatch == null
                    && this.directionBatches.isEmpty()
                    && this.readyRays.isEmpty()
                    && this.pausedRayCount == 0
                    && this.heldRayAtPauseLimit == null;
        }

        private void applyPendingDestroy(ServerLevel level, int maxUpdates) {
            Map<Long, LinkedHashMap<Long, List<Long>>> positionsByChunkAndSection = new LinkedHashMap<>();
            int collected = 0;
            while (collected < maxUpdates && !this.pendingDestroy.isEmpty()) {
                long packedPos = this.pendingDestroy.remove();
                this.queuedDestroy.remove(packedPos);
                BlockPos pos = BlockPos.of(packedPos);
                int chunkX = SectionPos.blockToSectionCoord(pos.getX());
                int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
                long chunkKey = ChunkPos.asLong(chunkX, chunkZ);
                long sectionKey = SectionPos.asLong(
                        chunkX, SectionPos.blockToSectionCoord(pos.getY()), chunkZ);
                positionsByChunkAndSection
                        .computeIfAbsent(chunkKey, unused -> new LinkedHashMap<>())
                        .computeIfAbsent(sectionKey, unused -> new ArrayList<>())
                        .add(packedPos);
                collected++;
            }
            if (positionsByChunkAndSection.isEmpty()) {
                return;
            }

            List<DestroySectionBatch> sectionBatches = new ArrayList<>();
            for (Map.Entry<Long, LinkedHashMap<Long, List<Long>>> chunkEntry
                    : positionsByChunkAndSection.entrySet()) {
                for (Map.Entry<Long, List<Long>> sectionEntry : chunkEntry.getValue().entrySet()) {
                    sectionBatches.add(new DestroySectionBatch(
                            chunkEntry.getKey(), sectionEntry.getKey(), sectionEntry.getValue()));
                }
            }

            // Grouping is bounded by maxUpdates and is not allowed to consume
            // the whole mutation slice; otherwise a highly scattered batch
            // could be regrouped forever without ever applying a block.
            long deadline = System.nanoTime() + MK5_BLOCK_UPDATE_NANOS_PER_TICK;
            int checked = 0;
            List<Long> deferred = new ArrayList<>();
            long activeChunkKey = Long.MIN_VALUE;
            LevelChunk activeChunk = null;
            boolean activeChunkChanged = false;
            boolean budgetExhausted = false;
            for (int batchIndex = 0; batchIndex < sectionBatches.size(); batchIndex++) {
                DestroySectionBatch batch = sectionBatches.get(batchIndex);
                if ((checked & 7) == 0 && System.nanoTime() >= deadline) {
                    appendRemainingDestroyBatches(deferred, sectionBatches, batchIndex);
                    budgetExhausted = true;
                    break;
                }

                if (batch.chunkKey() != activeChunkKey) {
                    if (activeChunk != null && activeChunkChanged) {
                        activeChunk.setUnsaved(true);
                    }
                    activeChunkKey = batch.chunkKey();
                    activeChunk = chunkForSample(level,
                            ChunkPos.getX(activeChunkKey), ChunkPos.getZ(activeChunkKey));
                    activeChunkChanged = false;
                }
                List<Long> positions = batch.positions();
                if (activeChunk == null) {
                    deferred.addAll(positions);
                    checked += positions.size();
                    continue;
                }

                SectionPos sectionPos = SectionPos.of(batch.sectionKey());
                int sectionIndex = level.getSectionIndex(sectionPos.minBlockY());
                if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                    checked += positions.size();
                    continue;
                }
                LevelChunkSection section = activeChunk.getSection(sectionIndex);
                ShortOpenHashSet sectionChanges = null;
                BitSet destroyedMask = this.destroyedBlockMasks.get(batch.sectionKey());
                for (int positionIndex = 0; positionIndex < positions.size(); positionIndex++) {
                    if ((checked & 7) == 0 && System.nanoTime() >= deadline) {
                        deferred.addAll(positions.subList(positionIndex, positions.size()));
                        appendRemainingDestroyBatches(deferred, sectionBatches, batchIndex + 1);
                        budgetExhausted = true;
                        break;
                    }
                    long packedPos = positions.get(positionIndex);
                    BlockPos pos = BlockPos.of(packedPos);
                    BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
                    checked++;
                    if (state.isAir() || state.is(Blocks.BEDROCK)
                            || state.getBlock().getExplosionResistance() >= 3_600_000.0F) {
                        continue;
                    }

                    boolean containsFluid = containsFluid(state);
                    if (state.hasBlockEntity()) {
                        activeChunk.removeBlockEntity(pos);
                    }
                    section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15,
                            Blocks.AIR.defaultBlockState(), false);
                    if (sectionChanges == null) {
                        sectionChanges = this.sectionUpdates.computeIfAbsent(
                                batch.sectionKey(), unused -> new ShortOpenHashSet());
                    }
                    sectionChanges.add(SectionPos.sectionRelativePos(pos));
                    if (destroyedMask == null) {
                        destroyedMask = this.destroyedBlockMasks.computeIfAbsent(
                                batch.sectionKey(), unused -> new BitSet(16 * 16 * 16));
                    }
                    destroyedMask.set(localBlockIndex(pos.getX(), pos.getY(), pos.getZ()));
                    if (containsFluid && this.visitedFluidCleanup.add(packedPos)) {
                        this.pendingFluidCleanup.add(packedPos);
                    }
                    activeChunkChanged = true;
                }
                if (activeChunkChanged) {
                    this.resistanceCacheInvalidationPending = true;
                }
                if (budgetExhausted) {
                    break;
                }
            }
            if (activeChunk != null && activeChunkChanged) {
                activeChunk.setUnsaved(true);
            }
            for (long pos : deferred) {
                if (this.queuedDestroy.add(pos)) {
                    this.pendingDestroy.add(pos);
                }
            }
        }

        private static void appendRemainingDestroyBatches(List<Long> destination,
                                                          List<DestroySectionBatch> batches,
                                                          int startIndex) {
            for (int index = startIndex; index < batches.size(); index++) {
                destination.addAll(batches.get(index).positions());
            }
        }

        /**
         * Direct section writes deliberately avoid millions of neighbour
         * updates, but that also means a liquid source between two rays can
         * remain suspended after the surrounding terrain is gone. Keep an
         * exact per-section mask of blocks this blast really removed, scan
         * those sections and their six face neighbours, then seed the
         * connected cleanup from surviving liquids on that boundary.
         *
         * Direct liquid in an intact sealed vessel is not a boundary seed.
         * Fluids are a separate case: any fluid block or waterlogged block
         * inside the exact blast sphere must be removed, including positions
         * missed between destruction rays. Sphere sections are palette-filtered
         * before the bounded block-level scan.
         */
        private void applyPendingFluidCleanup(ServerLevel level, int maxUpdates) {
            if (!this.fluidBoundaryScanInitialized) {
                initializeFluidBoundaryScan(level);
            }

            int cleaned = 0;
            int scanned = 0;
            LongOpenHashSet deferredFluidOriginsThisTick = new LongOpenHashSet();
            long deadline = System.nanoTime() + MK5_BLOCK_UPDATE_NANOS_PER_TICK;
            while (cleaned < maxUpdates && scanned < MK5_RAY_STEPS_PER_TICK) {
                if (((cleaned + scanned) & 7) == 0 && System.nanoTime() >= deadline) {
                    return;
                }

                if (!this.pendingFluidCleanup.isEmpty()) {
                    long originKey = this.pendingFluidCleanup.remove();
                    if (deferredFluidOriginsThisTick.contains(originKey)) {
                        this.pendingFluidCleanup.add(originKey);
                        return;
                    }
                    BlockPos origin = BlockPos.of(originKey);
                    boolean retryOrigin = false;
                    for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                        BlockPos adjacent = origin.relative(direction);
                        if (!intersectsExplosionSphere(adjacent)) {
                            continue;
                        }
                        long packed = adjacent.asLong();
                        if (this.visitedFluidCleanup.contains(packed)) {
                            continue;
                        }
                        this.hasMissingChunk = false;
                        if (fastDestroyFluid(level, adjacent)) {
                            this.visitedFluidCleanup.add(packed);
                            this.pendingFluidCleanup.add(packed);
                        } else if (this.hasMissingChunk) {
                            retryOrigin = true;
                            break;
                        }
                    }
                    if (retryOrigin) {
                        deferredFluidOriginsThisTick.add(originKey);
                        this.pendingFluidCleanup.add(originKey);
                    }
                    cleaned++;
                    continue;
                }

                if (!this.hasActiveFluidProbeSection && !this.pendingFluidProbeSections.isEmpty()) {
                    Long sectionKey = this.pendingFluidProbeSections.poll();
                    this.activeFluidProbeSection = sectionKey;
                    this.activeFluidProbeIndex = 0;
                    this.hasActiveFluidProbeSection = true;
                }

                if (this.hasActiveFluidProbeSection) {
                    SectionPos sectionPos = SectionPos.of(this.activeFluidProbeSection);
                    LevelChunk chunk = level.getChunkSource().getChunkNow(sectionPos.x(), sectionPos.z());
                    if (chunk == null) {
                        enqueueChunkLoad(ChunkPos.asLong(sectionPos.x(), sectionPos.z()));
                        return;
                    }
                    int sectionIndex = level.getSectionIndex(sectionPos.minBlockY());
                    if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                        finishActiveFluidProbeSection();
                        continue;
                    }
                    LevelChunkSection section = chunk.getSection(sectionIndex);
                    if (this.activeFluidProbeIndex == 0
                            && !section.maybeHas(NukeTask::containsFluid)) {
                        finishActiveFluidProbeSection();
                        continue;
                    }

                    int localIndex = this.activeFluidProbeIndex++;
                    scanned++;
                    int localX = localIndex & 15;
                    int localZ = (localIndex >>> 4) & 15;
                    int localY = (localIndex >>> 8) & 15;
                    BlockState state = section.getBlockState(localX, localY, localZ);
                    if (containsFluid(state)) {
                        int x = sectionPos.minBlockX() + localX;
                        int y = sectionPos.minBlockY() + localY;
                        int z = sectionPos.minBlockZ() + localZ;
                        BlockPos fluidPos = new BlockPos(x, y, z);
                        if (intersectsExplosionSphere(fluidPos)
                                && (wasDestroyedByBlast(x, y, z) || touchesDestroyedBlastBlock(x, y, z))) {
                            long packed = fluidPos.asLong();
                            if (this.visitedFluidCleanup.add(packed)) {
                                if (fastDestroyFluid(level, fluidPos)) {
                                    this.pendingFluidCleanup.add(packed);
                                    cleaned++;
                                } else {
                                    this.visitedFluidCleanup.remove(packed);
                                }
                            }
                        }
                    }

                    if (this.activeFluidProbeIndex >= 16 * 16 * 16) {
                        finishActiveFluidProbeSection();
                    }
                    continue;
                }

                if (!this.hasActiveWaterloggedProbeSection && !this.pendingWaterloggedProbeSections.isEmpty()) {
                    Long sectionKey = this.pendingWaterloggedProbeSections.poll();
                    this.activeWaterloggedProbeSection = sectionKey;
                    this.activeWaterloggedProbeIndex = 0;
                    this.hasActiveWaterloggedProbeSection = true;
                }
                if (!this.hasActiveWaterloggedProbeSection) {
                    return;
                }

                SectionPos sectionPos = SectionPos.of(this.activeWaterloggedProbeSection);
                LevelChunk chunk = level.getChunkSource().getChunkNow(sectionPos.x(), sectionPos.z());
                if (chunk == null) {
                    // Do not finish a blast while an in-sphere section remains
                    // unchecked. Request it asynchronously and keep this probe
                    // cursor in place; never synchronously load on the tick.
                    enqueueChunkLoad(ChunkPos.asLong(sectionPos.x(), sectionPos.z()));
                    return;
                }
                int sectionIndex = level.getSectionIndex(sectionPos.minBlockY());
                if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                    finishActiveWaterloggedProbeSection();
                    continue;
                }
                LevelChunkSection section = chunk.getSection(sectionIndex);
                if (this.activeWaterloggedProbeIndex == 0
                        && !section.maybeHas(NukeTask::containsFluid)) {
                    finishActiveWaterloggedProbeSection();
                    continue;
                }

                int localIndex = this.activeWaterloggedProbeIndex++;
                scanned++;
                int localX = localIndex & 15;
                int localZ = (localIndex >>> 4) & 15;
                int localY = (localIndex >>> 8) & 15;
                BlockState state = section.getBlockState(localX, localY, localZ);
                if (containsFluid(state)) {
                    BlockPos waterloggedPos = new BlockPos(
                            sectionPos.minBlockX() + localX,
                            sectionPos.minBlockY() + localY,
                            sectionPos.minBlockZ() + localZ);
                    if (intersectsExplosionSphere(waterloggedPos)) {
                        long packed = waterloggedPos.asLong();
                        if (this.visitedFluidCleanup.add(packed)) {
                            if (fastDestroyFluid(level, waterloggedPos)) {
                                this.pendingFluidCleanup.add(packed);
                                cleaned++;
                            } else {
                                this.visitedFluidCleanup.remove(packed);
                            }
                        }
                    }
                }

                if (this.activeWaterloggedProbeIndex >= 16 * 16 * 16) {
                    finishActiveWaterloggedProbeSection();
                }
            }
        }

        private void initializeFluidBoundaryScan(ServerLevel level) {
            this.fluidBoundaryScanInitialized = true;
            LongOpenHashSet candidateSections = new LongOpenHashSet();
            for (long sectionKey : this.destroyedBlockMasks.keySet()) {
                SectionPos sectionPos = SectionPos.of(sectionKey);
                int sectionX = sectionPos.x();
                int sectionY = sectionPos.y();
                int sectionZ = sectionPos.z();
                candidateSections.add(sectionKey);
                candidateSections.add(SectionPos.asLong(sectionX - 1, sectionY, sectionZ));
                candidateSections.add(SectionPos.asLong(sectionX + 1, sectionY, sectionZ));
                candidateSections.add(SectionPos.asLong(sectionX, sectionY - 1, sectionZ));
                candidateSections.add(SectionPos.asLong(sectionX, sectionY + 1, sectionZ));
                candidateSections.add(SectionPos.asLong(sectionX, sectionY, sectionZ - 1));
                candidateSections.add(SectionPos.asLong(sectionX, sectionY, sectionZ + 1));
            }
            for (long sectionKey : candidateSections) {
                this.pendingFluidProbeSections.add(sectionKey);
            }

            int minSectionX = SectionPos.blockToSectionCoord(Mth.floor(this.center.x - this.length) - 1);
            int maxSectionX = SectionPos.blockToSectionCoord(Mth.floor(this.center.x + this.length));
            int minSectionZ = SectionPos.blockToSectionCoord(Mth.floor(this.center.z - this.length) - 1);
            int maxSectionZ = SectionPos.blockToSectionCoord(Mth.floor(this.center.z + this.length));
            int minSectionY = SectionPos.blockToSectionCoord(Math.max(
                    level.getMinBuildHeight(), Mth.floor(this.center.y - this.length) - 1));
            int maxSectionY = SectionPos.blockToSectionCoord(Math.min(
                    level.getMaxBuildHeight() - 1, Mth.floor(this.center.y + this.length)));
            for (int sectionX = minSectionX; sectionX <= maxSectionX; sectionX++) {
                for (int sectionZ = minSectionZ; sectionZ <= maxSectionZ; sectionZ++) {
                    for (int sectionY = minSectionY; sectionY <= maxSectionY; sectionY++) {
                        if (sectionIntersectsExplosionSphere(sectionX, sectionY, sectionZ)) {
                            this.pendingWaterloggedProbeSections.add(SectionPos.asLong(sectionX, sectionY, sectionZ));
                        }
                    }
                }
            }
        }

        private void finishActiveFluidProbeSection() {
            this.hasActiveFluidProbeSection = false;
            this.activeFluidProbeIndex = 0;
        }

        private void finishActiveWaterloggedProbeSection() {
            this.hasActiveWaterloggedProbeSection = false;
            this.activeWaterloggedProbeIndex = 0;
        }

        private boolean fluidCleanupFinished() {
            return this.fluidBoundaryScanInitialized
                    && this.pendingFluidCleanup.isEmpty()
                    && this.pendingFluidProbeSections.isEmpty()
                    && !this.hasActiveFluidProbeSection
                    && this.pendingWaterloggedProbeSections.isEmpty()
                    && !this.hasActiveWaterloggedProbeSection;
        }

        private boolean touchesDestroyedBlastBlock(int x, int y, int z) {
            return wasDestroyedByBlast(x - 1, y, z)
                    || wasDestroyedByBlast(x + 1, y, z)
                    || wasDestroyedByBlast(x, y - 1, z)
                    || wasDestroyedByBlast(x, y + 1, z)
                    || wasDestroyedByBlast(x, y, z - 1)
                    || wasDestroyedByBlast(x, y, z + 1);
        }

        private boolean wasDestroyedByBlast(int x, int y, int z) {
            long sectionKey = SectionPos.asLong(
                    SectionPos.blockToSectionCoord(x),
                    SectionPos.blockToSectionCoord(y),
                    SectionPos.blockToSectionCoord(z));
            BitSet destroyed = this.destroyedBlockMasks.get(sectionKey);
            return destroyed != null && destroyed.get(localBlockIndex(x, y, z));
        }

        private static int localBlockIndex(int x, int y, int z) {
            return ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
        }

        /** True when the unit block volume intersects the exact blast sphere. */
        private boolean intersectsExplosionSphere(BlockPos pos) {
            double dx = Math.max(0.0D, Math.abs(this.center.x - (pos.getX() + 0.5D)) - 0.5D);
            double dy = Math.max(0.0D, Math.abs(this.center.y - (pos.getY() + 0.5D)) - 0.5D);
            double dz = Math.max(0.0D, Math.abs(this.center.z - (pos.getZ() + 0.5D)) - 0.5D);
            return dx * dx + dy * dy + dz * dz <= (double) this.length * this.length;
        }

        /** True when the complete section volume intersects the exact blast sphere. */
        private boolean sectionIntersectsExplosionSphere(int sectionX, int sectionY, int sectionZ) {
            double minX = SectionPos.sectionToBlockCoord(sectionX);
            double minY = SectionPos.sectionToBlockCoord(sectionY);
            double minZ = SectionPos.sectionToBlockCoord(sectionZ);
            double dx = distanceToInterval(this.center.x, minX, minX + 16.0D);
            double dy = distanceToInterval(this.center.y, minY, minY + 16.0D);
            double dz = distanceToInterval(this.center.z, minZ, minZ + 16.0D);
            return dx * dx + dy * dy + dz * dz <= (double) this.length * this.length;
        }

        private static double distanceToInterval(double value, double min, double max) {
            return value < min ? min - value : value > max ? value - max : 0.0D;
        }

        private static boolean isWaterlogged(BlockState state) {
            return state.hasProperty(BlockStateProperties.WATERLOGGED)
                    && state.getValue(BlockStateProperties.WATERLOGGED);
        }

        private static boolean containsFluid(BlockState state) {
            return !state.getFluidState().isEmpty() || isWaterlogged(state);
        }

        private void flushSectionUpdates(ServerLevel level) {
            if (this.sectionUpdates.isEmpty()) {
                return;
            }
            for (Map.Entry<Long, ShortOpenHashSet> entry : List.copyOf(this.sectionUpdates.entrySet())) {
                long sectionKey = entry.getKey();
                ShortSet positions = entry.getValue();
                if (positions.isEmpty()) {
                    this.sectionUpdates.remove(sectionKey);
                    continue;
                }
                SectionPos sectionPos = SectionPos.of(sectionKey);
                LevelChunk chunk = level.getChunkSource().getChunkNow(sectionPos.chunk().x, sectionPos.chunk().z);
                if (chunk == null) {
                    continue;
                }
                int sectionIndex = level.getSectionIndex(sectionPos.minBlockY());
                if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                    this.sectionUpdates.remove(sectionKey);
                    continue;
                }
                LevelChunkSection section = chunk.getSection(sectionIndex);
                ClientboundSectionBlocksUpdatePacket packet = new ClientboundSectionBlocksUpdatePacket(sectionPos, positions, section);
                for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(sectionPos.chunk(), false)) {
                    player.connection.send(packet);
                }
                this.sectionUpdates.remove(sectionKey);
            }
        }

        private void flushDestroySort() {
            if (this.sortFuture != null || this.pendingDestroy.isEmpty()) {
                return;
            }
            List<Long> batch = new ArrayList<>(this.pendingDestroy.size());
            while (!this.pendingDestroy.isEmpty()) {
                batch.add(this.pendingDestroy.remove());
            }
            int centerChunkX = BlockPos.containing(this.center).getX() >> 4;
            int centerChunkZ = BlockPos.containing(this.center).getZ() >> 4;
            this.sortingBatch = batch;
            this.sortFuture = CompletableFuture.supplyAsync(() -> sortByChunkDistance(batch, centerChunkX, centerChunkZ), PLANNER);
        }

        private void collectSortedDestroyBatch() {
            if (this.sortFuture == null || !this.sortFuture.isDone()) {
                return;
            }
            if (this.sortFuture.isCompletedExceptionally() || this.sortFuture.isCancelled()) {
                ReinhardtsHBM.LOGGER.error("Nuke destruction sorter failed; continuing unsorted at {}", this.center);
                if (this.sortingBatch != null) {
                    this.pendingDestroy.addAll(this.sortingBatch);
                }
                this.sortingBatch = null;
                this.sortFuture = null;
                return;
            }
            this.pendingDestroy.addAll(this.sortFuture.join());
            this.sortingBatch = null;
            this.sortFuture = null;
        }

        private List<Long> sortByChunkDistance(List<Long> batch, int centerChunkX, int centerChunkZ) {
            synchronized (batch) {
                batch.sort((a, b) -> {
                    BlockPos posA = BlockPos.of(a);
                    BlockPos posB = BlockPos.of(b);
                    int distA = Math.abs((posA.getX() >> 4) - centerChunkX) + Math.abs((posA.getZ() >> 4) - centerChunkZ);
                    int distB = Math.abs((posB.getX() >> 4) - centerChunkX) + Math.abs((posB.getZ() >> 4) - centerChunkZ);
                    return Integer.compare(distA, distB);
                });
            }
            return batch;
        }

        private boolean destroyCollected(ServerLevel level, long packedPos, boolean tip) {
            BlockPos pos = BlockPos.of(packedPos);
            if (!level.isLoaded(pos)) {
                return false;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BEDROCK)) {
                return false;
            }
            if (state.getBlock().getExplosionResistance() >= 3_600_000.0F) {
                return false;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), tip ? 3 : 2);
            HbmRadiationWorlds.invalidateResistance(level, pos);
            return true;
        }

        private boolean fastDestroyFluid(ServerLevel level, BlockPos pos) {
            int chunkX = SectionPos.blockToSectionCoord(pos.getX());
            int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk == null) {
                this.hasMissingChunk = true;
                this.missingChunkKey = ChunkPos.asLong(chunkX, chunkZ);
                enqueueChunkLoad(ChunkPos.asLong(chunkX, chunkZ));
                return false;
            }
            int sectionIndex = level.getSectionIndex(pos.getY());
            if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                return false;
            }
            LevelChunkSection section = chunk.getSection(sectionIndex);
            BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
            // A waterlogged state is removed as one complete block: the blast
            // must not leave the solid shell behind after evaporating its water.
            if (!containsFluid(state)) {
                return false;
            }
            if (state.hasBlockEntity()) {
                chunk.removeBlockEntity(pos);
            }
            section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15,
                    Blocks.AIR.defaultBlockState(), false);
            chunk.setUnsaved(true);
            long sectionKey = SectionPos.asLong(
                    SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getY()),
                    SectionPos.blockToSectionCoord(pos.getZ())
            );
            this.sectionUpdates.computeIfAbsent(sectionKey, unused -> new ShortOpenHashSet())
                    .add(SectionPos.sectionRelativePos(pos));
            this.resistanceCacheInvalidationPending = true;
            return true;
        }

        private float masqueradeResistance(BlockState state) {
            if (state.is(Blocks.SANDSTONE)) {
                return Blocks.STONE.getExplosionResistance();
            }
            if (state.is(Blocks.OBSIDIAN)) {
                return Blocks.STONE.getExplosionResistance() * 3.0F;
            }
            return state.getBlock().getExplosionResistance();
        }

        private static long encodeSample(BlockSample sample) {
            long encoded = Float.floatToRawIntBits(sample.resistance()) & 0xffffffffL;
            if (sample.air()) {
                encoded |= SAMPLE_AIR;
            }
            if (sample.fluidEmpty()) {
                encoded |= SAMPLE_FLUID_EMPTY;
            }
            return encoded;
        }

        private static BlockSample decodeSample(long encoded) {
            float resistance = Float.intBitsToFloat((int) (encoded & 0xffffffffL));
            return new BlockSample(resistance, (encoded & SAMPLE_AIR) != 0L, (encoded & SAMPLE_FLUID_EMPTY) != 0L);
        }

        private BlockSample sampleBlock(ServerLevel level, BlockPos.MutableBlockPos cursor, Long2LongOpenHashMap cache, int x, int y, int z) {
            long key = BlockPos.asLong(x, y, z);
            long encoded = cache.get(key);
            if (encoded != CACHE_MISS) {
                return decodeSample(encoded);
            }
            LevelChunk chunk = chunkForSample(level,
                    SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
            if (chunk == null) {
                return null;
            }
            BlockState state = Blocks.AIR.defaultBlockState();
            int sectionIndex = level.getSectionIndex(y);
            if (chunk != null && sectionIndex >= 0 && sectionIndex < level.getSectionsCount()) {
                long sectionKey = SectionPos.asLong(
                        SectionPos.blockToSectionCoord(x),
                        SectionPos.blockToSectionCoord(y),
                        SectionPos.blockToSectionCoord(z));
                LevelChunkSection section = this.sectionsThisTick.get(sectionKey);
                if (section == null) {
                    section = chunk.getSection(sectionIndex);
                    this.sectionsThisTick.put(sectionKey, section);
                }
                state = section.getBlockState(x & 15, y & 15, z & 15);
            }
            BlockSample sample = new BlockSample(masqueradeResistance(state), state.isAir(), state.getFluidState().isEmpty());
            cache.put(key, encodeSample(sample));
            return sample;
        }

        /** Never treat an unloaded chunk as air or synchronously generate it. */
        private LevelChunk chunkForSample(ServerLevel level, int chunkX, int chunkZ) {
            long chunkKey = ChunkPos.asLong(chunkX, chunkZ);
            LevelChunk cached = this.loadedChunksThisTick.get(chunkKey);
            if (cached != null) {
                return cached;
            }
            if (this.missingChunksThisTick.contains(chunkKey)) {
                this.hasMissingChunk = true;
                this.missingChunkKey = chunkKey;
                return null;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (chunk != null) {
                this.loadedChunksThisTick.put(chunkKey, chunk);
                return chunk;
            }
            this.missingChunksThisTick.add(chunkKey);
            this.hasMissingChunk = true;
            this.missingChunkKey = chunkKey;
            enqueueChunkLoad(chunkKey);
            return null;
        }

        private record BlockSample(float resistance, boolean air, boolean fluidEmpty) {
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putDouble("centerX", this.center.x);
            tag.putDouble("centerY", this.center.y);
            tag.putDouble("centerZ", this.center.z);
            tag.putInt("strength", this.strength);
            tag.putInt("length", this.length);
            tag.putBoolean("radiationEnabled", this.radiationEnabled);
            tag.putInt("falloutScale", this.falloutScale);
            tag.putString("entityEffectMode", this.entityEffectMode.name());
            tag.putString("completionMode", this.completionMode.name());
            tag.putInt("rayDirectionsConsumed", this.rayDirectionsConsumed);
            tag.putInt("rayDirectionLayout", MK5_RAY_DIRECTION_LAYOUT);
            tag.putInt("fluidProbeLayout", MK5_FLUID_PROBE_LAYOUT);
            tag.putInt("damagePulseIndex", this.damagePulseIndex);
            tag.putBoolean("damageSweepRequested",
                    this.damageSweepRequested || this.activeDamagePulse != null);
            tag.putBoolean("raysDone", this.raysDone);
            tag.putBoolean("terrainFinished", this.terrainFinished);
            tag.putBoolean("fluidBoundaryScanInitialized", this.fluidBoundaryScanInitialized);
            tag.putBoolean("hasActiveFluidProbeSection", this.hasActiveFluidProbeSection);
            tag.putLong("activeFluidProbeSection", this.activeFluidProbeSection);
            tag.putInt("activeFluidProbeIndex", this.activeFluidProbeIndex);
            tag.putBoolean("hasActiveWaterloggedProbeSection", this.hasActiveWaterloggedProbeSection);
            tag.putLong("activeWaterloggedProbeSection", this.activeWaterloggedProbeSection);
            tag.putInt("activeWaterloggedProbeIndex", this.activeWaterloggedProbeIndex);
            tag.putBoolean("falloutScheduled", this.falloutScheduled);
            tag.putBoolean("completionDelivered", this.completionDelivered);
            tag.putLongArray("pendingDestroy", toLongArray(this.pendingDestroy));
            tag.putLongArray("pendingFluidCleanup", toLongArray(this.pendingFluidCleanup));
            tag.putLongArray("visitedFluidCleanup", this.visitedFluidCleanup.toLongArray());
            tag.putLongArray("pendingFluidProbeSections", toLongArray(this.pendingFluidProbeSections));
            tag.putLongArray("pendingWaterloggedProbeSections", toLongArray(this.pendingWaterloggedProbeSections));
            if (this.sortingBatch != null) {
                synchronized (this.sortingBatch) {
                    tag.putLongArray("sortingBatch", toLongArray(this.sortingBatch));
                }
            }
            if (this.activeRay != null) {
                tag.put("activeRay", this.activeRay.save());
            }
            if (this.heldRayAtPauseLimit != null) {
                tag.putLong("heldRayChunkKey", this.heldRayChunkKey);
                tag.put("heldRayAtPauseLimit", this.heldRayAtPauseLimit.save());
            }
            ListTag readyRayTags = new ListTag();
            for (RayScan ray : this.readyRays) {
                readyRayTags.add(ray.save());
            }
            tag.put("readyRays", readyRayTags);
            ListTag pausedRayTags = new ListTag();
            for (Map.Entry<Long, Queue<RayScan>> entry : this.pausedRaysByChunk.entrySet()) {
                CompoundTag paused = new CompoundTag();
                paused.putLong("chunk", entry.getKey());
                ListTag rays = new ListTag();
                for (RayScan ray : entry.getValue()) {
                    rays.add(ray.save());
                }
                paused.put("rays", rays);
                pausedRayTags.add(paused);
            }
            tag.put("pausedRays", pausedRayTags);
            ListTag masks = new ListTag();
            for (Map.Entry<Long, BitSet> entry : this.destroyedBlockMasks.entrySet()) {
                CompoundTag mask = new CompoundTag();
                mask.putLong("section", entry.getKey());
                mask.putLongArray("bits", entry.getValue().toLongArray());
                masks.add(mask);
            }
            tag.put("destroyedBlockMasks", masks);
            return tag;
        }

        private static NukeTask load(CompoundTag tag) {
            int strength = tag.getInt("strength");
            int length = tag.getInt("length");
            if (strength <= 0 || length <= 0) {
                return null;
            }
            EntityEffectMode entityEffectMode;
            CompletionMode completionMode;
            try {
                entityEffectMode = EntityEffectMode.valueOf(tag.getString("entityEffectMode"));
                completionMode = CompletionMode.valueOf(tag.getString("completionMode"));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
            NukeTask task = new NukeTask(
                    new Vec3(tag.getDouble("centerX"), tag.getDouble("centerY"), tag.getDouble("centerZ")),
                    strength,
                    length,
                    tag.getBoolean("radiationEnabled"),
                    Math.max(0, tag.getInt("falloutScale")),
                    entityEffectMode,
                    completionMode,
                    false);
            task.rayDirectionsConsumed = Math.max(0, tag.getInt("rayDirectionsConsumed"));
            int savedRayDirectionLayout = tag.contains("rayDirectionLayout")
                    ? tag.getInt("rayDirectionLayout") : 0;
            task.damagePulseIndex = Math.max(0, tag.getInt("damagePulseIndex"));
            task.damageSweepRequested = tag.getBoolean("damageSweepRequested");
            task.raysDone = tag.getBoolean("raysDone");
            task.terrainFinished = tag.getBoolean("terrainFinished");
            task.fluidBoundaryScanInitialized = tag.getBoolean("fluidBoundaryScanInitialized");
            task.hasActiveFluidProbeSection = tag.getBoolean("hasActiveFluidProbeSection");
            task.activeFluidProbeSection = tag.getLong("activeFluidProbeSection");
            task.activeFluidProbeIndex = Math.max(0, tag.getInt("activeFluidProbeIndex"));
            task.hasActiveWaterloggedProbeSection = tag.getBoolean("hasActiveWaterloggedProbeSection");
            task.activeWaterloggedProbeSection = tag.getLong("activeWaterloggedProbeSection");
            task.activeWaterloggedProbeIndex = Math.max(0, tag.getInt("activeWaterloggedProbeIndex"));
            task.falloutScheduled = tag.getBoolean("falloutScheduled");
            task.completionDelivered = tag.getBoolean("completionDelivered");
            addAll(task.pendingDestroy, tag.getLongArray("pendingDestroy"));
            addAll(task.pendingDestroy, tag.getLongArray("sortingBatch"));
            addAll(task.pendingFluidCleanup, tag.getLongArray("pendingFluidCleanup"));
            for (long value : tag.getLongArray("visitedFluidCleanup")) {
                task.visitedFluidCleanup.add(value);
            }
            addAll(task.pendingFluidProbeSections, tag.getLongArray("pendingFluidProbeSections"));
            addAll(task.pendingWaterloggedProbeSections, tag.getLongArray("pendingWaterloggedProbeSections"));
            for (long value : task.pendingDestroy) {
                task.queuedDestroy.add(value);
            }
            ListTag masks = tag.getList("destroyedBlockMasks", Tag.TAG_COMPOUND);
            for (int index = 0; index < masks.size(); index++) {
                CompoundTag mask = masks.getCompound(index);
                BitSet bits = BitSet.valueOf(mask.getLongArray("bits"));
                if (!bits.isEmpty()) {
                    task.destroyedBlockMasks.put(mask.getLong("section"), bits);
                }
            }
            if (tag.contains("activeRay", Tag.TAG_COMPOUND)) {
                task.activeRay = task.new RayScan(tag.getCompound("activeRay"));
            }
            if (tag.contains("heldRayAtPauseLimit", Tag.TAG_COMPOUND)) {
                task.heldRayAtPauseLimit = task.new RayScan(tag.getCompound("heldRayAtPauseLimit"));
                task.heldRayChunkKey = tag.getLong("heldRayChunkKey");
            }
            ListTag readyRays = tag.getList("readyRays", Tag.TAG_COMPOUND);
            for (int index = 0; index < readyRays.size(); index++) {
                task.readyRays.add(task.new RayScan(readyRays.getCompound(index)));
            }
            ListTag pausedRays = tag.getList("pausedRays", Tag.TAG_COMPOUND);
            for (int index = 0; index < pausedRays.size(); index++) {
                CompoundTag paused = pausedRays.getCompound(index);
                long chunkKey = paused.getLong("chunk");
                ListTag rays = paused.getList("rays", Tag.TAG_COMPOUND);
                Queue<RayScan> forChunk = new ArrayDeque<>();
                for (int rayIndex = 0; rayIndex < rays.size(); rayIndex++) {
                    forChunk.add(task.new RayScan(rays.getCompound(rayIndex)));
                }
                if (!forChunk.isEmpty()) {
                    task.pausedRaysByChunk.put(chunkKey, forChunk);
                    task.pausedRayCount += forChunk.size();
                    task.enqueueChunkLoad(chunkKey);
                }
            }
            if (task.heldRayAtPauseLimit != null) {
                task.enqueueChunkLoad(task.heldRayChunkKey);
            }
            if (savedRayDirectionLayout != MK5_RAY_DIRECTION_LAYOUT && !task.raysDone) {
                // Older saves enumerated directions from the lower pole to the
                // upper pole. Re-enumerate in a permuted spherical order so a
                // long-running blast makes progress across both hemispheres
                // from its first batches. Existing destruction is preserved.
                task.rayDirectionsConsumed = 0;
                task.activeRay = null;
                task.readyRays.clear();
                task.pausedRaysByChunk.clear();
                task.pausedRayCount = 0;
                task.heldRayAtPauseLimit = null;
                task.heldRayChunkKey = 0L;
                task.chunkLoadQueue.clear();
                task.queuedChunkLoads.clear();
                task.chunkLoadsInFlight.clear();
                task.chunkLoadRetryAt.clear();
            }
            int savedFluidProbeLayout = tag.contains("fluidProbeLayout")
                    ? tag.getInt("fluidProbeLayout") : 0;
            if (savedFluidProbeLayout != MK5_FLUID_PROBE_LAYOUT) {
                // Old tasks only searched the whole sphere for waterlogged
                // blocks. Restart the bounded probe so ordinary source and
                // flowing fluids are covered as well.
                task.fluidBoundaryScanInitialized = false;
                task.pendingFluidProbeSections.clear();
                task.pendingWaterloggedProbeSections.clear();
                task.hasActiveFluidProbeSection = false;
                task.activeFluidProbeIndex = 0;
                task.hasActiveWaterloggedProbeSection = false;
                task.activeWaterloggedProbeIndex = 0;
                task.visitedFluidCleanup.clear();
            }
            task.startDirectionPlanner();
            return task;
        }

        private static long[] toLongArray(Iterable<Long> values) {
            List<Long> copy = new ArrayList<>();
            values.forEach(copy::add);
            return toLongArray(copy);
        }

        private static long[] toLongArray(List<Long> values) {
            long[] result = new long[values.size()];
            for (int index = 0; index < values.size(); index++) {
                result[index] = values.get(index);
            }
            return result;
        }

        private static void addAll(Queue<Long> target, long[] values) {
            for (long value : values) {
                target.add(value);
            }
        }

        private void createDirectionBatches() {
            int radius = this.length;
            int max = (int) (2.5D * Math.PI * Math.pow(radius, 2.0D));
            int skip = Math.min(this.rayDirectionsConsumed, max);
            double[] xs = new double[Math.min(MK5_RAY_DIRECTION_BATCH_SIZE, Math.max(1, max))];
            double[] ys = new double[xs.length];
            double[] zs = new double[xs.length];
            int count = 0;
            int stride = coprimeDirectionStride(max);
            double goldenAngle = Math.PI * (3.0D - Math.sqrt(5.0D));
            for (int directionIndex = 0; directionIndex < max; directionIndex++) {
                if (this.cancelled) {
                    return;
                }
                if (directionIndex >= skip) {
                    int sampleIndex = (int) ((long) directionIndex * stride % max);
                    double vertical = 1.0D - 2.0D * (sampleIndex + 0.5D) / max;
                    double horizontal = Math.sqrt(Math.max(0.0D, 1.0D - vertical * vertical));
                    double longitude = sampleIndex * goldenAngle;
                    xs[count] = horizontal * Math.cos(longitude);
                    zs[count] = horizontal * Math.sin(longitude);
                    ys[count] = vertical;
                    count++;
                    if (count >= xs.length) {
                        if (!offerRayBatch(new RayBatch(xs, ys, zs, count))) {
                            return;
                        }
                        xs = new double[Math.min(MK5_RAY_DIRECTION_BATCH_SIZE,
                                Math.max(1, max - directionIndex - 1))];
                        ys = new double[xs.length];
                        zs = new double[xs.length];
                        count = 0;
                    }
                }
            }
            if (count > 0 && !this.cancelled) {
                offerRayBatch(new RayBatch(xs, ys, zs, count));
            }
        }

        private static int coprimeDirectionStride(int count) {
            if (count <= 1) {
                return 1;
            }
            int stride = Math.max(1, (int) (count * 0.6180339887498949D));
            while (greatestCommonDivisor(stride, count) != 1) {
                stride++;
                if (stride >= count) {
                    stride = 1;
                }
            }
            return stride;
        }

        private static int greatestCommonDivisor(int left, int right) {
            while (right != 0) {
                int remainder = left % right;
                left = right;
                right = remainder;
            }
            return Math.abs(left);
        }

        private boolean offerRayBatch(RayBatch batch) {
            while (!this.cancelled) {
                try {
                    if (this.directionBatches.offer(batch, 100L, TimeUnit.MILLISECONDS)) {
                        return true;
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return false;
        }

        private record RayBatch(double[] xs, double[] ys, double[] zs, int count) {
        }

        private record DestroySectionBatch(long chunkKey, long sectionKey, List<Long> positions) {
        }

        private final class RayScan {
            private final double rayX;
            private final double rayY;
            private final double rayZ;
            private final int rayLength;
            private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            private float resistanceBudget;
            private int step;
            private boolean done;

            private RayScan(double rayX, double rayY, double rayZ, int strength, int length) {
                this.rayX = rayX;
                this.rayY = rayY;
                this.rayZ = rayZ;
                this.rayLength = (int) Math.ceil(strength);
                this.resistanceBudget = strength;
            }

            private RayScan(CompoundTag tag) {
                this.rayX = tag.getDouble("rayX");
                this.rayY = tag.getDouble("rayY");
                this.rayZ = tag.getDouble("rayZ");
                this.rayLength = Math.max(1, tag.getInt("rayLength"));
                this.resistanceBudget = tag.getFloat("resistanceBudget");
                this.step = Math.max(0, tag.getInt("step"));
                this.done = tag.getBoolean("done");
            }

            private int step(ServerLevel level, Vec3 center, Long2LongOpenHashMap cache) {
                if (this.done) {
                    return 0;
                }
                if (this.step > length || this.step >= this.rayLength) {
                    this.done = true;
                    return 0;
                }
                double x = center.x + this.rayX * this.step;
                double y = center.y + this.rayY * this.step;
                double z = center.z + this.rayZ * this.step;
                int ix = (int) Math.floor(x);
                int iy = (int) Math.floor(y);
                int iz = (int) Math.floor(z);
                if (iy < level.getMinBuildHeight() || iy >= level.getMaxBuildHeight()) {
                    this.done = true;
                    return 0;
                }
                this.cursor.set(ix, iy, iz);
                BlockSample sample = sampleBlock(level, this.cursor, cache, ix, iy, iz);
                if (sample == null) {
                    return -1;
                }
                double factor = 100.0D - (double) this.step / (double) this.rayLength * 100.0D;
                factor *= 0.07D;
                if (sample.fluidEmpty()) {
                    this.resistanceBudget -= Math.pow(sample.resistance(), 7.5D - factor);
                }
                if (this.resistanceBudget > 0.0F && !sample.air()) {
                    long packed = BlockPos.asLong(ix, iy, iz);
                    if (NukeTask.this.queuedDestroy.add(packed)) {
                        NukeTask.this.pendingDestroy.add(packed);
                    }
                }
                if (this.resistanceBudget <= 0.0F || this.step + 1 >= length || this.step + 1 >= this.rayLength) {
                    this.done = true;
                }
                this.step++;
                return 1;
            }

            private boolean done() {
                return this.done;
            }

            private CompoundTag save() {
                CompoundTag tag = new CompoundTag();
                tag.putDouble("rayX", this.rayX);
                tag.putDouble("rayY", this.rayY);
                tag.putDouble("rayZ", this.rayZ);
                tag.putInt("rayLength", this.rayLength);
                tag.putFloat("resistanceBudget", this.resistanceBudget);
                tag.putInt("step", this.step);
                tag.putBoolean("done", this.done);
                return tag;
            }
        }
    }
}

package com.reinhardt.hbm.atmosphere;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialEnvironmentSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server/client-local port of the old global ChunkAtmosphereHandler.
 *
 * <p>The old implementation could optionally BFS on a worker thread.  Modern
 * chunk access is not thread-safe, so scans intentionally execute on the
 * logical level thread.  The graph boundary, 256-block radius and all gas
 * arithmetic remain the old rules.</p>
 */
public final class AtmosphereManager {
    public static final int MAX_BLOB_RADIUS = 256;
    public static final int TREE_GROWTH_CONVERSION = 400;
    public static final int CROP_GROWTH_CONVERSION = 15;
    public static final int GRASS_GROWTH_CONVERSION = 100;

    private static final Map<Level, Map<AtmosphereProvider, AtmosphereBlob>> BLOBS =
            new IdentityHashMap<>();
    /** Break/explosion events fire before vanilla mutates the level. */
    private static final Map<Level, List<PendingChange>> PENDING_CHANGES = new IdentityHashMap<>();

    private AtmosphereManager() {
    }

    public static void onLevelLoad(Level level) {
        if (!level.isClientSide) {
            BLOBS.put(level, new IdentityHashMap<>());
        } else {
            BLOBS.putIfAbsent(level, new IdentityHashMap<>());
        }
        PENDING_CHANGES.putIfAbsent(level, new ArrayList<>());
    }

    public static void onLevelUnload(Level level) {
        BLOBS.remove(level);
        PENDING_CHANGES.remove(level);
    }

    public static void register(AtmosphereProvider provider) {
        if (provider.level() == null) {
            return;
        }
        Map<AtmosphereProvider, AtmosphereBlob> blobs = blobs(provider.level());
        AtmosphereBlob blob = blobs.get(provider);
        if (blob == null) {
            blob = new AtmosphereBlob(provider);
            blobs.put(provider, blob);
        }
        rebuild(blob, provider.rootPosition(), Direction.UP, false);
    }

    public static void unregister(AtmosphereProvider provider) {
        Map<AtmosphereProvider, AtmosphereBlob> blobs = BLOBS.get(provider.level());
        if (blobs == null) {
            return;
        }
        AtmosphereBlob blob = blobs.remove(provider);
        if (blob != null && !blob.locations().isEmpty()) {
            applyWorldEffects(provider.level(), blob.locations(), blob);
        }
    }

    public static AtmosphereComposition atmosphereAt(Entity entity) {
        return atmosphereAt(entity.level(), entity.blockPosition().above());
    }

    public static AtmosphereComposition atmosphereAt(LivingEntity entity) {
        return atmosphereAt(entity.level(), BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ()));
    }

    public static AtmosphereComposition atmosphereAt(Level level, BlockPos pos) {
        AtmosphereComposition atmosphere = celestialAtmosphere(level);
        Map<AtmosphereProvider, AtmosphereBlob> blobs = BLOBS.get(level);
        if (blobs == null) {
            return atmosphere.isVacuum() ? null : atmosphere;
        }

        for (AtmosphereBlob blob : blobs.values()) {
            if (!blob.contains(pos)) {
                continue;
            }
            double pressure = blob.provider().atmospherePressure();
            if (pressure < 0.0D) {
                atmosphere.reduce(pressure);
            } else {
                atmosphere.add(blob.provider().atmosphereFluid(), pressure);
            }
        }
        return atmosphere.isVacuum() ? null : atmosphere;
    }

    public static boolean hasAtmosphereBlob(Level level, BlockPos pos) {
        Map<AtmosphereProvider, AtmosphereBlob> blobs = BLOBS.get(level);
        if (blobs == null) {
            return false;
        }
        for (AtmosphereBlob blob : blobs.values()) {
            if (blob.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    public static boolean canBreathe(AtmosphereComposition atmosphere) {
        return atmosphere != null && (hasFluid(atmosphere, "earthair", 0.21D)
                || hasFluid(atmosphere, "oxygen", 0.09D));
    }

    public static boolean hasLiquidPressure(AtmosphereComposition atmosphere) {
        return atmosphere != null && atmosphere.pressure() >= 0.19D;
    }

    public static List<AtmosphereBlob> blobsWithinRadius(Level level, BlockPos pos, int radius) {
        Map<AtmosphereProvider, AtmosphereBlob> blobs = BLOBS.get(level);
        if (blobs == null) {
            return List.of();
        }
        double radiusSquared = (double) radius * radius;
        List<AtmosphereBlob> nearby = new ArrayList<>();
        for (AtmosphereBlob blob : blobs.values()) {
            if (blob.rootPosition().distSqr(pos) <= radiusSquared) {
                nearby.add(blob);
            }
        }
        return nearby;
    }

    public static void onBlockPlaced(Level level, BlockPos pos) {
        queue(level, new PendingChange(pos.immutable(), ChangeType.PLACED));
    }

    public static void onBlockRemoved(Level level, BlockPos pos) {
        queue(level, new PendingChange(pos.immutable(), ChangeType.REMOVED));
    }

    public static void onExplosion(Level level, List<BlockPos> affectedBlocks) {
        for (BlockPos pos : affectedBlocks) {
            queue(level, new PendingChange(pos.immutable(), ChangeType.REMOVED));
        }
    }

    /** Applies queued changes after vanilla has actually changed block states. */
    public static void tick(Level level) {
        List<PendingChange> pending = PENDING_CHANGES.get(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        List<PendingChange> changes = List.copyOf(pending);
        pending.clear();
        for (PendingChange change : changes) {
            if (change.type == ChangeType.PLACED) {
                onBlockPlacedNow(level, change.pos);
            } else {
                onBlockRemovedNow(level, change.pos);
            }
        }
    }

    public static void onSealabilityChanged(Level level, BlockPos pos, boolean sealed) {
        // State changes made by a door/machine happen synchronously; they do
        // not pass through a placement or break event.
        if (sealed) {
            rebuildNearby(level, pos, false, Direction.UP);
        } else {
            onBlockRemovedNow(level, pos);
        }
    }

    private static void onBlockPlacedNow(Level level, BlockPos pos) {
        if (AtmosphereBlob.isBlockSealed(level, pos)) {
            rebuildNearby(level, pos, false, Direction.UP);
        } else {
            onBlockRemovedNow(level, pos);
        }
    }

    private static void onBlockRemovedNow(Level level, BlockPos pos) {
        for (AtmosphereBlob blob : blobsWithinRadius(level, pos, MAX_BLOB_RADIUS)) {
            for (Direction direction : Direction.values()) {
                if (blob.contains(pos.relative(direction))) {
                    rebuild(blob, pos, direction, true);
                    break;
                }
            }
        }
    }

    private static void rebuildNearby(Level level, BlockPos pos, boolean depress, Direction depressDirection) {
        for (AtmosphereBlob blob : blobsWithinRadius(level, pos, MAX_BLOB_RADIUS)) {
            rebuild(blob, pos, depressDirection, depress);
        }
    }

    private static void rebuild(AtmosphereBlob blob, BlockPos breachPos, Direction breachDirection, boolean depress) {
        Level level = blob.provider().level();
        Set<BlockPos> oldLocations = blob.locations();
        Set<BlockPos> scanned = scan(level, blob.rootPosition(), blob.maxRadius());
        if (scanned == null) {
            blob.replaceLocations(Set.of());
            if (depress && !level.isClientSide) {
                // The old entity effect pulls toward the opened face.  The
                // visual entity has no current equivalent, but the direction
                // and breach coordinate are retained here for its later port.
                ReinhardtsHBM.LOGGER.debug("Atmosphere depressurization at {} toward {}", breachPos, breachDirection);
            }
            if (!oldLocations.isEmpty()) {
                applyWorldEffects(level, oldLocations, blob);
            }
            return;
        }

        blob.replaceLocations(scanned);
        blob.provider().onAtmosphereBlobCreated(blob);

        if (!oldLocations.isEmpty()) {
            Set<BlockPos> detached = new LinkedHashSet<>(oldLocations);
            detached.removeAll(scanned);
            if (!detached.isEmpty()) {
                applyWorldEffects(level, detached, blob);
            }
        }
    }

    /**
     * Breadth-first recreation of AtmosphereBlob#run.  A null result is the
     * old "bubble popped" condition, not an empty (valid) room.
     */
    private static Set<BlockPos> scan(Level level, BlockPos root, int radius) {
        if (!level.hasChunkAt(root) || AtmosphereBlob.isBlockSealed(level, root)) {
            return Set.of();
        }

        Set<BlockPos> visited = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(root.immutable());
        visited.add(root.immutable());
        long radiusSquared = (long) radius * radius;

        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction).immutable();
                if (visited.contains(next) || AtmosphereBlob.isBlockSealed(level, next)) {
                    continue;
                }
                if (next.distSqr(root) > radiusSquared) {
                    return null;
                }
                visited.add(next);
                queue.addLast(next);
            }
        }
        return visited;
    }

    private static void applyWorldEffects(Level level, Set<BlockPos> positions, AtmosphereBlob excludedBlob) {
        AtmosphereComposition replacement = atmosphereAtExcluding(level, excludedBlob.rootPosition(), excludedBlob);
        for (BlockPos pos : positions) {
            runEffectsOnBlock(level, pos, replacement);
        }
    }

    private static AtmosphereComposition atmosphereAtExcluding(Level level, BlockPos pos, AtmosphereBlob excluded) {
        AtmosphereComposition atmosphere = celestialAtmosphere(level);
        Map<AtmosphereProvider, AtmosphereBlob> blobs = BLOBS.get(level);
        if (blobs != null) {
            for (AtmosphereBlob blob : blobs.values()) {
                if (blob == excluded || !blob.contains(pos)) {
                    continue;
                }
                double pressure = blob.provider().atmospherePressure();
                if (pressure < 0.0D) {
                    atmosphere.reduce(pressure);
                } else {
                    atmosphere.add(blob.provider().atmosphereFluid(), pressure);
                }
            }
        }
        return atmosphere;
    }

    private static void runEffectsOnBlock(Level level, BlockPos pos, AtmosphereComposition atmosphere) {
        BlockState state = level.getBlockState(pos);
        boolean needsPressure = state.is(Blocks.WATER);
        boolean needsOxygen = state.getBlock() instanceof BaseFireBlock
                || state.is(Blocks.TORCH)
                || state.is(Blocks.WALL_TORCH);
        if (!needsPressure && !needsOxygen) {
            return;
        }
        boolean survives = needsPressure ? hasLiquidPressure(atmosphere) : canBreathe(atmosphere);
        if (!survives) {
            level.destroyBlock(pos, true);
        }
    }

    private static Map<AtmosphereProvider, AtmosphereBlob> blobs(Level level) {
        return BLOBS.computeIfAbsent(level, ignored -> new IdentityHashMap<>());
    }

    private static void queue(Level level, PendingChange change) {
        PENDING_CHANGES.computeIfAbsent(level, ignored -> new ArrayList<>()).add(change);
    }

    private static boolean hasFluid(AtmosphereComposition atmosphere, String name, double pressure) {
        return HbmFluids.byName(name).map(fluid -> atmosphere.hasFluid(fluid, pressure)).orElse(false);
    }

    private static AtmosphereComposition celestialAtmosphere(Level level) {
        return CelestialEnvironmentSavedData.atmosphere(level);
    }

    private enum ChangeType {
        PLACED,
        REMOVED
    }

    private record PendingChange(BlockPos pos, ChangeType type) {
    }
}

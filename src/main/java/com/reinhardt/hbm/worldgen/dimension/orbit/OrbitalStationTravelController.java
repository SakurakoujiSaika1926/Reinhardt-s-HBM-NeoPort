package com.reinhardt.hbm.worldgen.dimension.orbit;

import com.reinhardt.hbm.worldgen.dimension.LegacyRocketFlightMath;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Server-only execution port of {@code OrbitalStation}'s old propulsion and
 * movement state machine.  The saved station record remains durable data;
 * loaded propulsion tiles deliberately remain runtime-only, exactly as the
 * 1.7.10 HashSet of {@code IPropulsion} did.
 */
public final class OrbitalStationTravelController {
    private static final int LEGACY_STATION_MASS_KG = 200_000;
    private static final Map<ServerLevel, Map<OrbitalStationSavedData.StationKey,
            Set<OrbitalStationPropulsion>>> PROPULSION = new WeakHashMap<>();

    private OrbitalStationTravelController() {
    }

    public static void register(ServerLevel level, OrbitalStationPropulsion propulsion) {
        if (!com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity.isInOrbit(level)) return;
        OrbitalStationSavedData.StationKey key = OrbitalStationSavedData.StationKey.fromBlockPosition(
                propulsion.propulsionPosition().getX(), propulsion.propulsionPosition().getZ());
        if (OrbitalStationSavedData.get(level).stationAtGrid(key.gridX(), key.gridZ()) == null) return;
        PROPULSION.computeIfAbsent(level, ignored -> new java.util.LinkedHashMap<>())
                .computeIfAbsent(key, ignored -> java.util.Collections.newSetFromMap(new IdentityHashMap<>()))
                .add(propulsion);
    }

    public static void unregister(ServerLevel level, OrbitalStationPropulsion propulsion) {
        Map<OrbitalStationSavedData.StationKey, Set<OrbitalStationPropulsion>> byStation = PROPULSION.get(level);
        if (byStation == null) return;
        OrbitalStationSavedData.StationKey key = OrbitalStationSavedData.StationKey.fromBlockPosition(
                propulsion.propulsionPosition().getX(), propulsion.propulsionPosition().getZ());
        Set<OrbitalStationPropulsion> engines = byStation.get(key);
        if (engines != null) {
            engines.remove(propulsion);
            if (engines.isEmpty()) byStation.remove(key);
        }
        if (byStation.isEmpty()) PROPULSION.remove(level);
    }

    /** Exact old {@code OrbitalStation#travelTo} guard and burn start ordering. */
    public static TravelResult beginTravel(ServerLevel level, OrbitalStationSavedData.Station station,
                                           OrbitalStationSavedData.CelestialBodyId target) {
        if (station.state() != OrbitalStationSavedData.StationState.ORBIT) {
            return TravelResult.ALREADY_TRAVELLING;
        }
        if (station.orbiting() == target) return TravelResult.SAME_BODY;

        List<OrbitalStationPropulsion> engines = engines(level, station);
        if (engines.isEmpty()) return TravelResult.NO_ENGINES;

        double deltaV = LegacyRocketFlightMath.deltaVBetween(
                LegacySolarSystem.require(station.orbiting().serializedName()),
                LegacySolarSystem.require(target.serializedName()));
        float totalThrust = totalThrust(engines);
        List<OrbitalStationPropulsion> failed = new ArrayList<>();
        for (OrbitalStationPropulsion engine : engines) {
            float massPortion = engine.thrustNewtons() / totalThrust;
            if (!engine.canPerformBurn(Math.round(LEGACY_STATION_MASS_KG * massPortion), deltaV)) {
                failed.add(engine);
            }
        }
        if (!failed.isEmpty()) return TravelResult.ENGINE_REQUIREMENTS;

        int leaveTime = 20;
        for (OrbitalStationPropulsion engine : engines) {
            leaveTime = Math.max(leaveTime, engine.startBurn());
        }
        // Source sets state before assigning target.  No old propulsion uses
        // the destination inside startBurn, and retaining this ordering keeps
        // the state transition/NBT timing identical.
        station.setState(OrbitalStationSavedData.StationState.LEAVING, leaveTime);
        station.setTarget(target);
        OrbitalStationSavedData.get(level).setDirty();
        return TravelResult.STARTED;
    }

    /** Called only by the hidden old root port, as TileEntityOrbitalStation did. */
    public static void tick(ServerLevel level, BlockPos mainPortPosition,
                            OrbitalStationSavedData data, OrbitalStationSavedData.Station station) {
        List<OrbitalStationPropulsion> engines = engines(level, station);
        int transferTime = stationTransferTime(level, mainPortPosition, station, engines);
        int arriveTime = 20;
        if (station.state() == OrbitalStationSavedData.StationState.TRANSFER
                && station.stateTimer() > station.maxStateTimer()) {
            // Old getArriveTime is reached only by update's TRANSFER branch,
            // so do not end burns early while merely calculating the next tick.
            for (OrbitalStationPropulsion engine : engines) {
                arriveTime = Math.max(arriveTime, engine.endBurn());
            }
        }
        data.tickStation(station, 0, transferTime, arriveTime);
    }

    /** Used by the computer overlay / diagnostics to preserve old engine state. */
    public static boolean hasEngines(ServerLevel level, OrbitalStationSavedData.Station station) {
        return !engines(level, station).isEmpty();
    }

    /** Used by the computer overlay / diagnostics to preserve old engine state. */
    public static List<String> engineErrors(ServerLevel level, OrbitalStationSavedData.Station station) {
        List<OrbitalStationPropulsion> engines = engines(level, station);
        if (engines.isEmpty()) return List.of("No engines available");
        float totalThrust = totalThrust(engines);
        double deltaV = LegacyRocketFlightMath.deltaVBetween(
                LegacySolarSystem.require(station.orbiting().serializedName()),
                LegacySolarSystem.require(station.target().serializedName()));
        List<String> errors = new ArrayList<>();
        for (OrbitalStationPropulsion engine : engines) {
            if (!engine.canPerformBurn(Math.round(LEGACY_STATION_MASS_KG
                    * (engine.thrustNewtons() / totalThrust)), deltaV)) {
                engine.addErrors(errors);
            }
        }
        return List.copyOf(errors);
    }

    private static int stationTransferTime(ServerLevel level, BlockPos mainPortPosition,
                                           OrbitalStationSavedData.Station station,
                                           List<OrbitalStationPropulsion> engines) {
        // old getTransferTime returns -1 if the root was absent.  The caller
        // is the root itself, so the only remaining no-engine condition is
        // guarded explicitly instead of dividing by zero.
        if (engines.isEmpty()) return -1;
        int stationArea = calculateSize(level, mainPortPosition);
        double distance = LegacySolarSystem.distanceBetween(station.orbiting(), station.target(), level.getGameTime());
        return (int) (Math.log(1.0D + (distance * stationArea / totalThrust(engines) * 100.0D)) * 150.0D);
    }

    /** Direct port of OrbitalStation#calculateSize / #isInStation. */
    private static int calculateSize(ServerLevel level, BlockPos mainPortPosition) {
        int minX = mainPortPosition.getX();
        int maxX = minX;
        int minZ = mainPortPosition.getZ();
        int maxZ = minZ;
        Deque<BlockPos> pending = new ArrayDeque<>();
        Set<Long> visited = new java.util.HashSet<>();
        pending.push(mainPortPosition);
        while (!pending.isEmpty()) {
            BlockPos position = pending.pop();
            long key = BlockPos.asLong(position.getX(), 0, position.getZ());
            if (!visited.add(key)) continue;
            minX = Math.min(minX, position.getX());
            maxX = Math.max(maxX, position.getX());
            minZ = Math.min(minZ, position.getZ());
            maxZ = Math.max(maxZ, position.getZ());
            for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos next = position.relative(direction);
                if (!visited.contains(BlockPos.asLong(next.getX(), 0, next.getZ())) && isInStation(level, mainPortPosition, next)) {
                    pending.push(next);
                }
            }
        }
        return (maxX - minX + 1) * (maxZ - minZ + 1);
    }

    private static boolean isInStation(ServerLevel level, BlockPos mainPortPosition, BlockPos position) {
        if (level.getHeight(Heightmap.Types.WORLD_SURFACE, position.getX(), position.getZ()) > 1) return true;
        return Math.abs(position.getX() - mainPortPosition.getX()) < 5
                && Math.abs(position.getZ() - mainPortPosition.getZ()) < 5;
    }

    private static List<OrbitalStationPropulsion> engines(ServerLevel level,
                                                           OrbitalStationSavedData.Station station) {
        Map<OrbitalStationSavedData.StationKey, Set<OrbitalStationPropulsion>> byStation = PROPULSION.get(level);
        if (byStation == null) return List.of();
        Set<OrbitalStationPropulsion> registered = byStation.get(
                new OrbitalStationSavedData.StationKey(station.gridX(), station.gridZ()));
        if (registered == null || registered.isEmpty()) return List.of();
        registered.removeIf(engine -> !engine.isStillPresent(level));
        if (registered.isEmpty()) return List.of();
        return List.copyOf(registered);
    }

    private static float totalThrust(List<OrbitalStationPropulsion> engines) {
        float total = 0.0F;
        for (OrbitalStationPropulsion engine : engines) total += engine.thrustNewtons();
        return total;
    }

    public enum TravelResult {
        STARTED,
        ALREADY_TRAVELLING,
        SAME_BODY,
        NO_ENGINES,
        ENGINE_REQUIREMENTS
    }
}

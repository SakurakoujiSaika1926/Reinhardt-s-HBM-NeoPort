package com.reinhardt.hbm.worldgen.dimension.orbit;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Server-persistent orbital-station grid from the 1.7.10 space-travel branch.
 *
 * <p>The original mod stores this data in the primary world's map storage,
 * rather than in the orbit dimension.  That detail is retained so that a
 * temporarily unloaded orbit level cannot discard reservations or stations.
 * Coordinates are grid coordinates; a grid cell spans {@value #STATION_SIZE}
 * blocks in both horizontal directions.</p>
 */
public final class OrbitalStationSavedData extends SavedData {
    public static final String DATA_ID = ReinhardtsHBM.MOD_ID + "_orbital_stations";
    public static final int STATION_SIZE = 1_024;
    public static final int BUFFER_SIZE = 256;
    public static final int WARNING_SIZE = 32;

    private final Map<StationKey, Station> stations = new LinkedHashMap<>();

    public OrbitalStationSavedData() {
    }

    public static OrbitalStationSavedData get(ServerLevel level) {
        ServerLevel primaryLevel = level.getServer().overworld();
        return primaryLevel.getDataStorage().computeIfAbsent(
                new Factory<>(OrbitalStationSavedData::new, OrbitalStationSavedData::load),
                DATA_ID
        );
    }

    public static OrbitalStationSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        OrbitalStationSavedData data = new OrbitalStationSavedData();
        ListTag stationList = tag.getList("stations", CompoundTag.TAG_COMPOUND);
        for (int index = 0; index < stationList.size(); index++) {
            CompoundTag stationTag = stationList.getCompound(index);
            Station station = Station.load(stationTag);
            data.stations.put(new StationKey(station.gridX(), station.gridZ()), station);
        }
        return data;
    }

    public Collection<Station> stations() {
        return this.stations.values();
    }

    /** Returns an existing station cell without allocating a reservation. */
    public Station stationAt(int blockX, int blockZ) {
        return this.stations.get(StationKey.fromBlockPosition(blockX, blockZ));
    }

    /**
     * Direct grid lookup for the VOTV drive.  Its {@code x}/{@code z} fields
     * have always been station-grid coordinates, unlike a port block's world
     * coordinates; routing them through {@link #stationAt(int, int)} would
     * silently divide the values a second time.
     */
    public Station stationAtGrid(int gridX, int gridZ) {
        return this.stations.get(new StationKey(gridX, gridZ));
    }

    /**
     * Mirrors {@code SolarSystemWorldSavedData#addStation}: allocate the
     * requested grid cell only when it did not exist already.
     */
    public Station addStation(int gridX, int gridZ, CelestialBodyId orbiting) {
        StationKey key = new StationKey(gridX, gridZ);
        Station existing = this.stations.get(key);
        if (existing != null) {
            return existing;
        }

        Station station = new Station(gridX, gridZ, orbiting);
        this.stations.put(key, station);
        setDirty();
        return station;
    }

    /**
     * Exact old allocation policy: try 512 random cells, accepting only an
     * empty cell for the first 257 attempts and accepting an unlaunched
     * reservation afterwards.
     */
    public Station findOrReserveFreeStation(int maxStationDistance, CelestialBodyId orbiting, RandomSource random) {
        int size = maxStationDistance / STATION_SIZE;
        if (size <= 0) {
            throw new IllegalArgumentException("maxStationDistance must be at least " + STATION_SIZE);
        }

        StationKey key = null;
        for (int attempt = 0; attempt < 512; attempt++) {
            key = new StationKey(random.nextInt(size * 2) - size, random.nextInt(size * 2) - size);
            Station existing = this.stations.get(key);
            if (existing == null) {
                return addStation(key.gridX(), key.gridZ(), orbiting);
            }
            if (attempt > 256 && !existing.hasStation()) {
                return existing;
            }
        }

        return null;
    }

    /** Remove only an unlaunched reservation, matching the old safety rule. */
    public void removeReservation(int gridX, int gridZ) {
        StationKey key = new StationKey(gridX, gridZ);
        Station station = this.stations.get(key);
        if (station != null && !station.hasStation()) {
            this.stations.remove(key);
            setDirty();
        }
    }

    /** Transition a reserved grid cell into an actual deployed station. */
    public Station deployStation(int gridX, int gridZ, CelestialBodyId orbiting) {
        Station station = addStation(gridX, gridZ, orbiting);
        station.setOrbiting(orbiting);
        station.setTarget(orbiting);
        station.setHasStation(true);
        setDirty();
        return station;
    }

    /**
     * Runs the exact old {@code OrbitalStation#update} state order through
     * the saved-data owner so every mutation is durably persisted.  Keeping
     * this method here prevents block entities from mutating a detached
     * station object without ever marking the overworld data dirty.
     */
    public void tickStation(Station station, int leaveDuration, int transferDuration, int arriveDuration) {
        station.tick(leaveDuration, transferDuration, arriveDuration);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag stationList = new ListTag();
        for (Station station : this.stations.values()) {
            stationList.add(station.save());
        }
        tag.put("stations", stationList);
        return tag;
    }

    public record StationKey(int gridX, int gridZ) {
        public static StationKey fromBlockPosition(int blockX, int blockZ) {
            // MathHelper.floor_float(x / 1024F) in the old code is floor
            // division for all useful station coordinates, including the
            // negative half of the grid.
            return new StationKey(Math.floorDiv(blockX, STATION_SIZE), Math.floorDiv(blockZ, STATION_SIZE));
        }
    }

    /** Old SolarSystem body names used by VOTV drives and station NBT. */
    public enum CelestialBodyId {
        /**
         * The old {@code SolarSystem.Body.ORBIT} is a navigation destination,
         * not a body a station may orbit.  It still belongs in this persisted
         * vocabulary because full-drive NBT stores it alongside the planetary
         * body names.
         */
        ORBIT("orbit"),
        KERBIN("kerbin"),
        MUN("mun"),
        MINMUS("minmus"),
        DUNA("duna"),
        IKE("ike"),
        MOHO("moho"),
        DRES("dres"),
        EVE("eve"),
        LAYTHE("laythe"),
        TEKTO("tekto"),
        THATMO("thatmo");

        private final String serializedName;

        CelestialBodyId(String serializedName) {
            this.serializedName = serializedName;
        }

        public String serializedName() {
            return this.serializedName;
        }

        public static CelestialBodyId fromSerializedName(String name) {
            for (CelestialBodyId body : values()) {
                if (body.serializedName.equals(name)) {
                    return body;
                }
            }
            // The old implementation fell back to body id 0, Kerbin.
            return KERBIN;
        }
    }

    /** Mutable station record whose serialized fields exactly match old NBT. */
    public static final class Station {
        private final int gridX;
        private final int gridZ;
        private CelestialBodyId orbiting;
        private CelestialBodyId target;
        private StationState state = StationState.ORBIT;
        private int stateTimer;
        private int maxStateTimer = 100;
        private boolean hasStation;
        private String name = "";
        private float gravityMultiplier = 1.0F;

        private Station(int gridX, int gridZ, CelestialBodyId orbiting) {
            this.gridX = gridX;
            this.gridZ = gridZ;
            this.orbiting = Objects.requireNonNull(orbiting, "orbiting");
            this.target = orbiting;
        }

        private static Station load(CompoundTag tag) {
            Station station = new Station(
                    tag.getInt("x"),
                    tag.getInt("z"),
                    CelestialBodyId.fromSerializedName(tag.getString("orbiting"))
            );
            station.target = CelestialBodyId.fromSerializedName(tag.getString("target"));
            int rawState = tag.getInt("state");
            station.state = rawState >= 0 && rawState < StationState.values().length
                    ? StationState.values()[rawState]
                    : StationState.ORBIT;
            station.stateTimer = tag.getInt("stateTimer");
            station.maxStateTimer = tag.getInt("maxStateTimer");
            station.hasStation = tag.getBoolean("hasStation");
            station.name = tag.getString("name");
            station.gravityMultiplier = tag.contains("gravity") ? tag.getFloat("gravity") : 1.0F;
            return station;
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("x", this.gridX);
            tag.putInt("z", this.gridZ);
            tag.putString("orbiting", this.orbiting.serializedName());
            tag.putString("target", this.target.serializedName());
            tag.putInt("state", this.state.ordinal());
            tag.putInt("stateTimer", this.stateTimer);
            tag.putInt("maxStateTimer", this.maxStateTimer);
            tag.putBoolean("hasStation", this.hasStation);
            tag.putString("name", this.name);
            tag.putFloat("gravity", this.gravityMultiplier);
            return tag;
        }

        public int gridX() { return this.gridX; }
        public int gridZ() { return this.gridZ; }
        public CelestialBodyId orbiting() { return this.orbiting; }
        public CelestialBodyId target() { return this.target; }
        public StationState state() { return this.state; }
        public int stateTimer() { return this.stateTimer; }
        public int maxStateTimer() { return this.maxStateTimer; }
        public boolean hasStation() { return this.hasStation; }
        public String name() { return this.name; }
        public float gravityMultiplier() { return this.gravityMultiplier; }

        public void setOrbiting(CelestialBodyId orbiting) { this.orbiting = Objects.requireNonNull(orbiting, "orbiting"); }
        public void setTarget(CelestialBodyId target) { this.target = Objects.requireNonNull(target, "target"); }
        public void setState(StationState state, int timeUntilNext) {
            this.state = Objects.requireNonNull(state, "state");
            this.stateTimer = 0;
            this.maxStateTimer = timeUntilNext;
        }
        public void setHasStation(boolean hasStation) { this.hasStation = hasStation; }
        public void setName(String name) { this.name = Objects.requireNonNullElse(name, ""); }
        public void setGravityMultiplier(float gravityMultiplier) { this.gravityMultiplier = gravityMultiplier; }

        /**
         * Old {@code OrbitalStation#update} state transition ordering.  The
         * propulsion-specific leave/arrive durations are supplied by the
         * propulsion port once that block chain is present.
         */
        public void tick(int leaveDuration, int transferDuration, int arriveDuration) {
            if (this.state == StationState.LEAVING && this.stateTimer > this.maxStateTimer) {
                setState(StationState.TRANSFER, transferDuration);
            } else if (this.state == StationState.TRANSFER && this.stateTimer > this.maxStateTimer) {
                this.orbiting = this.target;
                setState(StationState.ARRIVING, arriveDuration);
            } else if (this.state == StationState.ARRIVING && this.stateTimer > this.maxStateTimer) {
                setState(StationState.ORBIT, 0);
            }
            this.stateTimer++;
        }
    }

    public enum StationState {
        ORBIT,
        LEAVING,
        TRANSFER,
        ARRIVING
    }
}

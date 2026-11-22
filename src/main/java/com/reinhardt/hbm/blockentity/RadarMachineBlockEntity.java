package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.api.entity.LegacyRadarDetectable;
import com.reinhardt.hbm.api.machine.RadarCommandReceiver;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.RadarLinkerItem;
import com.reinhardt.hbm.menu.RadarMenu;
import com.reinhardt.hbm.menu.RadarSlotsMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.satellite.SatelliteEventTracker;
import com.reinhardt.hbm.radiation.HbmLivingRadiation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineRadarNT}. The small and large
 * radars share this state machine; only range, altitude and their footprints
 * differ. Terrain for the map is decoded from region files off the server
 * thread, so drawing the background never loads chunks.
 */
public class RadarMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_radar";
    public static final String LARGE_MACHINE_ID = "machine_radar_large";
    public static final int SLOT_COUNT = 10;
    private static final int MAP_SIZE = 40_000;

    private final boolean large;
    private boolean scanMissiles = true;
    private boolean scanShells = true;
    private boolean scanPlayers = true;
    private boolean smartMode = true;
    private boolean redMode = true;
    private boolean showMap;
    private boolean jammed;
    private int pingTimer;
    private int lastRedPower;
    private float rotation;
    private float previousRotation;
    private byte[] map = new byte[MAP_SIZE];
    private final List<RadarTarget> targets = new ArrayList<>();
    /**
     * Unloaded radar terrain is read from the region file without constructing
     * the chunk. The map therefore fills in progressively instead of stalling
     * the server thread, and a large-area radar stays safe to place.
     */
    private final Map<Long, CompletableFuture<Optional<RadarHeightSnapshot>>> chunkReads = new HashMap<>();
    private final Set<Long> missingChunks = new HashSet<>();

    public RadarMachineBlockEntity(BlockPos pos, BlockState state, boolean large) {
        super(large ? HbmBlockEntities.RADAR_LARGE_MACHINE.get() : HbmBlockEntities.RADAR_MACHINE.get(),
                pos, state, SLOT_COUNT);
        this.large = large;
    }

    public boolean isLarge() {
        return this.large;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RadarMachineBlockEntity radar) {
        if (level.isClientSide) {
            radar.tickClient();
            return;
        }
        radar.tickServer(level);
    }

    /** Client animation state: the dish spins while the radar holds charge. */
    private void tickClient() {
        this.previousRotation = this.rotation;
        if (this.energy > 0L) {
            this.rotation += 5.0F;
        }
        // TileEntityMachineRadarNT keeps both interpolation endpoints on the
        // same side of the 360-degree seam. Modulo on only the new angle made
        // 355 -> 0 interpolate backwards through 355 degrees, which was the
        // visible once-per-revolution twitch.
        if (this.rotation >= 360.0F) {
            this.rotation -= 360.0F;
            this.previousRotation -= 360.0F;
        }
    }

    /** Direct port of TileEntityMachineRadarNT#updateEntity and #allocateTargets. */
    private void tickServer(Level level) {
        long beforeCharge = this.energy;
        this.energy = BatteryPackItem.dischargeIntoMachine(this.items.get(9), this.energy, energyCapacity());
        this.jammed = false;

        List<RadarTarget> previousTargets = List.copyOf(this.targets);
        this.targets.clear();
        int redPower = 0;
        long consumption = consumption();
        if (this.worldPosition.getY() >= altitude() && this.energy >= consumption) {
            this.energy -= consumption;
            int range = range();
            AABB bounds = new AABB(
                    this.worldPosition.getX() + 0.5D - range, level.getMinBuildHeight(),
                    this.worldPosition.getZ() + 0.5D - range,
                    this.worldPosition.getX() + 0.5D + range, level.getMaxBuildHeight(),
                    this.worldPosition.getZ() + 0.5D + range
            );
            LegacyRadarDetectable.RadarScanParams params = new LegacyRadarDetectable.RadarScanParams(
                    this.scanMissiles, this.scanShells, this.scanPlayers, this.smartMode
            );
            for (Entity entity : level.getEntities((Entity) null, bounds, Entity::isAlive)) {
                if (entity.getY() - this.worldPosition.getY() <= buffer()) {
                    continue;
                }
                if (entity instanceof LivingEntity living
                        && HbmLivingRadiation.get(living).getDigamma() > 0.001F) {
                    this.jammed = true;
                    this.targets.clear();
                    break;
                }
                RadarTarget target = radarTarget(entity, params);
                if (target == null) {
                    continue;
                }
                this.targets.add(target);
                if (!target.redstone()) {
                    continue;
                }
                if (this.redMode) {
                    double maxRange = range * Math.sqrt(2.0D);
                    double distance = Math.sqrt(Math.pow(target.x() - this.worldPosition.getX(), 2.0D)
                            + Math.pow(target.z() - this.worldPosition.getZ(), 2.0D));
                    redPower = Math.max(redPower, 15 - (int) Math.floor(distance / maxRange * 15.0D));
                } else {
                    redPower = Math.max(redPower, target.blipLevel() + 1);
                }
            }
            if (this.showMap) {
                sampleMap(level, range);
            }
        }

        if (++this.pingTimer >= 80 && this.energy > 0L) {
            level.playSound(null, this.worldPosition, HbmSoundEvents.SONAR_PING.get(),
                    SoundSource.BLOCKS, 5.0F, 1.0F);
            this.pingTimer = 0;
        }
        if (this.lastRedPower != redPower) {
            this.lastRedPower = redPower;
            level.updateNeighborsAt(this.worldPosition, this.getBlockState().getBlock());
            for (BlockPos port : servicePorts()) {
                level.updateNeighborsAt(port, this.getBlockState().getBlock());
            }
        }

        BlockPos linkedPosition = RadarLinkerItem.position(this.items.get(8));
        if (linkedPosition != null && level.getBlockEntity(linkedPosition) instanceof RadarScreenBlockEntity screen) {
            screen.receiveRadarData(this.targets, this.worldPosition, range());
        }

        if (level instanceof ServerLevel serverLevel && level.getGameTime() % 20L == 0L) {
            SatelliteEventTracker.reportRadiation(serverLevel,
                    SatelliteEventTracker.DETECTOR_MEDIUM_DURATION,
                    SatelliteEventTracker.BurstIntensity.MEDIUM,
                    this.worldPosition.getX(), this.worldPosition.getZ());
            SatelliteEventTracker.reportRay(serverLevel, this.worldPosition,
                    SatelliteEventTracker.RayEvent.INFO_RADAR, 200);
        }

        // 1.7.10 sent its radar state every 50 ticks. The modern BE update tag
        // carries the same data.
        if (beforeCharge != this.energy || !previousTargets.equals(this.targets)
                || level.getGameTime() % 50L == 0L) {
            if (level.getGameTime() % 50L == 0L || !previousTargets.equals(this.targets)) {
                setChangedAndSync();
            } else {
                setChanged();
            }
        }
    }

    @Nullable
    private RadarTarget radarTarget(Entity entity, LegacyRadarDetectable.RadarScanParams params) {
        if (entity instanceof LegacyRadarDetectable detectable) {
            if (!detectable.canBeSeenBy(this) || !detectable.paramsApplicable(params)) {
                return null;
            }
            return new RadarTarget(
                    detectable.translationKey(),
                    Math.max(0, Math.min(LegacyRadarDetectable.SPECIAL, detectable.blipLevel())),
                    (int) Math.floor(entity.getX()), (int) Math.floor(entity.getY()),
                    (int) Math.floor(entity.getZ()),
                    entity.getId(), detectable.suppliesRedstone(params)
            );
        }
        if (entity instanceof Player player && this.scanPlayers) {
            return new RadarTarget(player.getName().getString(), LegacyRadarDetectable.PLAYER,
                    (int) Math.floor(player.getX()), (int) Math.floor(player.getY()),
                    (int) Math.floor(player.getZ()),
                    player.getId(), true);
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Terrain map
    // ------------------------------------------------------------------

    private void sampleMap(Level level, int range) {
        if (this.map.length != MAP_SIZE) {
            this.map = new byte[MAP_SIZE];
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        collectCompletedReads(range);
        int readsStarted = 0;
        int readCap = Math.max(0, HbmConfig.RADAR_CHUNK_LOAD_CAP.get());
        long page = level.getGameTime() % 400L;
        for (int offset = 0; offset < 100; offset++) {
            int index = (int) page * 100 + offset;
            int x = this.worldPosition.getX() - range + (index % 200) * range * 2 / 200;
            int z = this.worldPosition.getZ() - range + (index / 200) * range * 2 / 200;
            int chunkX = x >> 4;
            int chunkZ = z >> 4;
            long chunkKey = ChunkPos.asLong(chunkX, chunkZ);

            // getChunkNow is a strict no-load query. Level#getHeight looked
            // harmless here, but internally called ServerChunkCache#getChunk
            // and was the 90% main-thread hotspot in the supplied Spark trace.
            LevelChunk loadedChunk = serverLevel.getChunkSource().getChunkNow(chunkX, chunkZ);
            if (loadedChunk != null) {
                this.missingChunks.remove(chunkKey);
                writeMapHeight(index,
                        loadedChunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15));
                continue;
            }

            if (this.map[index] != 0
                    || this.missingChunks.contains(chunkKey)
                    || this.chunkReads.containsKey(chunkKey)
                    || readsStarted >= readCap) {
                continue;
            }

            boolean generateChunks = HbmConfig.RADAR_GENERATE_CHUNKS.get();
            // Generation is explicitly opt-in, but even then it must not queue
            // an unbounded wall of chunk work. The configured cap is also the
            // maximum number of generated chunks in flight for this radar.
            if (generateChunks && this.chunkReads.size() >= readCap) {
                continue;
            }
            this.chunkReads.put(chunkKey, requestHeightSnapshot(serverLevel, chunkX, chunkZ, generateChunks));
            readsStarted++;
        }
    }

    private CompletableFuture<Optional<RadarHeightSnapshot>> requestHeightSnapshot(
            ServerLevel level, int chunkX, int chunkZ, boolean generateChunks) {
        if (!generateChunks) {
            int minBuildHeight = level.getMinBuildHeight();
            int levelHeight = level.getHeight();
            // ChunkMap#read is region-file IO. Decode the persisted heightmap
            // in its completion stage; never materialise the chunk on the
            // server thread merely to draw the radar background.
            return level.getChunkSource().chunkMap.read(new ChunkPos(chunkX, chunkZ))
                    .handle((storedChunk, error) -> error == null
                            ? storedChunk.flatMap(tag -> RadarHeightSnapshot.fromNbt(
                                    tag, minBuildHeight, levelHeight))
                            : Optional.empty());
        }

        // ServerChunkCache#getChunkFuture blocks when called by the server
        // thread. Calling it from a worker takes its documented asynchronous
        // branch and schedules normal chunk work without parking the tick.
        return CompletableFuture
                .supplyAsync(() -> level.getChunkSource().getChunkFuture(
                        chunkX, chunkZ, ChunkStatus.FULL, true))
                .thenCompose(future -> future)
                .handle((result, error) -> {
                    if (error != null) {
                        return Optional.empty();
                    }
                    net.minecraft.world.level.chunk.ChunkAccess chunk = result.orElse(null);
                    return chunk == null
                            ? Optional.empty()
                            : Optional.of(RadarHeightSnapshot.fromChunk(chunk));
                });
    }

    private void collectCompletedReads(int range) {
        for (var iterator = this.chunkReads.entrySet().iterator(); iterator.hasNext(); ) {
            Map.Entry<Long, CompletableFuture<Optional<RadarHeightSnapshot>>> entry = iterator.next();
            CompletableFuture<Optional<RadarHeightSnapshot>> read = entry.getValue();
            if (!read.isDone()) {
                continue;
            }
            Optional<RadarHeightSnapshot> snapshot = read.getNow(Optional.empty());
            iterator.remove();
            if (snapshot.isPresent()) {
                applyChunkSnapshot(entry.getKey(), snapshot.get(), range);
            } else {
                this.missingChunks.add(entry.getKey());
            }
        }
    }

    private void applyChunkSnapshot(long chunkKey, RadarHeightSnapshot snapshot, int range) {
        int chunkX = ChunkPos.getX(chunkKey);
        int chunkZ = ChunkPos.getZ(chunkKey);
        int originX = this.worldPosition.getX() - range;
        int originZ = this.worldPosition.getZ() - range;
        int diameter = range * 2;

        // Resolve only the map columns/rows represented by this chunk. This
        // immediately consumes one 256-byte snapshot and avoids retaining up
        // to 40,000 decoded chunks for a large radar.
        int[] matchingColumns = new int[200];
        int matchingColumnCount = 0;
        for (int column = 0; column < 200; column++) {
            int x = originX + column * diameter / 200;
            if ((x >> 4) == chunkX) {
                matchingColumns[matchingColumnCount++] = column;
            }
        }
        if (matchingColumnCount == 0) {
            return;
        }
        for (int row = 0; row < 200; row++) {
            int z = originZ + row * diameter / 200;
            if ((z >> 4) != chunkZ) {
                continue;
            }
            for (int offset = 0; offset < matchingColumnCount; offset++) {
                int column = matchingColumns[offset];
                int x = originX + column * diameter / 200;
                writeMapHeight(row * 200 + column, snapshot.height(x & 15, z & 15));
            }
        }
    }

    private void writeMapHeight(int index, int sampledHeight) {
        int height = Math.max(50, Math.min(128, sampledHeight));
        this.map[index] = (byte) height;
    }

    private static final class RadarHeightSnapshot {
        private static final String[] PERSISTED_HEIGHTMAP_KEYS = {
                "WORLD_SURFACE", "MOTION_BLOCKING", "WORLD_SURFACE_WG"
        };
        private final byte[] heights;

        private RadarHeightSnapshot(byte[] heights) {
            this.heights = heights;
        }

        private int height(int localX, int localZ) {
            return Byte.toUnsignedInt(this.heights[(localX & 15) + (localZ & 15) * 16]);
        }

        private static RadarHeightSnapshot fromChunk(net.minecraft.world.level.chunk.ChunkAccess chunk) {
            byte[] heights = new byte[256];
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int height = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    heights[x + z * 16] = (byte) Math.max(50, Math.min(128, height));
                }
            }
            return new RadarHeightSnapshot(heights);
        }

        private static Optional<RadarHeightSnapshot> fromNbt(
                CompoundTag chunkTag, int minBuildHeight, int levelHeight) {
            if (!chunkTag.contains("Heightmaps", Tag.TAG_COMPOUND)) {
                return Optional.empty();
            }
            CompoundTag heightmaps = chunkTag.getCompound("Heightmaps");
            long[] packed = null;
            for (String key : PERSISTED_HEIGHTMAP_KEYS) {
                if (heightmaps.contains(key, Tag.TAG_LONG_ARRAY)) {
                    packed = heightmaps.getLongArray(key);
                    break;
                }
            }
            if (packed == null || packed.length == 0) {
                return Optional.empty();
            }

            try {
                net.minecraft.util.SimpleBitStorage storage = new net.minecraft.util.SimpleBitStorage(
                        net.minecraft.util.Mth.ceillog2(levelHeight + 1), 256, packed);
                byte[] heights = new byte[256];
                for (int index = 0; index < heights.length; index++) {
                    int height = storage.get(index) + minBuildHeight;
                    heights[index] = (byte) Math.max(50, Math.min(128, height));
                }
                return Optional.of(new RadarHeightSnapshot(heights));
            } catch (RuntimeException malformedHeightmap) {
                // A corrupt or height-incompatible saved chunk must never take
                // down the server. It simply remains blank on the radar map.
                return Optional.empty();
            }
        }
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return this.large ? LARGE_MACHINE_ID : MACHINE_ID;
    }

    @Override
    public long energyCapacity() {
        return HbmConfig.RADAR_POWER_CAP.get();
    }

    @Override
    public long energyDemandPerTick() {
        return consumption();
    }

    @Override
    public int outputStart() {
        return SLOT_COUNT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot <= 7) {
            return stack.is(HbmItems.SAT_RELAY.get()) || stack.getItem() instanceof RadarLinkerItem;
        }
        if (slot == 8) {
            return stack.getItem() instanceof RadarLinkerItem;
        }
        return slot == 9 && BatteryPackItem.isBattery(stack);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new RadarMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return this.large ? largeRadarServicePorts() : radarPowerPorts();
    }

    @Override
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return servicePorts().contains(accessorPos);
    }

    public int range() {
        return this.large ? HbmConfig.RADAR_LARGE_RANGE.get() : HbmConfig.RADAR_RANGE.get();
    }

    public long consumption() {
        return HbmConfig.RADAR_CONSUMPTION.get();
    }

    public int buffer() {
        return HbmConfig.RADAR_BUFFER.get();
    }

    public int altitude() {
        return HbmConfig.RADAR_ALTITUDE.get();
    }

    private List<BlockPos> radarPowerPorts() {
        return List.of(
                this.worldPosition.north().immutable(),
                this.worldPosition.east().immutable(),
                this.worldPosition.south().immutable(),
                this.worldPosition.west().immutable()
        );
    }

    private List<BlockPos> largeRadarServicePorts() {
        return List.of(
                this.worldPosition.east(2).immutable(),
                this.worldPosition.west(2).immutable(),
                this.worldPosition.south(2).immutable(),
                this.worldPosition.north(2).immutable()
        );
    }

    private List<BlockPos> servicePorts() {
        return this.large ? largeRadarServicePorts() : List.of();
    }

    // ------------------------------------------------------------------
    // Public API used by the menu, screen and payloads
    // ------------------------------------------------------------------

    public boolean radarScanMissiles() { return this.scanMissiles; }
    public boolean radarScanShells() { return this.scanShells; }
    public boolean radarScanPlayers() { return this.scanPlayers; }
    public boolean radarSmartMode() { return this.smartMode; }
    public boolean radarRedMode() { return this.redMode; }
    public boolean radarShowMap() { return this.showMap; }
    public boolean radarJammed() { return this.jammed; }
    public int radarRangeValue() { return range(); }
    public long radarConsumptionValue() { return consumption(); }
    public int radarRedPower() { return this.lastRedPower; }

    public float radarRotation(float partialTick) {
        return this.previousRotation + (this.rotation - this.previousRotation) * partialTick;
    }

    public List<RadarTarget> radarTargets() {
        return List.copyOf(this.targets);
    }

    public byte radarMapCell(int index) {
        return index >= 0 && index < this.map.length ? this.map[index] : 0;
    }

    /** Actions mirrored from GUIMachineRadarNT. */
    public void applyRadarControl(int action) {
        switch (action) {
            case 0 -> this.scanMissiles = !this.scanMissiles;
            case 1 -> this.scanShells = !this.scanShells;
            case 2 -> this.scanPlayers = !this.scanPlayers;
            case 3 -> this.smartMode = !this.smartMode;
            case 4 -> this.redMode = !this.redMode;
            case 5 -> this.showMap = !this.showMap;
            case 6 -> {
                this.map = new byte[MAP_SIZE];
                this.chunkReads.clear();
                this.missingChunks.clear();
            }
            default -> {
                return;
            }
        }
        setChangedAndSync();
    }

    public void openRadarSlots(ServerPlayer player) {
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (containerId, inventory, menuPlayer) -> new RadarSlotsMenu(containerId, inventory, this),
                Component.translatable("block.reinhardtshbm." + machineId())
        ), buffer -> buffer.writeBlockPos(this.worldPosition));
    }

    /** Direct server-side equivalent of GUIMachineRadarNT's 1-8 relay command keys. */
    public boolean issueRadarCommand(ServerPlayer player, int relaySlot, int targetEntityId, int targetX, int targetZ) {
        if (relaySlot < 0 || relaySlot >= 8 || this.level == null) {
            return false;
        }
        ItemStack link = this.items.get(relaySlot);
        if (!(link.getItem() instanceof RadarLinkerItem)) {
            return false;
        }
        BlockPos targetPos = RadarLinkerItem.position(link);
        if (targetPos == null) {
            return false;
        }
        BlockEntity target = this.level.getBlockEntity(targetPos);
        if (target instanceof MachineDummyBlockEntity dummy) {
            target = dummy.core();
        }
        if (!(target instanceof RadarCommandReceiver receiver)) {
            return false;
        }
        boolean accepted;
        if (targetEntityId >= 0) {
            Entity entity = this.level.getEntity(targetEntityId);
            accepted = entity != null && receiver.sendCommandEntity(entity);
        } else {
            accepted = receiver.sendCommandPosition(targetX, this.worldPosition.getY(), targetZ);
        }
        if (accepted) {
            this.level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    HbmSoundEvents.TECH_BLEEP.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return accepted;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("radar_scan_missiles", this.scanMissiles);
        tag.putBoolean("radar_scan_shells", this.scanShells);
        tag.putBoolean("radar_scan_players", this.scanPlayers);
        tag.putBoolean("radar_smart_mode", this.smartMode);
        tag.putBoolean("radar_red_mode", this.redMode);
        tag.putBoolean("radar_show_map", this.showMap);
        tag.putBoolean("radar_jammed", this.jammed);
        tag.putInt("radar_red_power", this.lastRedPower);
        tag.putByteArray("radar_map", this.map);
        ListTag entries = new ListTag();
        for (RadarTarget target : this.targets) {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", target.name());
            entry.putInt("blip", target.blipLevel());
            entry.putInt("x", target.x());
            entry.putInt("y", target.y());
            entry.putInt("z", target.z());
            entry.putInt("entity", target.entityId());
            entry.putBoolean("redstone", target.redstone());
            entries.add(entry);
        }
        tag.put("radar_targets", entries);
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.put("Slot" + slot, stack.save(registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.scanMissiles = !tag.contains("radar_scan_missiles") || tag.getBoolean("radar_scan_missiles");
        this.scanShells = !tag.contains("radar_scan_shells") || tag.getBoolean("radar_scan_shells");
        this.scanPlayers = !tag.contains("radar_scan_players") || tag.getBoolean("radar_scan_players");
        this.smartMode = !tag.contains("radar_smart_mode") || tag.getBoolean("radar_smart_mode");
        this.redMode = !tag.contains("radar_red_mode") || tag.getBoolean("radar_red_mode");
        this.showMap = tag.getBoolean("radar_show_map");
        this.jammed = tag.getBoolean("radar_jammed");
        this.lastRedPower = Math.max(0, Math.min(15, tag.getInt("radar_red_power")));
        this.map = tag.contains("radar_map") ? tag.getByteArray("radar_map") : new byte[MAP_SIZE];
        if (this.map.length != MAP_SIZE) {
            this.map = new byte[MAP_SIZE];
        }
        this.targets.clear();
        ListTag entries = tag.getList("radar_targets", Tag.TAG_COMPOUND);
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            this.targets.add(new RadarTarget(entry.getString("name"), entry.getInt("blip"),
                    entry.getInt("x"), entry.getInt("y"), entry.getInt("z"),
                    entry.getInt("entity"), entry.getBoolean("redstone")));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }
}

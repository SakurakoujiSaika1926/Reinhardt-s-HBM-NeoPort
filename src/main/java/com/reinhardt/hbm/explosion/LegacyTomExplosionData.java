package com.reinhardt.hbm.explosion;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.radiation.HbmRadiationWorlds;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.world.TomImpactSavedData;
import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * Persistent port of 1.7.10 {@code EntityTomBlast}/{@code ExplosionTom}.
 *
 * <p>TOM deliberately does not share the MK5 ray-explosion implementation:
 * the original effect grows a circular glass crater from the centre outwards,
 * deposits tektite, drives a repeated 1,200-block damage pulse and only then
 * starts the long-term TOM aftermath.  Keeping this cursor in SavedData is the
 * modern equivalent of persisting the old explosion entity.</p>
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class LegacyTomExplosionData extends SavedData {
    private static final String DATA_NAME = ReinhardtsHBM.MOD_ID + "_tom_explosions";
    private static final Factory<LegacyTomExplosionData> FACTORY = new Factory<>(
            LegacyTomExplosionData::new, LegacyTomExplosionData::load);
    // ExplosionTom used the old Overworld's hard-coded sea level.  It is still
    // 63 in 1.21's Overworld; retaining it preserves the authored bowl/rim.
    private static final int LEGACY_TERRAIN_LEVEL = 63;

    private final List<Task> tasks = new ArrayList<>();

    private static LegacyTomExplosionData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static void schedule(ServerLevel level, double x, double y, double z, int radius) {
        LegacyTomExplosionData data = get(level);
        data.tasks.add(new Task(BlockPos.containing(x, y, z), new Vec3(x, y, z), Math.max(1, radius)));
        data.setDirty();
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        LegacyTomExplosionData data = get(level);
        if (data.tasks.isEmpty()) {
            return;
        }
        data.tasks.removeIf(task -> task.tick(level));
        data.setDirty();
    }

    private static LegacyTomExplosionData load(CompoundTag tag, HolderLookup.Provider registries) {
        LegacyTomExplosionData data = new LegacyTomExplosionData();
        ListTag serialized = tag.getList("tasks", Tag.TAG_COMPOUND);
        for (int index = 0; index < serialized.size(); index++) {
            Task task = Task.load(serialized.getCompound(index));
            if (task != null) {
                data.tasks.add(task);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag serialized = new ListTag();
        for (Task task : tasks) {
            serialized.add(task.save());
        }
        tag.put("tasks", serialized);
        return tag;
    }

    private static final class Task {
        private final BlockPos center;
        private final Vec3 effectCenter;
        private final int radius;
        private final int radiusSquared;
        private final int limit;
        private final Map<Long, ShortOpenHashSet> sectionUpdates = new HashMap<>();
        private int n = 1;
        private int lastX;
        private int lastZ;
        // EntityTomBlast initializes at one and increments before its first
        // pair of ExplosionTom updates.
        private int speed = 1;
        private boolean terrainFinished;

        private Task(BlockPos center, Vec3 effectCenter, int radius) {
            this.center = center.immutable();
            this.effectCenter = effectCenter;
            this.radius = radius;
            this.radiusSquared = radius * radius;
            this.limit = radiusSquared * 4;
        }

        private boolean tick(ServerLevel level) {
            if (!terrainFinished) {
                speed++;
                for (int index = 0; index < speed; index++) {
                    breakColumn(level, lastX, lastZ);
                    advanceSpiral();
                    if (n > limit) {
                        terrainFinished = true;
                        break;
                    }
                }
                flushSectionUpdates(level);
            }

            if (!terrainFinished) {
                // These two sound/damage calls are directly paired in the old
                // EntityTomBlast tick after its terrain expansion work.
                if (level.random.nextInt(5) == 0) {
                    level.playSound(null, effectCenter.x, effectCenter.y, effectCenter.z,
                            SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT,
                            10_000.0F, 0.8F + level.random.nextFloat() * 0.2F);
                }
                level.playSound(null, effectCenter.x, effectCenter.y, effectCenter.z,
                        SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT,
                        10_000.0F, 0.8F + level.random.nextFloat() * 0.2F);
                NukeExplosionManager.applySpecialBlastDamagePulse(level, effectCenter, radius);
                return false;
            }

            TomImpactSavedData.get(level).beginImpact();
            return true;
        }

        private void advanceSpiral() {
            int shell = (int) Math.floor((Math.sqrt(n) + 1.0D) / 2.0D);
            int shell2 = shell * 2;
            int leg = (int) Math.floor((n - (shell2 - 1) * (shell2 - 1)) / (double) shell2);
            int element = n - (shell2 - 1) * (shell2 - 1) - shell2 * leg - shell + 1;
            lastX = leg == 0 ? shell : leg == 1 ? -element : leg == 2 ? -shell : element;
            lastZ = leg == 0 ? element : leg == 1 ? shell : leg == 2 ? -element : -shell;
            n++;
        }

        private void breakColumn(ServerLevel level, int x, int z) {
            if (radiusSquared - (x * x + z * z) <= 0) {
                return;
            }
            int worldX = center.getX() + x;
            int worldZ = center.getZ() + z;
            double distance = Math.sqrt((double) x * x + (double) z * z);
            LevelChunk centerChunk = level.getChunk(SectionPos.blockToSectionCoord(worldX),
                    SectionPos.blockToSectionCoord(worldZ));

            double craterBowl = LEGACY_TERRAIN_LEVEL
                    - Math.exp(-(distance * distance) / 40_000.0D) * 13.0D
                    + level.random.nextInt(2);
            double craterPeak = craterBowl
                    + Math.exp(-((distance - 200.0D) * (distance - 200.0D)) / 400.0D) * 13.0D;
            int craterFloor = (int) (craterPeak
                    + Math.exp(-((distance - 500.0D) * (distance - 500.0D)) / 2_000.0D) * 37.0D);

            // Old code searched downward from Y=256 for the first block or
            // crater floor.  WORLD_SURFACE yields that same first occupied Y
            // while allowing the modern 1.21 build ceiling to participate.
            int topSolidY = level.getHeight(Heightmap.Types.WORLD_SURFACE, worldX, worldZ) - 1;
            int y = Math.max(craterFloor, Math.min(level.getMaxBuildHeight() - 1, topSolidY));
            int threshold = (int) (distance * ((LEGACY_TERRAIN_LEVEL - 14) + 20) / radius)
                    + level.random.nextInt(2) - 20;
            int bottom = Math.max(level.getMinBuildHeight(), threshold + 1);

            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(worldX, y, worldZ);
            while (y >= bottom) {
                cursor.set(worldX, y, worldZ);
                if (y <= craterFloor) {
                    fastSetBlock(level, centerChunk, cursor,
                            level.random.nextInt(200) == 0
                                    ? HbmBlocks.ORE_TEKTITE_OSMIRIDIUM.get().defaultBlockState()
                                    : HbmBlocks.TEKTITE.get().defaultBlockState());
                } else if (y > LEGACY_TERRAIN_LEVEL + 1) {
                    if (distance < 500.0D) {
                        clearLegacyCombustibles(level, worldX, y, worldZ);
                        fastSetBlock(level, centerChunk, cursor, Blocks.AIR.defaultBlockState());
                    }
                } else {
                    floodLegacyCrater(level, centerChunk, worldX, y, worldZ);
                }
                y--;
            }
        }

        /**
         * 1.7.10 cleared a five-cubed neighborhood of water/ice/snow/burnable
         * blocks before removing each interior column.  A fluid state is also
         * treated as removable here so waterlogged modern blocks cannot leave
         * the suspended-water artefact removed from the other nuke paths.
         */
        private void clearLegacyCombustibles(ServerLevel level, int x, int y, int z) {
            BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    int targetY = y + dy;
                    if (targetY < level.getMinBuildHeight() || targetY >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    for (int dz = -2; dz <= 2; dz++) {
                        neighbor.set(x + dx, targetY, z + dz);
                        BlockState state = level.getBlockState(neighbor);
                        if (isTomClearable(level, neighbor, state)) {
                            setBlockAt(level, neighbor, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }

        private void floodLegacyCrater(ServerLevel level, LevelChunk centerChunk, int x, int y, int z) {
            BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
            BlockPos.MutableBlockPos legacyCenterZ = new BlockPos.MutableBlockPos();
            BlockState lava = Blocks.LAVA.defaultBlockState();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    neighbor.set(x + dx, y, z + dz);
                    legacyCenterZ.set(x, y, z + dz);
                    BlockState state = level.getBlockState(neighbor);
                    if (isTomLiquidOrIce(state) || level.getBlockState(legacyCenterZ).isAir()) {
                        setBlockAt(level, neighbor, lava);
                        fastSetBlock(level, centerChunk, new BlockPos(x, y, z), lava);
                    }
                }
            }
            fastSetBlock(level, centerChunk, new BlockPos(x, y, z), lava);
        }

        private static boolean isTomClearable(ServerLevel level, BlockPos pos, BlockState state) {
            return !state.getFluidState().isEmpty()
                    || state.is(BlockTags.ICE)
                    || state.is(BlockTags.SNOW)
                    || state.isFlammable(level, pos, Direction.UP);
        }

        private static boolean isTomLiquidOrIce(BlockState state) {
            return !state.getFluidState().isEmpty() || state.is(BlockTags.ICE);
        }

        private void setBlockAt(ServerLevel level, BlockPos pos, BlockState replacement) {
            LevelChunk chunk = level.getChunk(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
            fastSetBlock(level, chunk, pos, replacement);
        }

        private void fastSetBlock(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState replacement) {
            int sectionIndex = level.getSectionIndex(pos.getY());
            if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                return;
            }
            BlockState previous = level.getBlockState(pos);
            if (previous == replacement || previous.equals(replacement)) {
                return;
            }
            if (previous.hasBlockEntity()) {
                chunk.removeBlockEntity(pos);
            }
            LevelChunkSection section = chunk.getSection(sectionIndex);
            section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, replacement, false);
            chunk.setUnsaved(true);
            long sectionKey = SectionPos.asLong(
                    SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getY()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
            sectionUpdates.computeIfAbsent(sectionKey, unused -> new ShortOpenHashSet())
                    .add(SectionPos.sectionRelativePos(pos));
            HbmRadiationWorlds.invalidateResistanceSection(level, sectionKey);
        }

        private void flushSectionUpdates(ServerLevel level) {
            for (Map.Entry<Long, ShortOpenHashSet> entry : sectionUpdates.entrySet()) {
                SectionPos sectionPos = SectionPos.of(entry.getKey());
                LevelChunk chunk = level.getChunkSource().getChunkNow(sectionPos.x(), sectionPos.z());
                if (chunk == null) {
                    continue;
                }
                int sectionIndex = level.getSectionIndex(sectionPos.minBlockY());
                if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                    continue;
                }
                ShortSet positions = entry.getValue();
                ClientboundSectionBlocksUpdatePacket packet = new ClientboundSectionBlocksUpdatePacket(
                        sectionPos, positions, chunk.getSection(sectionIndex));
                for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(sectionPos.chunk(), false)) {
                    player.connection.send(packet);
                }
            }
            sectionUpdates.clear();
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("center", center.asLong());
            tag.putDouble("effectX", effectCenter.x);
            tag.putDouble("effectY", effectCenter.y);
            tag.putDouble("effectZ", effectCenter.z);
            tag.putInt("radius", radius);
            tag.putInt("n", n);
            tag.putInt("lastX", lastX);
            tag.putInt("lastZ", lastZ);
            tag.putInt("speed", speed);
            tag.putBoolean("terrainFinished", terrainFinished);
            return tag;
        }

        private static Task load(CompoundTag tag) {
            int radius = Math.max(1, tag.getInt("radius"));
            BlockPos center = BlockPos.of(tag.getLong("center"));
            Vec3 effectCenter = tag.contains("effectX")
                    ? new Vec3(tag.getDouble("effectX"), tag.getDouble("effectY"), tag.getDouble("effectZ"))
                    : center.getCenter();
            Task task = new Task(center, effectCenter, radius);
            task.n = Math.max(1, tag.getInt("n"));
            task.lastX = tag.getInt("lastX");
            task.lastZ = tag.getInt("lastZ");
            task.speed = Math.max(1, tag.getInt("speed"));
            task.terrainFinished = tag.getBoolean("terrainFinished");
            return task;
        }
    }
}

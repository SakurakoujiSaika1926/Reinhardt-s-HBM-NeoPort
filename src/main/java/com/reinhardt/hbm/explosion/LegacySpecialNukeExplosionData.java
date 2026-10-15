package com.reinhardt.hbm.explosion;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.radiation.HbmRadiationWorlds;
import com.reinhardt.hbm.registry.HbmBlocks;
import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;

/**
 * Persistent, main-thread implementations of the three non-MK5 legacy
 * explosion algorithms.  The old mod stored this cursor state on explosion
 * entities; SavedData is the modern equivalent and prevents a save/reload
 * from truncating a partially expanded blast.
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class LegacySpecialNukeExplosionData extends SavedData {
    private static final String DATA_NAME = ReinhardtsHBM.MOD_ID + "_special_nuke_explosions";
    private static final Factory<LegacySpecialNukeExplosionData> FACTORY = new Factory<>(
            LegacySpecialNukeExplosionData::new, LegacySpecialNukeExplosionData::load);
    private static final DustParticleOptions FLEIJA_DUST =
            new DustParticleOptions(new Vector3f(0.05F, 0.75F, 1.0F), 2.5F);
    private static final DustParticleOptions SOLINIUM_DUST =
            new DustParticleOptions(new Vector3f(0.25F, 0.45F, 1.0F), 3.0F);

    private final Queue<Task> tasks = new ArrayDeque<>();

    public enum Mode {
        FLEIJA,
        SOLINIUM,
        BALEFIRE
    }

    private static LegacySpecialNukeExplosionData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static void schedule(ServerLevel level, BlockPos center, int radius, Mode mode) {
        schedule(level, center, center.getCenter(), radius, mode);
    }

    public static void schedule(ServerLevel level, BlockPos terrainCenter, Vec3 effectCenter,
                                int radius, Mode mode) {
        LegacySpecialNukeExplosionData data = get(level);
        data.tasks.add(new Task(terrainCenter, effectCenter, Math.max(1, radius), mode, initialSpeed(mode)));
        data.setDirty();
    }

    public static boolean hasActiveTasks(ServerLevel level) {
        return !get(level).tasks.isEmpty();
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        LegacySpecialNukeExplosionData data = get(level);
        Task task = data.tasks.peek();
        if (task == null) {
            return;
        }
        if (task.tick(level)) {
            data.tasks.remove();
        }
        data.setDirty();
    }

    private static int initialSpeed(Mode mode) {
        if (mode == Mode.BALEFIRE) {
            return 1;
        }
        try {
            return Math.max(1, HbmConfig.NUKE_BLAST_SPEED.get());
        } catch (IllegalStateException ignored) {
            return 1_024;
        }
    }

    private static LegacySpecialNukeExplosionData load(CompoundTag tag, HolderLookup.Provider registries) {
        LegacySpecialNukeExplosionData data = new LegacySpecialNukeExplosionData();
        ListTag list = tag.getList("tasks", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            Task task = Task.load(list.getCompound(index));
            if (task != null) {
                data.tasks.add(task);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Task task : tasks) {
            list.add(task.save());
        }
        tag.put("tasks", list);
        return tag;
    }

    private static final class Task {
        private final BlockPos center;
        private final Vec3 effectCenter;
        private final int radius;
        private final int radiusSquared;
        private final int limit;
        private final Mode mode;
        private final Map<Long, ShortOpenHashSet> sectionUpdates = new HashMap<>();
        private int n = 1;
        private int lastX;
        private int lastZ;
        private int speed;
        private int visualAge;
        private boolean terrainFinished;

        private Task(BlockPos center, Vec3 effectCenter, int radius, Mode mode, int speed) {
            this.center = center.immutable();
            this.effectCenter = effectCenter;
            this.radius = radius;
            this.radiusSquared = radius * radius;
            this.limit = radiusSquared * 4;
            this.mode = mode;
            this.speed = speed;
        }

        private boolean tick(ServerLevel level) {
            emitVisuals(level);
            visualAge++;

            if (!terrainFinished) {
                speed++;
                for (int index = 0; index < speed; index++) {
                    breakColumn(level, lastX, lastZ);
                    int shell = (int) Math.floor((Math.sqrt(n) + 1.0D) / 2.0D);
                    int shell2 = shell * 2;
                    if (shell2 == 0) {
                        terrainFinished = true;
                        break;
                    }
                    int leg = (int) Math.floor((n - (shell2 - 1) * (shell2 - 1)) / (double) shell2);
                    int element = n - (shell2 - 1) * (shell2 - 1) - shell2 * leg - shell + 1;
                    lastX = leg == 0 ? shell : leg == 1 ? -element : leg == 2 ? -shell : element;
                    lastZ = leg == 0 ? element : leg == 1 ? shell : leg == 2 ? -element : -shell;
                    n++;
                    if (n > limit) {
                        terrainFinished = true;
                        break;
                    }
                }
                flushSectionUpdates(level);
            }

            if (!terrainFinished) {
                if (mode != Mode.BALEFIRE) {
                    level.playSound(null, effectCenter.x, effectCenter.y, effectCenter.z,
                            SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE,
                            10_000.0F, 0.8F + level.random.nextFloat() * 0.2F);
                }
                if (mode == Mode.SOLINIUM) {
                    NukeExplosionManager.applySoliniumRadiationPulse(level, effectCenter, radius);
                } else {
                    NukeExplosionManager.applySpecialBlastDamagePulse(level, effectCenter, radius);
                }
            }

            int visualDuration = mode == Mode.SOLINIUM ? radius : 1;
            return terrainFinished && visualAge >= visualDuration;
        }

        private void breakColumn(ServerLevel level, int x, int z) {
            switch (mode) {
                case FLEIJA -> breakFleijaColumn(level, x, z);
                case SOLINIUM -> breakSoliniumColumn(level, x, z);
                case BALEFIRE -> breakBalefireColumn(level, x, z);
            }
        }

        private void breakFleijaColumn(ServerLevel level, int x, int z) {
            int remaining = radiusSquared - x * x - z * z;
            if (remaining <= 0) {
                return;
            }
            int verticalRadius = (int) Math.sqrt(remaining);
            int worldX = center.getX() + x;
            int worldZ = center.getZ() + z;
            LevelChunk chunk = level.getChunk(SectionPos.blockToSectionCoord(worldX), SectionPos.blockToSectionCoord(worldZ));
            int top = Math.min(level.getMaxBuildHeight() - 1, center.getY() + verticalRadius);
            // 1.7.10 deliberately left Y=0 intact (posY + y > 0).
            int bottom = Math.max(level.getMinBuildHeight() + 1, center.getY() - verticalRadius + 1);
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = top; y >= bottom; y--) {
                cursor.set(worldX, y, worldZ);
                BlockState state = level.getBlockState(cursor);
                if (!state.isAir() && !state.is(HbmBlocks.STATUE_ELB_F.get())) {
                    fastSetAir(level, chunk, cursor, state);
                }
            }
        }

        private void breakSoliniumColumn(ServerLevel level, int x, int z) {
            int remaining = radiusSquared - x * x - z * z;
            if (remaining <= 0) {
                return;
            }
            int verticalRadius = (int) Math.sqrt(remaining);
            int worldX = center.getX() + x;
            int worldZ = center.getZ() + z;
            // Loading is deliberate: the old persistent explosion did not
            // silently treat an unloaded chunk as air and permanently skip it.
            level.getChunk(SectionPos.blockToSectionCoord(worldX), SectionPos.blockToSectionCoord(worldZ));
            int top = Math.min(level.getMaxBuildHeight() - 1, center.getY() + verticalRadius);
            int bottom = Math.max(level.getMinBuildHeight(), center.getY() - verticalRadius + 1);
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = top; y >= bottom; y--) {
                cursor.set(worldX, y, worldZ);
                BlockState state = level.getBlockState(cursor);
                if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM)
                        || state.is(HbmBlocks.WASTE_EARTH.get()) || state.is(HbmBlocks.WASTE_MYCELIUM.get())) {
                    level.setBlock(cursor, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                } else if (isSoliniumVegetation(state)) {
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        private void breakBalefireColumn(ServerLevel level, int x, int z) {
            int distance = (int) (radius - Math.sqrt(x * x + z * z));
            if (distance <= 0) {
                return;
            }
            int worldX = center.getX() + x;
            int worldZ = center.getZ() + z;
            level.getChunk(SectionPos.blockToSectionCoord(worldX), SectionPos.blockToSectionCoord(worldZ));
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, worldX, worldZ);
            int maxDepth = (int) (10.0D + radius * 0.25D);
            int depth = (int) (maxDepth * distance / (double) radius + Math.sin(distance * 0.15D + 2.0D) * 2.0D);
            depth = Math.max(y - depth, level.getMinBuildHeight());
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(worldX, y, worldZ);
            while (cursor.getY() > depth) {
                BlockState state = level.getBlockState(cursor);
                if (state.is(HbmBlocks.BLOCK_SCHRABIDIUM_CLUSTER.get())) {
                    if (level.random.nextInt(10) == 0) {
                        level.setBlock(cursor.above(), HbmBlocks.BALEFIRE.get().defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(cursor, HbmBlocks.BLOCK_EUPHEMIUM_CLUSTER.get().defaultBlockState(), Block.UPDATE_ALL);
                    }
                    return;
                }
                level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                cursor.move(0, -1, 0);
            }
            if (level.random.nextInt(10) == 0) {
                level.setBlock(new BlockPos(worldX, depth + 1, worldZ), HbmBlocks.BALEFIRE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                if (level.getBlockState(cursor).is(HbmBlocks.BLOCK_SCHRABIDIUM_CLUSTER.get())) {
                    level.setBlock(cursor, HbmBlocks.BLOCK_EUPHEMIUM_CLUSTER.get().defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            for (int targetY = depth; targetY > depth - 5 && targetY >= level.getMinBuildHeight(); targetY--) {
                cursor.set(worldX, targetY, worldZ);
                if (level.getBlockState(cursor).is(Blocks.STONE)) {
                    level.setBlock(cursor, HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }

        private static boolean isSoliniumVegetation(BlockState state) {
            Block block = state.getBlock();
            String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
            return state.is(BlockTags.LOGS)
                    || state.is(BlockTags.PLANKS)
                    || state.is(BlockTags.LEAVES)
                    || state.is(BlockTags.FLOWERS)
                    || state.is(BlockTags.SAPLINGS)
                    // Closest modern equivalent of 1.7.10 Material.wood and
                    // Material.gourd; unlike replaceable_by_trees this does
                    // not erase unrelated snow/soil blocks.
                    || state.is(BlockTags.MINEABLE_WITH_AXE)
                    || block instanceof BushBlock
                    || block instanceof LeavesBlock
                    || block instanceof VineBlock
                    || block == Blocks.CACTUS
                    || block == Blocks.SPONGE
                    || block == Blocks.WET_SPONGE
                    || path.contains("coral");
        }

        private void fastSetAir(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state) {
            int sectionIndex = level.getSectionIndex(pos.getY());
            if (sectionIndex < 0 || sectionIndex >= level.getSectionsCount()) {
                return;
            }
            if (state.hasBlockEntity()) {
                chunk.removeBlockEntity(pos);
            }
            LevelChunkSection section = chunk.getSection(sectionIndex);
            section.setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15,
                    Blocks.AIR.defaultBlockState(), false);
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

        private void emitVisuals(ServerLevel level) {
            if (mode == Mode.FLEIJA && visualAge < Math.min(radius, 120)) {
                level.sendParticles(FLEIJA_DUST, effectCenter.x, effectCenter.y, effectCenter.z,
                        24, Math.max(1.0D, radius * 0.08D), Math.max(1.0D, radius * 0.05D),
                        Math.max(1.0D, radius * 0.08D), 0.08D);
                level.sendParticles(ParticleTypes.END_ROD, effectCenter.x, effectCenter.y, effectCenter.z,
                        8, radius * 0.04D, radius * 0.04D, radius * 0.04D, 0.12D);
            } else if (mode == Mode.SOLINIUM && visualAge < radius) {
                level.sendParticles(SOLINIUM_DUST, effectCenter.x, effectCenter.y + 1.5D, effectCenter.z,
                        32, Math.max(1.0D, radius * 0.08D), Math.max(2.0D, radius * 0.3D),
                        Math.max(1.0D, radius * 0.08D), 0.05D);
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(effectCenter.x, Mth.clamp(effectCenter.y + 200.0D,
                            level.getMinBuildHeight(), level.getMaxBuildHeight() - 1), effectCenter.z);
                    bolt.setVisualOnly(true);
                    level.addFreshEntity(bolt);
                }
            }
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("center", center.asLong());
            tag.putDouble("effectX", effectCenter.x);
            tag.putDouble("effectY", effectCenter.y);
            tag.putDouble("effectZ", effectCenter.z);
            tag.putInt("radius", radius);
            tag.putString("mode", mode.name());
            tag.putInt("n", n);
            tag.putInt("lastX", lastX);
            tag.putInt("lastZ", lastZ);
            tag.putInt("speed", speed);
            tag.putInt("visualAge", visualAge);
            tag.putBoolean("terrainFinished", terrainFinished);
            return tag;
        }

        private static Task load(CompoundTag tag) {
            Mode mode;
            try {
                mode = Mode.valueOf(tag.getString("mode"));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
            int radius = Math.max(1, tag.getInt("radius"));
            BlockPos center = BlockPos.of(tag.getLong("center"));
            Vec3 effectCenter = tag.contains("effectX")
                    ? new Vec3(tag.getDouble("effectX"), tag.getDouble("effectY"), tag.getDouble("effectZ"))
                    : center.getCenter();
            Task task = new Task(center, effectCenter, radius, mode,
                    Math.max(1, tag.getInt("speed")));
            task.n = Math.max(1, tag.getInt("n"));
            task.lastX = tag.getInt("lastX");
            task.lastZ = tag.getInt("lastZ");
            task.visualAge = Math.max(0, tag.getInt("visualAge"));
            task.terrainFinished = tag.getBoolean("terrainFinished");
            return task;
        }
    }
}

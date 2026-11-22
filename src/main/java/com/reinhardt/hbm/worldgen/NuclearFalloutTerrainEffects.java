package com.reinhardt.hbm.worldgen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LegacyVariantBlock;
import com.reinhardt.hbm.block.MachineDummyBlock;
import com.reinhardt.hbm.block.SellafieldSlakedBlock;
import com.reinhardt.hbm.block.VolcanoCoreBlock;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.radiation.ChunkRadiationData;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class NuclearFalloutTerrainEffects extends SavedData {
    private static final String DATA_NAME = ReinhardtsHBM.MOD_ID + "_nuclear_fallout_tasks";
    private static final Factory<NuclearFalloutTerrainEffects> FACTORY = new Factory<>(
            NuclearFalloutTerrainEffects::new, NuclearFalloutTerrainEffects::load);
    private static final int DEFAULT_TICK_DELAY = 4;
    private static final int MAX_CHUNKS_PER_BATCH = 1;
    private static final int WOOD_EFFECT_RANGE_PERCENT = 65;
    private final Deque<FalloutTask> tasks = new ArrayDeque<>();

    private NuclearFalloutTerrainEffects() {
    }

    private static NuclearFalloutTerrainEffects get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static void scheduleRbmkMeltdown(ServerLevel level, BlockPos center, boolean digamma) {
        int scale = rbmkFalloutRange();
        if (scale <= 0) {
            return;
        }
        schedule(level, center, scale, rbmkFalloutDelay(), true, false);
    }

    public static void schedule(ServerLevel level, BlockPos center, int scale) {
        schedule(level, center, scale, nukeFalloutDelay());
    }

    public static void schedule(ServerLevel level, BlockPos center, int scale, int tickDelay) {
        schedule(level, center, scale, tickDelay, true, true);
    }

    /** Schedules nuclear-blast fallout without converting soil to waste earth. */
    public static void scheduleNuclearExplosion(ServerLevel level, BlockPos center, int scale) {
        schedule(level, center, scale, nukeFalloutDelay(), false, false);
    }

    private static void schedule(ServerLevel level, BlockPos center, int scale, int tickDelay,
                                 boolean convertGroundToWasteEarth, boolean transmuteBuriedUranium) {
        NuclearFalloutTerrainEffects data = get(level);
        data.tasks.addLast(FalloutTask.create(center, Math.max(1, scale), Math.max(0, tickDelay),
                convertGroundToWasteEarth, transmuteBuriedUranium));
        data.setDirty();
    }

    public static void scheduleDeferred(ServerLevel level, BlockPos center, int scale, int startDelay) {
        NuclearFalloutTerrainEffects data = get(level);
        data.tasks.addLast(FalloutTask.createDeferred(
                center, Math.max(1, scale), nukeFalloutDelay(), Math.max(0, startDelay), true, false));
        data.setDirty();
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        NuclearFalloutTerrainEffects data = get(level);
        if (data.tasks.isEmpty()) {
            return;
        }
        FalloutTask task = data.tasks.peekFirst();
        if (task.tick(level)) {
            data.tasks.removeFirst();
        }
        data.setDirty();
    }

    private static void processChunk(ServerLevel level, FalloutTask task, long chunkKey, boolean outer) {
        int chunkX = unpackX(chunkKey);
        int chunkZ = unpackZ(chunkKey);
        // The legacy entity held a chunk-loading ticket for its queued work.
        // Loading here is intentional: treating an unloaded chunk as an empty
        // result would permanently punch holes into the fallout footprint.
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        CraterBiomeEffects.applyToChunk(level, chunk, task.center, task.scale, outer);
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                double distance = Math.hypot(x - (task.center.getX() + 0.5D), z - (task.center.getZ() + 0.5D));
                if (outer && distance > task.scale) {
                    continue;
                }
                stomp(level, chunk, task, x, z, distance * 100.0D / task.scale);
            }
        }
    }

    /**
     * The 1.7.10 radioactive-barrel waste pass crossed the full 3D blast volume,
     * unlike fallout rain, which only stomps the surface. Scan uranium-bearing
     * palette sections so this legacy schrabidium route reaches buried ore
     * without paying for a blind per-block scan of every chunk.
     */
    private static void processBuriedUraniumChunk(ServerLevel level, FalloutTask task, long chunkKey) {
        int chunkX = unpackX(chunkKey);
        int chunkZ = unpackZ(chunkKey);
        LevelChunk chunk = level.getChunk(chunkX, chunkZ);
        LevelChunkSection[] sections = chunk.getSections();
        int minBuildHeight = level.getMinBuildHeight();
        RandomSource random = level.random;

        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            LevelChunkSection section = sections[sectionIndex];
            if (section.hasOnlyAir() || !section.maybeHas(NuclearFalloutTerrainEffects::isUraniumOre)) {
                continue;
            }
            int minY = minBuildHeight + sectionIndex * 16;
            for (int index = 0; index < 16 * 16 * 16; index++) {
                int localX = index & 15;
                int localZ = (index >>> 4) & 15;
                int localY = (index >>> 8) & 15;
                BlockState state = section.getBlockState(localX, localY, localZ);
                if (!isUraniumOre(state)) {
                    continue;
                }

                int x = (chunkX << 4) + localX;
                int y = minY + localY;
                int z = (chunkZ << 4) + localZ;
                if (!insideLegacyWasteVolume(task, x, y, z, random)) {
                    continue;
                }
                transmuteUraniumOre(level, new BlockPos(x, y, z), state, random);
            }
        }
    }

    private static boolean isUraniumOre(BlockState state) {
        return state.is(block("ore_uranium"))
                || state.is(block("ore_deepslate_uranium"))
                || state.is(block("ore_nether_uranium"))
                || state.is(block("ore_gneiss_uranium"));
    }

    private static void transmuteUraniumOre(ServerLevel level, BlockPos pos, BlockState state,
                                            RandomSource random) {
        if (state.is(block("ore_uranium"))) {
            transmuteUranium(level, pos, random, "ore_schrabidium", "ore_uranium_scorched");
        } else if (state.is(block("ore_deepslate_uranium"))) {
            transmuteUranium(level, pos, random, "ore_deepslate_schrabidium", "ore_deepslate_uranium_scorched");
        } else if (state.is(block("ore_nether_uranium"))) {
            transmuteUranium(level, pos, random, "ore_nether_schrabidium", "ore_nether_uranium_scorched");
        } else if (state.is(block("ore_gneiss_uranium"))) {
            transmuteUranium(level, pos, random, "ore_gneiss_schrabidium", "ore_gneiss_uranium_scorched");
        }
    }

    private static boolean insideLegacyWasteVolume(FalloutTask task, int x, int y, int z,
                                                   RandomSource random) {
        long radiusSquared = (long) task.scale * task.scale;
        long halfRadiusSquared = radiusSquared / 2L;
        int variance = Math.max(1, (int) (halfRadiusSquared / 5L));
        long cutoff = halfRadiusSquared + random.nextInt(variance);
        long dx = (long) x - task.center.getX();
        long dy = (long) y - task.center.getY();
        long dz = (long) z - task.center.getZ();
        return dx * dx + dy * dy + dz * dz < cutoff;
    }

    private static Deque<Long> gatherBuriedUraniumChunks(BlockPos center, int scale) {
        long radiusSquared = (long) scale * scale;
        long halfRadiusSquared = radiusSquared / 2L;
        int variance = Math.max(1, (int) (halfRadiusSquared / 5L));
        long maxHorizontalDistanceSquared = halfRadiusSquared + variance - 1L;
        int maxRadius = (int) Math.ceil(Math.sqrt(maxHorizontalDistanceSquared));
        int minChunkX = Math.floorDiv(center.getX() - maxRadius, 16);
        int maxChunkX = Math.floorDiv(center.getX() + maxRadius, 16);
        int minChunkZ = Math.floorDiv(center.getZ() - maxRadius, 16);
        int maxChunkZ = Math.floorDiv(center.getZ() + maxRadius, 16);
        Deque<Long> chunks = new ArrayDeque<>();

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            int minX = chunkX << 4;
            int closestX = Math.max(minX, Math.min(center.getX(), minX + 15));
            long dx = (long) closestX - center.getX();
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                int minZ = chunkZ << 4;
                int closestZ = Math.max(minZ, Math.min(center.getZ(), minZ + 15));
                long dz = (long) closestZ - center.getZ();
                if (dx * dx + dz * dz < maxHorizontalDistanceSquared) {
                    chunks.addLast(pack(chunkX, chunkZ));
                }
            }
        }
        return chunks;
    }

    private static void stomp(ServerLevel level, LevelChunk chunk, FalloutTask task, int x, int z, double distancePercent) {
        int depth = 0;
        int minY = level.getMinBuildHeight();
        int maxY = Math.min(level.getMaxBuildHeight() - 2, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) + 1);
        if (maxY < minY) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();
        RandomSource random = level.random;

        for (int y = maxY; y >= minY; y--) {
            if (depth >= 3) {
                return;
            }

            pos.set(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(block("fallout")) || state.getFluidState().getType() != Fluids.EMPTY) {
                continue;
            }

            // EntityFalloutRain upgraded an ordinary volcano core in place
            // before applying any surface fallout conversion. Preserve its
            // five-mode block state when replacing the block type.
            if (state.is(HbmBlocks.VOLCANO_CORE.get())) {
                int mode = state.getValue(VolcanoCoreBlock.MODE);
                level.setBlock(pos, HbmBlocks.VOLCANO_RAD_CORE.get().defaultBlockState()
                        .setValue(VolcanoCoreBlock.MODE, mode), Block.UPDATE_ALL);
                continue;
            }

            above.set(x, y + 1, z);
            BlockState aboveState = level.getBlockState(above);
            if (depth == 0 && canReceiveFallout(level, above, aboveState)) {
                double d = distancePercent / 100.0D;
                double chance = 0.1D - Math.pow(d - 0.7D, 2.0D);
                if (chance >= random.nextDouble()) {
                    setIfPresent(level, above, "fallout");
                    ChunkRadiationData.get(level).incrementRadiation(above, 0.25D, 10_000.0D);
                }
            }

            if (distancePercent < WOOD_EFFECT_RANGE_PERCENT && state.ignitedByLava()) {
                if (random.nextInt(5) == 0 && aboveState.isAir()) {
                    level.setBlock(above, Blocks.FIRE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }

            Conversion conversion = convert(level, pos, state, distancePercent, random,
                    task.convertGroundToWasteEarth);
            makeUnsupportedTerrainFall(level, pos, state, distancePercent, depth);
            if (conversion.applied()) {
                if (conversion.restrictsDepth()) {
                    depth++;
                }
                continue;
            }

            // EntityFalloutRain used Block.isNormalCube(), not collision shape.
            // Glass, leaves and other transparent full-collision blocks did
            // not consume the three-block fallout depth budget.
            if (state.isSolidRender(level, pos)) {
                depth++;
            }
        }
    }

    private static Conversion convert(ServerLevel level, BlockPos pos, BlockState state, double distancePercent,
                                      RandomSource random, boolean convertGroundToWasteEarth) {
        List<FalloutRuleOverrides.Rule> overrideRules = FalloutRuleOverrides.rulesOrNull();
        if (overrideRules != null) {
            FalloutRuleOverrides.Result result = FalloutRuleOverrides.apply(
                    level, pos, state, distancePercent, random, overrideRules);
            if (result != null) {
                return Conversion.applied(result.restrictDepth());
            }
            if (convertGroundToWasteEarth && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                    || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT))) {
                return replaceIfPresent(level, pos, "waste_earth", true);
            }
            return Conversion.NONE;
        }

        if (state.is(HbmBlocks.GLYPHID_BASE.get())) {
            return setGlyphidVariant(level, pos, state, LegacyVariantBlock.VARIANT, 2);
        }
        if (state.is(HbmBlocks.GLYPHID_SPAWNER.get())) {
            return setGlyphidVariant(level, pos, state, LegacyVariantBlock.VARIANT, 2);
        }
        if (state.is(Blocks.MOSSY_COBBLESTONE)) {
            return replace(level, pos, Blocks.COAL_ORE.defaultBlockState(), false);
        }

        if (distancePercent <= WOOD_EFFECT_RANGE_PERCENT) {
            if (state.is(BlockTags.LOGS)) {
                return replaceIfPresent(level, pos, "waste_log", false);
            }
            if (state.is(Blocks.MUSHROOM_STEM)) {
                return replaceIfPresent(level, pos, "waste_log", false);
            }
            if (state.is(BlockTags.PLANKS)) {
                return replaceIfPresent(level, pos, "waste_planks", false);
            }
            if (state.is(BlockTags.LEAVES) || state.getBlock() instanceof LeavesBlock) {
                return replace(level, pos, Blocks.AIR.defaultBlockState(), false);
            }
            if (isLegacyWoodStructure(state) || isLegacyPlant(state)
                    || state.getBlock() instanceof MushroomBlock
                    || state.is(Blocks.SNOW) || state.is(Blocks.VINE)
                    || state.is(block("waste_leaves"))) {
                return replace(level, pos, Blocks.AIR.defaultBlockState(), false);
            }
        } else if (state.is(BlockTags.LEAVES) || state.getBlock() instanceof LeavesBlock) {
            return replaceIfPresent(level, pos, "waste_leaves", false);
        }

        if (state.is(Blocks.MYCELIUM)) {
            return replaceIfPresent(level, pos, "waste_mycelium", false);
        }
        if (convertGroundToWasteEarth && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT))) {
            return replaceIfPresent(level, pos, "waste_earth", true);
        }
        if (state.is(Blocks.SAND) && random.nextDouble() < 0.05D) {
            return replaceIfPresent(level, pos, "waste_trinitite", false);
        }
        if (state.is(Blocks.RED_SAND) && random.nextDouble() < 0.05D) {
            return replaceIfPresent(level, pos, "waste_trinitite_red", false);
        }
        if (state.is(Blocks.CLAY)) {
            return replace(level, pos, Blocks.TERRACOTTA.defaultBlockState(), false);
        }

        if (state.is(block("ore_nether_uranium"))) {
            return replaceIfPresent(level, pos,
                    random.nextInt(100) == 0 ? "ore_nether_schrabidium" : "ore_nether_uranium_scorched", false);
        }

        if (distancePercent <= 50.0D) {
            if (state.is(HbmBlocks.SELLAFIELD_BEDROCK.get())) {
                return convertSellafieldBedrock(level, pos, state, distancePercent, random);
            }
            if (state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)) {
                for (int band = 1; band <= 10; band++) {
                    if (falloutBandApplies(distancePercent, band, random) && random.nextDouble() < 0.5D) {
                        return replaceSellafieldWeighted(level, pos, random,
                                "ore_sellafield_diamond", 3, "ore_sellafield_emerald", 2,
                                falloutLevelForBand(band), true);
                    }
                }
            }
            if (state.is(block("ore_lignite")) || state.is(block("ore_deepslate_lignite"))) {
                for (int band = 1; band <= 10; band++) {
                    if (falloutBandApplies(distancePercent, band, random) && random.nextDouble() < 0.2D) {
                        return replaceSellafield(level, pos, "ore_sellafield_diamond", falloutLevelForBand(band), true);
                    }
                }
            }
            if (state.is(block("ore_beryllium")) || state.is(block("ore_deepslate_beryllium"))) {
                Conversion conversion = convertFirstEligibleBand(level, pos, distancePercent, random,
                        "ore_sellafield_emerald", 1, 10);
                if (conversion.applied()) {
                    return conversion;
                }
            }
            if (isUraniumOreForFallout(state)) {
                for (int band = 1; band <= 5; band++) {
                    if (falloutBandApplies(distancePercent, band, random)) {
                        return replaceSellafieldWeighted(level, pos, random,
                                "ore_sellafield_schrabidium", 1,
                                "ore_sellafield_uranium_scorched", 9,
                                falloutLevelForBand(band), true);
                    }
                }
            }
            if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
                Conversion conversion = convertFirstEligibleBand(level, pos, distancePercent, random,
                        "ore_sellafield_radgem", 1, 10);
                if (conversion.applied()) {
                    return conversion;
                }
            }
            if (state.is(Blocks.EMERALD_ORE) || state.is(Blocks.DEEPSLATE_EMERALD_ORE)) {
                Conversion conversion = convertFirstEligibleBand(level, pos, distancePercent, random,
                        "ore_sellafield_emerald", 1, 10);
                if (conversion.applied()) {
                    return conversion;
                }
            }
            if (isBedrockFalloutTarget(state)) {
                Conversion conversion = convertFirstEligibleBand(level, pos, distancePercent, random,
                        "sellafield_bedrock", 1, 10);
                if (conversion.applied()) {
                    return conversion;
                }
                if (pos.getY() == 0) {
                    return Conversion.NONE;
                }
            }
            if (state.is(Blocks.GRASS_BLOCK)) {
                Conversion conversion = convertFirstEligibleBand(level, pos, distancePercent, random,
                        "sellafield_slaked", 1, 9);
                return conversion;
            }
            if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.SAND) || state.is(BlockTags.DIRT)) {
                for (int band = 1; band <= 10; band++) {
                    if (!falloutBandApplies(distancePercent, band, random)) {
                        continue;
                    }
                    int falloutLevel = falloutLevelForBand(band);
                    int currentLevel = state.hasProperty(SellafieldSlakedBlock.FALLOUT_LEVEL)
                            ? state.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL) : -1;
                    if (state.is(HbmBlocks.SELLAFIELD_SLAKED.get()) && falloutLevel <= currentLevel) {
                        continue;
                    }
                    return replaceSellafield(level, pos, "sellafield_slaked", falloutLevel, true);
                }
            }
        }

        return Conversion.NONE;
    }

    private static boolean isLegacyWoodStructure(BlockState state) {
        return state.is(Blocks.CRAFTING_TABLE)
                || state.is(Blocks.CHEST)
                || state.is(Blocks.TRAPPED_CHEST)
                || state.is(Blocks.BOOKSHELF)
                || state.is(Blocks.JUKEBOX)
                || state.is(Blocks.NOTE_BLOCK)
                || state.is(Blocks.LADDER)
                || state.is(Blocks.BARREL)
                || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_BUTTONS)
                || state.is(BlockTags.WOODEN_PRESSURE_PLATES)
                || state.is(BlockTags.SIGNS)
                || state.is(BlockTags.CEILING_HANGING_SIGNS)
                || state.is(BlockTags.WALL_SIGNS);
    }

    private static boolean isLegacyPlant(BlockState state) {
        return state.getBlock() instanceof BushBlock
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS)
                || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.RED_MUSHROOM)
                || state.is(Blocks.BROWN_MUSHROOM);
    }

    private static boolean isUraniumOreForFallout(BlockState state) {
        return state.is(block("ore_uranium"))
                || state.is(block("ore_gneiss_uranium"))
                || state.is(block("ore_deepslate_uranium"));
    }

    private static boolean isBedrockFalloutTarget(BlockState state) {
        return state.is(Blocks.BEDROCK)
                || state.is(block("ore_bedrock_block"))
                || state.is(block("ore_bedrock_oil"));
    }

    private static int falloutLevelForBand(int band) {
        return 10 - band;
    }

    private static boolean falloutBandApplies(double distancePercent, int band, RandomSource random) {
        double maxDistance = band * 5.0D;
        if (distancePercent > maxDistance) {
            return false;
        }
        double falloffStart = maxDistance * 0.9D;
        if (distancePercent <= falloffStart) {
            return true;
        }
        double normalizedDistance = (distancePercent - falloffStart) / (maxDistance - falloffStart);
        double rejectionThreshold = Math.pow(normalizedDistance, 2.0D) * 3.0D;
        return Math.abs(random.nextGaussian()) >= rejectionThreshold;
    }

    private static Conversion convertFirstEligibleBand(ServerLevel level, BlockPos pos, double distancePercent,
                                                       RandomSource random, String target, int firstBand, int lastBand) {
        for (int band = firstBand; band <= lastBand; band++) {
            if (falloutBandApplies(distancePercent, band, random)) {
                return replaceSellafield(level, pos, target, falloutLevelForBand(band), true);
            }
        }
        return Conversion.NONE;
    }

    private static Conversion convertSellafieldBedrock(ServerLevel level, BlockPos pos, BlockState state,
                                                       double distancePercent, RandomSource random) {
        int currentLevel = state.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL);
        for (int band = 1; band <= 10; band++) {
            if (!falloutBandApplies(distancePercent, band, random)) {
                continue;
            }
            int falloutLevel = falloutLevelForBand(band);
            if (falloutLevel <= currentLevel) {
                continue;
            }
            return replaceSellafield(level, pos, "sellafield_bedrock", falloutLevel, true);
        }
        return Conversion.NONE;
    }

    private static Conversion setGlyphidVariant(ServerLevel level, BlockPos pos, BlockState state,
                                                 net.minecraft.world.level.block.state.properties.IntegerProperty property,
                                                 int variant) {
        if (!state.hasProperty(property)) {
            return Conversion.NONE;
        }
        level.setBlock(pos, state.setValue(property, variant), Block.UPDATE_ALL);
        return Conversion.APPLIED;
    }

    private static Conversion replaceSellafieldWeighted(ServerLevel level, BlockPos pos, RandomSource random,
                                                         String first, int firstWeight, String second, int secondWeight,
                                                         int falloutLevel, boolean restrictDepth) {
        String selected = random.nextInt(firstWeight + secondWeight) < firstWeight ? first : second;
        return replaceSellafield(level, pos, selected, falloutLevel, restrictDepth);
    }

    private static Conversion replaceSellafield(ServerLevel level, BlockPos pos, String id,
                                                 int falloutLevel, boolean restrictDepth) {
        Block target = block(id);
        if (target == Blocks.AIR || !target.defaultBlockState().hasProperty(SellafieldSlakedBlock.FALLOUT_LEVEL)) {
            return Conversion.NONE;
        }
        BlockState current = level.getBlockState(pos);
        if (current.is(target) && current.hasProperty(SellafieldSlakedBlock.FALLOUT_LEVEL)
                && current.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL) >= falloutLevel) {
            return Conversion.NONE;
        }
        BlockState state = target.defaultBlockState().setValue(SellafieldSlakedBlock.FALLOUT_LEVEL, falloutLevel);
        return replace(level, pos, state, restrictDepth);
    }

    private static Conversion replaceIfPresent(ServerLevel level, BlockPos pos, String id, boolean restrictDepth) {
        Block target = block(id);
        return target == Blocks.AIR ? Conversion.NONE
                : replace(level, pos, target.defaultBlockState(), restrictDepth);
    }

    private static Conversion replace(ServerLevel level, BlockPos pos, BlockState target, boolean restrictDepth) {
        level.setBlock(pos, target, Block.UPDATE_CLIENTS);
        return Conversion.applied(restrictDepth);
    }

    private record Conversion(boolean applied, boolean restrictsDepth) {
        private static final Conversion NONE = new Conversion(false, false);
        private static final Conversion APPLIED = new Conversion(true, false);

        private static Conversion applied(boolean restrictsDepth) {
            return restrictsDepth ? new Conversion(true, true) : APPLIED;
        }
    }

    /**
     * EntityFalloutRain turned ordinary unsupported terrain inside the inner
     * 65% of the footprint into non-dropping falling blocks.  Keep the same
     * hardness and dummy exclusions; using a generic block break here would
     * change both the aftermath shape and its item-drop behaviour.
     */
    private static void makeUnsupportedTerrainFall(ServerLevel level, BlockPos pos, BlockState sourceState,
                                                    double distancePercent, int depth) {
        if (pos.getY() <= level.getMinBuildHeight() || distancePercent >= WOOD_EFFECT_RANGE_PERCENT) {
            return;
        }
        float hardness = sourceState.getDestroySpeed(level, pos);
        if (sourceState.isAir() || hardness < 0.0F
                || hardness > Blocks.STONE_BRICKS.getExplosionResistance()
                || sourceState.getBlock() instanceof MachineDummyBlock
                || !level.getBlockState(pos.below()).isAir()) {
            return;
        }
        for (int offset = 0; offset <= depth; offset++) {
            BlockPos fallingPos = pos.above(offset);
            BlockState fallingState = level.getBlockState(fallingPos);
            float fallingHardness = fallingState.getDestroySpeed(level, fallingPos);
            if (fallingState.isAir() || fallingHardness < 0.0F
                    || fallingHardness > Blocks.STONE_BRICKS.getExplosionResistance()
                    || fallingState.getBlock() instanceof MachineDummyBlock) {
                continue;
            }
            FallingBlockEntity falling = FallingBlockEntity.fall(level, fallingPos, fallingState);
            falling.dropItem = false;
        }
    }

    private static boolean transmuteUranium(ServerLevel level, BlockPos pos, RandomSource random,
                                            String schrabidiumOre, String scorchedUraniumOre) {
        int chance = Math.max(1, HbmConfig.schrabOreChance());
        return weightedSet(level, pos, random, schrabidiumOre, 1, scorchedUraniumOre, chance - 1);
    }

    private static boolean weightedSet(ServerLevel level, BlockPos pos, RandomSource random, String first, int firstWeight, String second, int secondWeight) {
        return weightedSet(level, pos, random, first, firstWeight, second, secondWeight, null, 0);
    }

    private static boolean weightedSet(ServerLevel level, BlockPos pos, RandomSource random, String first, int firstWeight, String second, int secondWeight, String third, int thirdWeight) {
        int total = firstWeight + secondWeight + Math.max(0, thirdWeight);
        int value = random.nextInt(total);
        if (value < firstWeight) {
            return setIfPresent(level, pos, first);
        }
        if (value < firstWeight + secondWeight) {
            return setIfPresent(level, pos, second);
        }
        return third != null && setIfPresent(level, pos, third);
    }

    private static boolean canReceiveFallout(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getFluidState().isEmpty() || !(state.isAir() || state.canBeReplaced())) {
            return false;
        }
        Block fallout = block("fallout");
        return fallout != Blocks.AIR && fallout.defaultBlockState().canSurvive(level, pos);
    }

    private static boolean setIfPresent(ServerLevel level, BlockPos pos, String id) {
        Block block = block(id);
        if (block == Blocks.AIR) {
            return false;
        }
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ReinhardtsHBM.id(id));
    }

    private static long pack(int x, int z) {
        return (x & 0xffffffffL) | ((long) z << 32);
    }

    private static int unpackX(long packed) {
        return (int) (packed & 0xffffffffL);
    }

    private static int unpackZ(long packed) {
        return (int) (packed >> 32);
    }

    private static int rbmkFalloutRange() {
        try {
            return Math.max(0, Math.min(1024, HbmConfig.RBMK_FALLOUT_RANGE.get()));
        } catch (IllegalStateException ignored) {
            return 100;
        }
    }

    private static int rbmkFalloutDelay() {
        try {
            return Math.max(0, Math.min(200, HbmConfig.RBMK_FALLOUT_DELAY.get()));
        } catch (IllegalStateException ignored) {
            return DEFAULT_TICK_DELAY;
        }
    }

    private static int nukeFalloutDelay() {
        try {
            return Math.max(0, Math.min(200, HbmConfig.NUKE_FALLOUT_DELAY.get()));
        } catch (IllegalStateException ignored) {
            return DEFAULT_TICK_DELAY;
        }
    }

    private static NuclearFalloutTerrainEffects load(CompoundTag tag, HolderLookup.Provider registries) {
        NuclearFalloutTerrainEffects data = new NuclearFalloutTerrainEffects();
        ListTag list = tag.getList("tasks", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            FalloutTask task = FalloutTask.load(list.getCompound(index));
            if (task != null) {
                data.tasks.addLast(task);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (FalloutTask task : tasks) {
            list.add(task.save());
        }
        tag.put("tasks", list);
        return tag;
    }

    private static final class FalloutTask {
        private final BlockPos center;
        private final int scale;
        private final int configuredTickDelay;
        private final boolean convertGroundToWasteEarth;
        private final boolean transmuteBuriedUranium;
        private final Deque<Long> innerChunks;
        private final Deque<Long> outerChunks;
        private final Deque<Long> buriedUraniumChunks;
        private int tickDelay;
        private int startDelay;

        private FalloutTask(BlockPos center, int scale, int configuredTickDelay, int startDelay,
                            boolean convertGroundToWasteEarth, boolean transmuteBuriedUranium,
                            Deque<Long> innerChunks, Deque<Long> outerChunks,
                            Deque<Long> buriedUraniumChunks) {
            this.center = center;
            this.scale = scale;
            this.configuredTickDelay = configuredTickDelay;
            this.tickDelay = configuredTickDelay;
            this.startDelay = startDelay;
            this.convertGroundToWasteEarth = convertGroundToWasteEarth;
            this.transmuteBuriedUranium = transmuteBuriedUranium;
            this.innerChunks = innerChunks;
            this.outerChunks = outerChunks;
            this.buriedUraniumChunks = buriedUraniumChunks;
        }

        static FalloutTask create(BlockPos center, int scale, int tickDelay, boolean convertGroundToWasteEarth,
                                  boolean transmuteBuriedUranium) {
            return createDeferred(center, scale, tickDelay, 0, convertGroundToWasteEarth, transmuteBuriedUranium);
        }

        static FalloutTask createDeferred(BlockPos center, int scale, int tickDelay, int startDelay,
                                          boolean convertGroundToWasteEarth, boolean transmuteBuriedUranium) {
            List<Long> inner = new ArrayList<>();
            List<Long> outer = new ArrayList<>();
            gatherChunks(center, scale, inner, outer);
            Deque<Long> buriedUraniumChunks = transmuteBuriedUranium
                    ? gatherBuriedUraniumChunks(center, scale) : new ArrayDeque<>();
            return new FalloutTask(center.immutable(), scale, tickDelay, startDelay, convertGroundToWasteEarth,
                    transmuteBuriedUranium, new ArrayDeque<>(inner), new ArrayDeque<>(outer), buriedUraniumChunks);
        }

        boolean tick(ServerLevel level) {
            if (startDelay-- > 0) {
                return false;
            }
            if (tickDelay-- > 0) {
                return false;
            }
            // EntityFalloutRain decremented the delay at the end of the same
            // tick in which it reset it. Compensate here so a configured
            // delay of four means one batch every four ticks, not every five.
            tickDelay = Math.max(0, configuredTickDelay - 1);
            int processed = 0;
            while (processed < MAX_CHUNKS_PER_BATCH) {
                if (!buriedUraniumChunks.isEmpty()) {
                    processBuriedUraniumChunk(level, this, buriedUraniumChunks.removeFirst());
                    processed++;
                    continue;
                }
                if (!innerChunks.isEmpty()) {
                    processChunk(level, this, innerChunks.removeFirst(), false);
                    processed++;
                    continue;
                }
                if (!outerChunks.isEmpty()) {
                    processChunk(level, this, outerChunks.removeFirst(), true);
                    processed++;
                    continue;
                }
                return true;
            }
            return false;
        }

        private static void gatherChunks(BlockPos center, int scale, List<Long> inner, List<Long> outer) {
            Set<Long> innerSet = new LinkedHashSet<>();
            Set<Long> outerSet = new LinkedHashSet<>();
            int adjustedMaxAngle = Math.max(1, 20 * scale / 32);
            for (int angle = 0; angle <= adjustedMaxAngle; angle++) {
                double radians = angle * Math.PI / 180.0D / (adjustedMaxAngle / 360.0D);
                int x = (int) Math.floor(center.getX() + Math.cos(radians) * scale) >> 4;
                int z = (int) Math.floor(center.getZ() + Math.sin(radians) * scale) >> 4;
                outerSet.add(pack(x, z));
            }
            for (int distance = 0; distance <= scale; distance += 8) {
                for (int angle = 0; angle <= adjustedMaxAngle; angle++) {
                    double radians = angle * Math.PI / 180.0D / (adjustedMaxAngle / 360.0D);
                    int x = (int) Math.floor(center.getX() + Math.cos(radians) * distance) >> 4;
                    int z = (int) Math.floor(center.getZ() + Math.sin(radians) * distance) >> 4;
                    long key = pack(x, z);
                    if (!outerSet.contains(key)) {
                        innerSet.add(key);
                    }
                }
            }
            inner.addAll(innerSet);
            outer.addAll(outerSet);
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("center", center.asLong());
            tag.putInt("scale", scale);
            tag.putInt("configuredTickDelay", configuredTickDelay);
            tag.putInt("tickDelay", tickDelay);
            tag.putInt("startDelay", startDelay);
            tag.putBoolean("convertGroundToWasteEarth", convertGroundToWasteEarth);
            tag.putBoolean("transmuteBuriedUranium", transmuteBuriedUranium);
            tag.putLongArray("innerChunks", toLongArray(innerChunks));
            tag.putLongArray("outerChunks", toLongArray(outerChunks));
            tag.putLongArray("buriedUraniumChunks", toLongArray(buriedUraniumChunks));
            return tag;
        }

        private static FalloutTask load(CompoundTag tag) {
            int scale = tag.getInt("scale");
            if (scale <= 0) {
                return null;
            }
            int configuredTickDelay = Math.max(0, tag.getInt("configuredTickDelay"));
            FalloutTask task = new FalloutTask(
                    BlockPos.of(tag.getLong("center")),
                    scale,
                    configuredTickDelay,
                    Math.max(0, tag.getInt("startDelay")),
                    !tag.contains("convertGroundToWasteEarth") || tag.getBoolean("convertGroundToWasteEarth"),
                    tag.getBoolean("transmuteBuriedUranium"),
                    fromLongArray(tag.getLongArray("innerChunks")),
                    fromLongArray(tag.getLongArray("outerChunks")),
                    fromLongArray(tag.getLongArray("buriedUraniumChunks")));
            task.tickDelay = Math.max(0, tag.getInt("tickDelay"));
            return task;
        }

        private static long[] toLongArray(Deque<Long> source) {
            long[] result = new long[source.size()];
            int index = 0;
            for (long value : source) {
                result[index++] = value;
            }
            return result;
        }

        private static Deque<Long> fromLongArray(long[] source) {
            Deque<Long> result = new ArrayDeque<>(source.length);
            for (long value : source) {
                result.addLast(value);
            }
            return result;
        }
    }
}

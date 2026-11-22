package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.block.CelestialOreBlock;
import com.reinhardt.hbm.block.LegacyVariantBlock;
import com.reinhardt.hbm.block.VolcanoCoreBlock;
import com.reinhardt.hbm.blockentity.LegacyDisplayStandBlockEntity;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;
import com.reinhardt.hbm.worldgen.LanternBehemothFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Random;
import java.util.function.Predicate;

/**
 * Literal decoration-stage port of the space-travel branch's
 * {@code WorldGeneratorCelestial} and its per-body {@code WorldGenerator*}
 * classes.
 *
 * <p>The old generators were Forge world generators, not biome decorators.
 * Consequently their order, their Java {@link Random} stream and even their
 * old mistakes are observable world-generation behaviour.  Keeping the code
 * here rather than translating it into loose placed-feature JSON prevents
 * different biome tags, salts or feature ordering from silently changing a
 * planet's resource distribution.</p>
 */
final class LegacyCelestialPopulation {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static volatile ConglomerateNoise cachedConglomerateNoise;

    private LegacyCelestialPopulation() {
    }

    static void decorate(WorldGenLevel level, ChunkAccess chunk, CelestialTerrainProfile profile,
                         CelestialBiomeSource biomeSource) {
        if (profile.isOrbit()) {
            // The old orbital chunk provider intentionally contained no
            // decoration pass.  It is populated by station structures only.
            return;
        }

        ChunkPos chunkPos = chunk.getPos();
        int chunkX = chunkPos.getMinBlockX();
        int chunkZ = chunkPos.getMinBlockZ();
        Random random = legacyPopulationRandom(level.getSeed(), chunkPos.x, chunkPos.z);
        BlockState host = profile.stone();
        Predicate<BlockState> isHost = state -> state.is(host.getBlock());
        CelestialOreBlock.HostRock hostRock = CelestialOreBlock.HostRock.fromProfile(profile.serializedName());

        // Registration order in the 1.7 branch was WorldGeneratorCelestial
        // first, followed by the body-specific generator.  Keep this call
        // order because all entries shared the same Forge decoration Random.
        generateShared(level, random, chunkX, chunkZ, host, isHost, hostRock);
        // WorldGeneratorCelestial.generateBedrockOres runs after the shared
        // ore/keyhole pass and before every body's own WorldGenerator.
        CelestialBedrockOreDeposits.generate(level, random, chunkX, chunkZ, profile, host);
        generateBody(level, random, chunkX, chunkZ, profile, host, isHost, hostRock, biomeSource);
        generateConglomerateLayer(level, chunkX, chunkZ, profile, isHost);
    }

    private static Random legacyPopulationRandom(long worldSeed, int chunkX, int chunkZ) {
        // ChunkProviderServer.populate's 1.7.10 world-generator seed setup.
        // java.util.Random is deliberate: LegacyRandomSource and xoroshiro
        // are not substitutes for its exact nextLong/nextInt sequence.
        Random random = new Random(worldSeed);
        long xMultiplier = random.nextLong() / 2L * 2L + 1L;
        long zMultiplier = random.nextLong() / 2L * 2L + 1L;
        random.setSeed((long) chunkX * xMultiplier + (long) chunkZ * zMultiplier ^ worldSeed);
        return random;
    }

    private static void generateShared(WorldGenLevel level, Random random, int x, int z, BlockState host,
                                       Predicate<BlockState> isHost, CelestialOreBlock.HostRock hostRock) {
        // WorldGeneratorCelestial.generateVanillaOres: the two providers that
        // retain vanilla stone (Ike and Laythe) obtained these from the old
        // biome decorator, while every non-stone body used this fallback.
        if (!host.is(Blocks.STONE)) {
            ore(level, random, x, z, 20, 8, 0, 64, celestial(HbmBlocks.ORE_IRON.get(), hostRock), isHost);
            ore(level, random, x, z, 2, 8, 0, 32, celestial(HbmBlocks.ORE_GOLD.get(), hostRock), isHost);
            ore(level, random, x, z, 8, 7, 0, 16, celestial(HbmBlocks.ORE_REDSTONE.get(), hostRock), isHost);
            ore(level, random, x, z, 1, 7, 0, 16, celestial(HbmBlocks.ORE_DIAMOND.get(), hostRock), isHost);
        }

        // WorldConfig.alexandriteSpawn defaults to 100.  This roll must stay
        // before the depth deposits: all later legacy generators consume the
        // same Random instance.
        if (random.nextInt(100) == 0) {
            ore(level, random, x, z, 1, 3, 10, 5, HbmBlocks.ORE_ALEXANDRITE.get().defaultBlockState(), isHost);
        }

        // DepthDeposit.generateCondition(...), in its original invocation
        // order. Its target remains the selected celestial stone (or bedrock);
        // the removed legacy filler block is represented by vanilla deepslate.
        depthDeposit(level, random, x, z, 5, 0.6D, 24, HbmBlocks.CLUSTER_DEPTH_IRON.get().defaultBlockState(), isHost);
        depthDeposit(level, random, x, z, 5, 0.6D, 32, HbmBlocks.CLUSTER_DEPTH_TITANIUM.get().defaultBlockState(), isHost);
        depthDeposit(level, random, x, z, 5, 0.6D, 32, HbmBlocks.CLUSTER_DEPTH_TUNGSTEN.get().defaultBlockState(), isHost);
        depthDeposit(level, random, x, z, 5, 0.8D, 16, HbmBlocks.ORE_DEPTH_CINNEBAR.get().defaultBlockState(), isHost);
        depthDeposit(level, random, x, z, 5, 0.8D, 16, HbmBlocks.ORE_DEPTH_ZIRCONIUM.get().defaultBlockState(), isHost);
        depthDeposit(level, random, x, z, 5, 0.8D, 16, HbmBlocks.ORE_DEPTH_BORAX.get().defaultBlockState(), isHost);

        // 1.7.10 WorldConfig defaults. These values are intentionally kept
        // beside the literal calls until the corresponding worldgen config
        // family is migrated; substituting overworld placed-feature counts
        // would change the space branch's economy.
        ore(level, random, x, z, 7, 5, 5, 20, celestial(HbmBlocks.ORE_URANIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 7, 5, 5, 25, celestial(HbmBlocks.ORE_THORIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 8, 6, 5, 30, celestial(HbmBlocks.ORE_TITANIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 5, 8, 5, 30, celestial(HbmBlocks.ORE_SULFUR.get(), hostRock), isHost);
        ore(level, random, x, z, 7, 6, 5, 40, celestial(HbmBlocks.ORE_ALUMINIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 12, 6, 5, 45, celestial(HbmBlocks.ORE_COPPER.get(), hostRock), isHost);
        ore(level, random, x, z, 12, 6, 5, 10, celestial(HbmBlocks.ORE_NICKEL.get(), hostRock), isHost);
        ore(level, random, x, z, 8, 6, 5, 32, celestial(HbmBlocks.ORE_ZINC.get(), hostRock), isHost);
        ore(level, random, x, z, 6, 4, 5, 45, celestial(HbmBlocks.ORE_FLUORITE.get(), hostRock), isHost);
        ore(level, random, x, z, 6, 6, 5, 30, celestial(HbmBlocks.ORE_NITER.get(), hostRock), isHost);
        ore(level, random, x, z, 10, 8, 5, 30, celestial(HbmBlocks.ORE_TUNGSTEN.get(), hostRock), isHost);
        ore(level, random, x, z, 6, 9, 5, 30, celestial(HbmBlocks.ORE_LEAD.get(), hostRock), isHost);
        ore(level, random, x, z, 6, 4, 5, 30, celestial(HbmBlocks.ORE_BERYLLIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 6, 5, 5, 20, celestial(HbmBlocks.ORE_RARE.get(), hostRock), isHost);
        ore(level, random, x, z, 1, 4, 8, 16, celestial(HbmBlocks.ORE_CINNABAR.get(), hostRock), isHost);
        ore(level, random, x, z, 2, 4, 4, 8, celestial(HbmBlocks.ORE_COBALT.get(), hostRock), isHost);

        ore(level, random, x, z, 6, 15, 15, 45, celestial(HbmBlocks.CLUSTER_IRON.get(), hostRock), isHost);
        ore(level, random, x, z, 8, 15, 15, 30, celestial(HbmBlocks.CLUSTER_TITANIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 7, 15, 15, 35, celestial(HbmBlocks.CLUSTER_ALUMINIUM.get(), hostRock), isHost);
        ore(level, random, x, z, 12, 15, 15, 20, celestial(HbmBlocks.CLUSTER_COPPER.get(), hostRock), isHost);
        ore(level, random, x, z, 12, 25, 25, 30, HbmBlocks.STONE_RESOURCE_CALCIUM.get().defaultBlockState(), isHost);

        // The source intentionally used an unconfigurable 1/4 keyhole roll.
        if (random.nextInt(4) == 0) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x + random.nextInt(16) + 8,
                    6 + random.nextInt(13), z + random.nextInt(16) + 8);
            if (level.getBlockState(pos).is(host.getBlock())) {
                level.setBlock(pos, HbmBlocks.STONE_KEYHOLE.get().defaultBlockState(), SET_FLAGS);
            }
        }

    }

    /**
     * The source branch registered three independent OreLayer3D deposits for
     * conglomerate resource stone: Mun, Ike, and Minmus. Keep its old noise
     * seeds, fixed Y band, chunk offset, and cacheX/ox sampling quirk.
     */
    private static void generateConglomerateLayer(WorldGenLevel level, int chunkX, int chunkZ,
                                                   CelestialTerrainProfile profile,
                                                   Predicate<BlockState> isHost) {
        int enabledGlobalLayers = (HbmConfig.ENABLE_HEMATITE_DEPOSITS.get() ? 1 : 0)
                + (HbmConfig.ENABLE_BAUXITE_DEPOSITS.get() ? 1 : 0)
                + (HbmConfig.ENABLE_MALACHITE_DEPOSITS.get() ? 1 : 0);
        int layerId = switch (profile) {
            case MUN -> enabledGlobalLayers;
            case IKE -> enabledGlobalLayers + 1;
            case MINMUS -> enabledGlobalLayers + 4;
            default -> -1;
        };
        if (layerId < 0) {
            return;
        }

        ConglomerateNoise noise = conglomerateNoise(level.getSeed(), layerId);
        double[][] cacheX = new double[16][65];
        for (int offset = 0; offset < 16; offset++) {
            for (int y = 64; y > 5; y--) {
                cacheX[offset][y] = noise.x().noise(y * 0.25D, (chunkZ + 8 + offset) * 0.04D);
            }
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int offsetX = 0; offsetX < 16; offsetX++) {
            int x = chunkX + 8 + offsetX;
            for (int offsetZ = 0; offsetZ < 16; offsetZ++) {
                int z = chunkZ + 8 + offsetZ;
                double ny = noise.y().noise(x * 0.04D, z * 0.04D);
                for (int y = 64; y > 5; y--) {
                    double nx = cacheX[offsetZ][y];
                    // The 1.7.10 OreLayer3D accidentally sampled cacheX here,
                    // rather than cacheZ; preserving it keeps the legacy layer.
                    double nz = cacheX[offsetX][y];
                    if (nx * ny * nz <= 220.0D) {
                        continue;
                    }

                    pos.set(x, y, z);
                    if (y >= level.getMinBuildHeight() && y < level.getMaxBuildHeight()
                            && isHost.test(level.getBlockState(pos))) {
                        level.setBlock(pos, HbmBlocks.STONE_RESOURCE_CONGLOMERATE.get().defaultBlockState(), SET_FLAGS);
                    }
                }
            }
        }
    }

    private static ConglomerateNoise conglomerateNoise(long worldSeed, int layerId) {
        ConglomerateNoise current = cachedConglomerateNoise;
        if (current != null && current.worldSeed() == worldSeed && current.layerId() == layerId) {
            return current;
        }

        synchronized (LegacyCelestialPopulation.class) {
            current = cachedConglomerateNoise;
            if (current == null || current.worldSeed() != worldSeed || current.layerId() != layerId) {
                current = new ConglomerateNoise(worldSeed, layerId,
                        new LegacyNoiseGeneratorPerlin(new Random(worldSeed + 101L + layerId), 4),
                        new LegacyNoiseGeneratorPerlin(new Random(worldSeed + 102L + layerId), 4));
                cachedConglomerateNoise = current;
            }
            return current;
        }
    }

    private record ConglomerateNoise(long worldSeed, int layerId,
                                     LegacyNoiseGeneratorPerlin x, LegacyNoiseGeneratorPerlin y) {
    }

    private static void generateBody(WorldGenLevel level, Random random, int x, int z,
                                     CelestialTerrainProfile profile, BlockState host,
                                     Predicate<BlockState> isHost, CelestialOreBlock.HostRock hostRock,
                                     CelestialBiomeSource biomeSource) {
        switch (profile) {
            case MUN -> {
                ore(level, random, x, z, 6, 6, 4, 8, celestial(HbmBlocks.ORE_LITHIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 7, 6, 5, 40, celestial(HbmBlocks.ORE_ALUMINIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 6, 4, 5, 45, celestial(HbmBlocks.ORE_FLUORITE.get(), hostRock), isHost);
                ore(level, random, x, z, 10, 13, 5, 64, celestial(HbmBlocks.ORE_QUARTZ.get(), hostRock), isHost);
                ore(level, random, x, z, 1, 12, 8, 32, celestial(HbmBlocks.ORE_SHALE.get(), hostRock), isHost);
            }
            case DUNA -> {
                ore(level, random, x, z, 9, 8, 32, 64, celestial(HbmBlocks.ORE_IRON.get(), hostRock), isHost);
                ore(level, random, x, z, 8, 9, 4, 27, celestial(HbmBlocks.ORE_ZINC.get(), hostRock), isHost);
                basaltOres(level, random, x, z, 16, new int[]{12, 8, 8, 2, 6}, new int[]{6, 8, 9, 4, 10},
                        new int[]{0, 0, 0, 0, 0}, new int[]{0, 0, 0, 0, 0});
                generateDunaLantern(level, random, x, z);
            }
            case IKE -> {
                ore(level, random, x, z, 2, 8, 3, 22, celestial(HbmBlocks.ORE_ASBESTOS.get(), hostRock), isHost);
                ore(level, random, x, z, 12, 9, 4, 27, celestial(HbmBlocks.ORE_COPPER.get(), hostRock), isHost);
                ore(level, random, x, z, 9, 8, 1, 33, celestial(HbmBlocks.ORE_IRON.get(), hostRock), isHost);
                ore(level, random, x, z, 6, 6, 4, 8, celestial(HbmBlocks.ORE_LITHIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 2, 4, 15, 40, celestial(HbmBlocks.ORE_COLTAN.get(), hostRock), isHost);
                populateIkePedestals(level, x, z);
                ore(level, random, x, z, 4, 10, 12, 32, celestial(HbmBlocks.ORE_MINERAL.get(), hostRock), isHost);
                generateIkeAncientTomb(level, random, x, z);
            }
            case EVE -> {
                ore(level, random, x, z, 12, 8, 1, 33, celestial(HbmBlocks.ORE_NIOBIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 8, 4, 5, 48, celestial(HbmBlocks.ORE_IODINE.get(), hostRock), isHost);
                ore(level, random, x, z, 1, 4, 1, 16, celestial(HbmBlocks.ORE_SCHRABIDIUM.get(), hostRock), isHost);
                generateEveFeatures(level, random, x, z, biomeSource);
            }
            case DRES -> {
                ore(level, random, x, z, 2, 4, 3, 22, celestial(HbmBlocks.ORE_COBALT.get(), hostRock), isHost);
                // Source typo preserved: WorldGeneratorDres used ORE_IRON for
                // its copperSpawn entry, so Dres intentionally receives iron.
                ore(level, random, x, z, 12, 9, 4, 27, celestial(HbmBlocks.ORE_IRON.get(), hostRock), isHost);
                ore(level, random, x, z, 12, 8, 1, 33, celestial(HbmBlocks.ORE_NIOBIUM.get(), hostRock), isHost);
                // GeneralConfig's old default for coltanRate is 2.
                ore(level, random, x, z, 2, 4, 15, 40, celestial(HbmBlocks.ORE_COLTAN.get(), hostRock), isHost);
                ore(level, random, x, z, 1, 6, 4, 64, celestial(HbmBlocks.ORE_LANTHANIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 1, 12, 8, 32, celestial(HbmBlocks.ORE_SHALE.get(), hostRock), isHost);
            }
            case MOHO -> {
                ore(level, random, x, z, 4, 10, 12, 32, celestial(HbmBlocks.ORE_MINERAL.get(), hostRock), isHost);
                ore(level, random, x, z, 14, 12, 5, 30, celestial(HbmBlocks.ORE_GLOWSTONE.get(), hostRock), isHost);
                ore(level, random, x, z, 24, 6, 8, 64, celestial(HbmBlocks.ORE_FIRE.get(), hostRock), isHost);
                ore(level, random, x, z, 8, 4, 0, 24, celestial(HbmBlocks.ORE_AUSTRALIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 1, 12, 8, 32, celestial(HbmBlocks.ORE_SHALE.get(), hostRock), isHost);
                ore(level, random, x, z, 10, 32, 0, 128, HbmBlocks.BASALT.get().defaultBlockState(), isHost);
                basaltOres(level, random, x, z, 0, new int[]{16, 12, 8, 2, 8}, new int[]{6, 8, 9, 4, 10},
                        new int[]{16, 8, 8, 0, 16}, new int[]{64, 32, 48, 24, 64});
                generateMohoSurfaceEffects(level, random, x, z);
            }
            case MINMUS -> {
                ore(level, random, x, z, 12, 8, 1, 43, celestial(HbmBlocks.ORE_NICKEL.get(), hostRock), isHost);
                ore(level, random, x, z, 8, 12, 4, 27, celestial(HbmBlocks.ORE_TITANIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 1, 16, 6, 40, HbmBlocks.STONE_RESOURCE_MALACHITE.get().defaultBlockState(), isHost);
                ore(level, random, x, z, 36, 12, 8, 56, celestial(HbmBlocks.ORE_COPPER.get(), hostRock), isHost);
            }
            case LAYTHE -> {
                ore(level, random, x, z, 2, 4, 16, 16, celestial(HbmBlocks.ORE_ASBESTOS.get(), hostRock), isHost);
                ore(level, random, x, z, 6, 4, 5, 30, celestial(HbmBlocks.ORE_BERYLLIUM.get(), hostRock), isHost);
                ore(level, random, x, z, 6, 5, 5, 20, celestial(HbmBlocks.ORE_RARE.get(), hostRock), isHost);
            }
            case TEKTO -> {
                ore(level, random, x, z, 4, 6, 4, 8, celestial(HbmBlocks.ORE_COBALT.get(), hostRock), isHost);
                refreshTektoGeysers(level, x, z);
                generateTektoTrees(level, random, x, z, biomeSource);
            }
            case THATMO, ORBIT -> {
                // Their legacy body generators have no ore calls.
            }
        }
    }

    /** Direct pedestal assignment from {@code WorldGeneratorIke}. */
    private static void populateIkePedestals(WorldGenLevel level, int chunkX, int chunkZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int y = 0; y < 256; y++) {
                    pos.set(chunkX + localX, y, chunkZ + localZ);
                    if (level.getBlockState(pos).is(HbmBlocks.PEDESTAL.get())
                            && level.getBlockEntity(pos) instanceof LegacyDisplayStandBlockEntity pedestal) {
                        pedestal.setDisplayedItem(new ItemStack(HbmItems.DIVINE_SHARD.get()));
                    }
                }
            }
        }
    }

    /**
     * Source order for Ike's old AncientTomb: it consumes the same body
     * generator Random only after the mineral vein table has completed.
     */
    private static void generateIkeAncientTomb(WorldGenLevel level, Random random, int chunkX, int chunkZ) {
        int chance = HbmConfig.ANCIENT_TOMB_SPAWN_CHANCE.get();
        if (chance <= 0 || random.nextInt(chance) != 0) {
            return;
        }
        LegacyIkeAncientTomb.generate(level, random,
                chunkX + random.nextInt(16), chunkZ + random.nextInt(16));
    }

    /** Exact one-in-1234 Duna lantern roll from {@code WorldGeneratorDuna}. */
    private static void generateDunaLantern(WorldGenLevel level, Random random, int chunkX, int chunkZ) {
        if (random.nextInt(1234) != 0) {
            return;
        }
        int x = chunkX + random.nextInt(16);
        int z = chunkZ + random.nextInt(16);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        BlockPos core = new BlockPos(x, y, z);
        BlockPos support = core.below();
        if (!level.getBlockState(support).isFaceSturdy(level, support, net.minecraft.core.Direction.UP)
                || !level.getBlockState(core).canBeReplaced()) {
            return;
        }
        // random.nextInt(2) has the same source-era bit consumption as the
        // original booklet roll; do not use a new random source here.
        LanternBehemothFeature.placeBroken(level, core, random.nextInt(2) == 0);
    }

    /**
     * {@code WorldGeneratorTekto}'s post-mapgen scan. Replacing the same
     * emitter state is intentional: in 1.7 it forced the just-generated
     * chlorine geyser to initialise and issue its block update.
     */
    private static void refreshTektoGeysers(WorldGenLevel level, int chunkX, int chunkZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int y = 32; y < 128; y++) {
                    pos.set(chunkX + localX + 8, y, chunkZ + localZ + 8);
                    if (level.getBlockState(pos).is(HbmBlocks.GEYSIR_CHLORINE.get())) {
                        level.setBlock(pos, HbmBlocks.GEYSIR_CHLORINE.get().defaultBlockState(), SET_FLAGS);
                    }
                }
            }
        }
    }

    /** Source-order port of Eve's seismic spike and electric volcano pass. */
    private static void generateEveFeatures(WorldGenLevel level, Random random, int chunkX, int chunkZ,
                                            CelestialBiomeSource biomeSource) {
        int x = chunkX + random.nextInt(16) + 8;
        int z = chunkZ + random.nextInt(16) + 8;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        if (biomeSource.legacyDetailBiomeIndex(x, z) == 3) {
            generateEveSpike(level, random, x, y, z);
        }
        if (random.nextInt(100) == 0) {
            generateElectricVolcano(level, random, x, y, z);
        }
    }

    /** Literal {@code WorldGenEveSpike}, retaining its asymmetrical root pass. */
    private static boolean generateEveSpike(WorldGenLevel level, Random random, int x, int y, int z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        while (y > 2 && level.getBlockState(pos.set(x, y, z)).isAir()) {
            y--;
        }
        if (!level.getBlockState(pos.set(x, y, z)).is(HbmBlocks.EVE_SILT.get())) {
            return false;
        }
        y += random.nextInt(4);
        int height = random.nextInt(4) + 10;
        int radius = height / 4 + random.nextInt(2);
        if (radius > 1 && random.nextInt(2) == 0) {
            y += 10 + random.nextInt(30);
        }

        for (int vertical = 0; vertical < height; vertical++) {
            float scale = (1F - (float) vertical / height) * radius;
            int ceiling = Mth.ceil(scale);
            for (int dx = -ceiling; dx <= ceiling; dx++) {
                float edgeX = Math.abs(dx) - .25F;
                for (int dz = -ceiling; dz <= ceiling; dz++) {
                    float edgeZ = Math.abs(dz) - .25F;
                    if (!((dx == 0 && dz == 0 || edgeX * edgeX + edgeZ * edgeZ <= scale * scale)
                            && (dx != -ceiling && dx != ceiling && dz != -ceiling && dz != ceiling
                            || random.nextFloat() <= .75F))) {
                        continue;
                    }
                    setEveSpikeIfReplaceable(level, pos, x + dx, y + vertical, z + dz);
                    if (vertical != 0 && ceiling > 1) {
                        setEveSpikeIfReplaceable(level, pos, x + dx, y - vertical, z + dz);
                    }
                }
            }
        }

        int rootRadius = Math.max(0, Math.min(1, radius - 1));
        for (int dx = -rootRadius; dx <= rootRadius; dx++) {
            for (int dz = -rootRadius; dz <= rootRadius; dz++) {
                int rootY = y - 1;
                int countdown = Math.abs(dx) == 1 && Math.abs(dz) == 1 ? random.nextInt(5) : 50;
                while (rootY > 50) {
                    if (!isEveReplaceable(level.getBlockState(pos.set(x + dx, rootY, z + dz)))) {
                        break;
                    }
                    level.setBlock(pos, HbmBlocks.EVE_ROCK.get().defaultBlockState(), SET_FLAGS);
                    rootY--;
                    countdown--;
                    if (countdown <= 0) {
                        rootY -= random.nextInt(5) + 1;
                        countdown = random.nextInt(5);
                    }
                }
            }
        }
        return true;
    }

    private static void setEveSpikeIfReplaceable(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        if (y >= 0 && y < 256 && isEveReplaceable(level.getBlockState(pos.set(x, y, z)))) {
            level.setBlock(pos, HbmBlocks.EVE_ROCK.get().defaultBlockState(), SET_FLAGS);
        }
    }

    /** Literal {@code WorldGenElectricVolcano}; source bugs are preserved. */
    private static boolean generateElectricVolcano(WorldGenLevel level, Random random, int x, int y, int z) {
        if (random.nextInt(10) != 0) {
            return false;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        while (y > 2 && level.getBlockState(pos.set(x, y, z)).isAir()) {
            y--;
        }
        if (!level.getBlockState(pos.set(x, y, z)).is(HbmBlocks.EVE_SILT.get())) {
            return false;
        }

        y += random.nextInt(1); // Source calls nextInt(1), which still advances Random.
        int height = random.nextInt(4) + 30;
        int radius = height / 4 + random.nextInt(22);
        if (radius > 1 && random.nextInt(5) == 0) {
            random.nextInt(30); // Deliberately discarded in the original.
        }

        for (int vertical = 0; vertical < height; vertical++) {
            float scale = (1F - (float) vertical / height) * radius;
            int ceiling = Mth.ceil(scale);
            for (int dx = -ceiling; dx <= ceiling; dx++) {
                float edgeX = Math.abs(dx) - .25F;
                for (int dz = -ceiling; dz <= ceiling; dz++) {
                    float edgeZ = Math.abs(dz) - .75F;
                    boolean solid = (dx == 0 && dz == 0 || edgeX * edgeX + edgeZ * edgeZ <= scale * scale)
                            && (dx != -ceiling && dx != ceiling && dz != -ceiling && dz != ceiling
                            || random.nextFloat() <= .75F);
                    if (solid) {
                        setEveVolcanoIfReplaceable(level, pos, x + dx, y + vertical, z + dz,
                                HbmBlocks.BASALT.get().defaultBlockState());
                        if (vertical != 0 && ceiling > 1) {
                            setEveVolcanoIfReplaceable(level, pos, x + dx, y - vertical, z + dz,
                                    HbmBlocks.ORE_DEPTH_NETHER_NEODYMIUM.get().defaultBlockState());
                        }
                    }
                    boolean hollow = (dx == 0 && vertical == 0) || edgeX * edgeX + edgeZ * edgeZ > scale * scale;
                    if (hollow && isEveReplaceableAt(level, pos, x + dx, y + vertical, z + dz)) {
                        // The two following writes intentionally target the
                        // central column, not the inspected coordinate.
                        setEveVolcanoIfReplaceable(level, pos, x, y + vertical, z, Blocks.AIR.defaultBlockState());
                    }
                    if (hollow && isEveReplaceableAt(level, pos, x + dx, y + vertical, z + dz)) {
                        setEveVolcanoIfReplaceable(level, pos, x, y + 5, z,
                                HbmBlocks.GEYSIR_ELECTRIC.get().defaultBlockState());
                    }
                }
            }
        }
        return true;
    }

    private static boolean isEveReplaceableAt(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        return y >= 0 && y < 256 && isEveReplaceable(level.getBlockState(pos.set(x, y, z)));
    }

    private static void setEveVolcanoIfReplaceable(WorldGenLevel level, BlockPos.MutableBlockPos pos,
                                                   int x, int y, int z, BlockState replacement) {
        if (isEveReplaceableAt(level, pos, x, y, z)) {
            level.setBlock(pos, replacement, SET_FLAGS);
        }
    }

    private static boolean isEveReplaceable(BlockState state) {
        return state.isAir() || state.is(HbmBlocks.EVE_SILT.get()) || state.is(HbmBlocks.EVE_ROCK.get());
    }

    /**
     * Direct port of {@code WorldGeneratorMoho}'s post-ore pass.  These are
     * deliberately not a placed feature: the old generator consumes the same
     * Java Random stream as Moho's ore table and fixes existing volcanoes.
     */
    private static void generateMohoSurfaceEffects(WorldGenLevel level, Random random, int chunkX, int chunkZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int pass = 0; pass < 2; pass++) {
            int x = chunkX + random.nextInt(16) + 8;
            int z = chunkZ + random.nextInt(16) + 8;
            int startY = 16 + random.nextInt(96) - 5;

            for (int y = startY; y <= startY + 5; y++) {
                pos.set(x, y, z);
                BlockState current = level.getBlockState(pos);
                if (!level.getBlockState(pos.set(x, y + 1, z)).isAir()
                        || (!current.is(HbmBlocks.MOHO_STONE.get()) && !current.is(HbmBlocks.MOHO_REGOLITH.get()))) {
                    continue;
                }

                level.setBlock(pos.set(x, y, z), HbmBlocks.GEYSIR_NETHER.get().defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x + 1, y, z), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x - 1, y, z), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x, y, z + 1), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x, y, z - 1), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x + 1, y - 1, z), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x - 1, y - 1, z), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x, y - 1, z + 1), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
                level.setBlock(pos.set(x, y - 1, z - 1), Blocks.NETHERRACK.defaultBlockState(), SET_FLAGS);
            }
        }

        // The source only scans its legacy 32..127 build band.  Keep both
        // its +8 chunk offset and lava/core order verbatim.
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                int x = chunkX + localX + 8;
                int z = chunkZ + localZ + 8;
                for (int y = 32; y < 128; y++) {
                    pos.set(x, y, z);
                    BlockState current = level.getBlockState(pos);
                    if (current.is(Blocks.LAVA) && level.getBlockState(pos.set(x, y - 1, z)).isAir()) {
                        level.setBlock(pos, Blocks.LAVA.defaultBlockState(), SET_FLAGS);
                    } else if (current.is(HbmBlocks.VOLCANO_CORE.get())) {
                        level.setBlock(pos, current.setValue(VolcanoCoreBlock.MODE, 1), SET_FLAGS);
                    }
                }
            }
        }
    }

    /** Literal {@code WorldGeneratorTekto} tree selection and {@code TTree}. */
    private static void generateTektoTrees(WorldGenLevel level, Random random, int chunkX, int chunkZ,
                                           CelestialBiomeSource biomeSource) {
        int biome = biomeSource.legacyDetailBiomeIndex(chunkX + 16, chunkZ + 16);
        if (biome == 0) { // Polyvinyl Plains
            for (int pass = 0; pass < 2; pass++) {
                if (random.nextInt(10) == 0) {
                    generateTektoTree(level, random, chunkX + random.nextInt(16) + 8,
                            chunkZ + random.nextInt(16) + 8, 4, 2, 10, 2, 4, false,
                            HbmBlocks.PVC_LOG.get().defaultBlockState(), HbmBlocks.RUBBER_LEAVES.get().defaultBlockState());
                }
                if (random.nextInt(8) == 0) {
                    generateTektoTree(level, random, chunkX + random.nextInt(16) + 8,
                            chunkZ + random.nextInt(16) + 8, 2, 4, 5, 3, 2, false,
                            HbmBlocks.VINYL_LOG.get().defaultBlockState(), HbmBlocks.PET_LEAVES.get().defaultBlockState());
                }
            }
        } else if (biome == 1) { // Halogen Hills
            if (random.nextInt(12) == 0) {
                for (int pass = 0; pass < 4; pass++) {
                    generateTektoTree(level, random, chunkX + random.nextInt(16) + 8,
                            chunkZ + random.nextInt(16) + 8, 3, 2, 14, 3, 3, false,
                            HbmBlocks.PVC_LOG.get().defaultBlockState(), HbmBlocks.RUBBER_LEAVES.get().defaultBlockState());
                }
            }
        } else if (biome == 3) { // Tekto Forest
            for (int pass = 0; pass < 8; pass++) {
                int treeX = chunkX + random.nextInt(16) + 8;
                int treeZ = chunkZ + random.nextInt(16) + 8;
                if (random.nextInt(2) == 0) {
                    generateTektoTree(level, random, treeX, treeZ, 3, 2, 20, 3, 5, true,
                            HbmBlocks.PVC_LOG.get().defaultBlockState(), HbmBlocks.RUBBER_LEAVES.get().defaultBlockState());
                } else {
                    generateTektoTree(level, random, treeX, treeZ, 3, 1, 1, 3, 5, false,
                            HbmBlocks.PVC_LOG.get().defaultBlockState(), HbmBlocks.RUBBER_LEAVES.get().defaultBlockState());
                }
            }
        }
    }

    private static boolean generateTektoTree(WorldGenLevel level, Random random, int x, int z,
                                             int offset, int smallest, int tallest, int radiusXZ, int radiusY,
                                             boolean vines, BlockState log, BlockState leaves) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int height = random.nextInt(smallest) + tallest;
        if (y < 1 || y + height + 1 > 256) {
            return false;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y - 1, z);
        BlockState below = level.getBlockState(pos);
        if (!below.is(HbmBlocks.RUBBER_GRASS.get()) && !below.is(HbmBlocks.RUBBER_SILT.get())) {
            return false;
        }

        for (int i = 0; i < height; i++) {
            level.setBlock(pos.set(x, y + i, z), log, SET_FLAGS);
        }

        int bulbStartY = y + height - offset;
        for (int dy = -radiusY; dy <= radiusY; dy++) {
            for (int dx = -radiusXZ; dx <= radiusXZ; dx++) {
                for (int dz = -radiusXZ; dz <= radiusXZ; dz++) {
                    if (Math.pow(dx / (double) radiusXZ, 2)
                            + Math.pow(dy / (double) radiusY, 2)
                            + Math.pow(dz / (double) radiusXZ, 2) > 1D) {
                        continue;
                    }

                    int leafY = bulbStartY + dy;
                    if (leafY < 0 || leafY >= 256 || !level.getBlockState(pos.set(x + dx, leafY, z + dz)).isAir()) {
                        continue;
                    }
                    level.setBlock(pos, leaves, SET_FLAGS);
                    if (!vines) {
                        continue;
                    }

                    // TTree rolls and grows each cardinal vine separately.
                    for (int direction = 0; direction < 4; direction++) {
                        int vineX = x + dx + (direction % 2 == 0 ? direction - 1 : 0);
                        int vineZ = z + dz + (direction % 2 == 1 ? direction - 2 : 0);
                        if (random.nextInt(12) != 0) {
                            continue;
                        }
                        int vineHeight = random.nextInt(15);
                        for (int length = 0; length < vineHeight; length++) {
                            int vineY = leafY - length;
                            if (vineY < 0 || vineY >= 256 || !level.getBlockState(pos.set(vineX, vineY, vineZ)).isAir()) {
                                break;
                            }
                            level.setBlock(pos, vineState(x + dx, z + dz, vineX, vineZ), SET_FLAGS);
                        }
                    }
                }
            }
        }
        return true;
    }

    /** Converts the source BlockVine metadata used by TTree to its 1.21 state. */
    private static BlockState vineState(int leafX, int leafZ, int vineX, int vineZ) {
        BlockState state = HbmBlocks.VINYL_VINES.get().defaultBlockState();
        if (vineX > leafX) {
            return state.setValue(VineBlock.WEST, true);
        }
        if (vineX < leafX) {
            return state.setValue(VineBlock.SOUTH, true);
        }
        if (vineZ > leafZ) {
            return state.setValue(VineBlock.NORTH, true);
        }
        // Source z-negative uses metadata 3: south + west.
        return state.setValue(VineBlock.SOUTH, true).setValue(VineBlock.WEST, true);
    }

    private static BlockState celestial(Block block, CelestialOreBlock.HostRock hostRock) {
        return CelestialOreBlock.withHostRock(block.defaultBlockState(), hostRock);
    }

    private static void basaltOres(WorldGenLevel level, Random random, int x, int z, int dunaMaxY,
                                   int[] counts, int[] sizes, int[] minY, int[] variances) {
        Predicate<BlockState> basalt = state -> state.is(HbmBlocks.BASALT.get());
        for (int variant = 0; variant < counts.length; variant++) {
            int variance = variances[variant] == 0 ? dunaMaxY : variances[variant];
            ore(level, random, x, z, counts[variant], sizes[variant], minY[variant], variance,
                    HbmBlocks.ORE_BASALT.get().defaultBlockState().setValue(LegacyVariantBlock.VARIANT, variant), basalt);
        }
    }

    private static void depthDeposit(WorldGenLevel level, Random random, int chunkX, int chunkZ, int size,
                                     double fill, int chance, BlockState ore, Predicate<BlockState> target) {
        if (random.nextInt(chance) != 0) {
            return;
        }
        int centerX = chunkX + random.nextInt(16) + 8;
        int centerY = random.nextInt(3);
        int centerZ = chunkZ + random.nextInt(16) + 8;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int blockX = centerX - size; blockX <= centerX + size; blockX++) {
            int dx = centerX - blockX;
            for (int blockY = centerY - size; blockY <= centerY + size; blockY++) {
                if (blockY < 1 || blockY > 126) {
                    continue;
                }
                int dy = centerY - blockY;
                for (int blockZ = centerZ - size; blockZ <= centerZ + size; blockZ++) {
                    int dz = centerZ - blockZ;
                    pos.set(blockX, blockY, blockZ);
                    BlockState current = level.getBlockState(pos);
                    if (!target.test(current) && !current.is(Blocks.BEDROCK)) {
                        continue;
                    }
                    double distance = Math.sqrt(dx * (double) dx + dy * (double) dy + dz * (double) dz);
                    if (distance + random.nextInt(2) < size * fill) {
                        level.setBlock(pos, ore, SET_FLAGS);
                    } else if (distance + random.nextInt(2) <= size) {
                        level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), SET_FLAGS);
                    }
                }
            }
        }
    }

    /** Exact 1.7.10 WorldGenMinable ellipsoid, with modern block states. */
    private static void ore(WorldGenLevel level, Random random, int chunkX, int chunkZ, int veins, int size,
                            int minY, int variance, BlockState ore, Predicate<BlockState> target) {
        for (int vein = 0; vein < veins; vein++) {
            int x = chunkX + random.nextInt(16);
            int y = minY + (variance > 0 ? random.nextInt(variance) : 0);
            int z = chunkZ + random.nextInt(16);
            generateMinable(level, random, x, y, z, size, ore, target);
        }
    }

    /** Shared exact 1.7.10 WorldGenMinable ellipsoid for population/decorator paths. */
    static void generateMinable(WorldGenLevel level, Random random, int x, int y, int z, int size,
                                BlockState ore, Predicate<BlockState> target) {
        float angle = random.nextFloat() * (float) Math.PI;
        double startX = x + 8 + Math.sin(angle) * size / 8.0F;
        double endX = x + 8 - Math.sin(angle) * size / 8.0F;
        double startZ = z + 8 + Math.cos(angle) * size / 8.0F;
        double endZ = z + 8 - Math.cos(angle) * size / 8.0F;
        double startY = y + random.nextInt(3) - 2;
        double endY = y + random.nextInt(3) - 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int step = 0; step <= size; step++) {
            double centerX = startX + (endX - startX) * step / size;
            double centerY = startY + (endY - startY) * step / size;
            double centerZ = startZ + (endZ - startZ) * step / size;
            double radius = random.nextDouble() * size / 16.0D;
            double radiusX = (Math.sin(Math.PI * step / size) + 1.0D) * radius + 1.0D;
            double radiusY = (Math.sin(Math.PI * step / size) + 1.0D) * radius + 1.0D;
            int minX = floor(centerX - radiusX / 2.0D);
            int minY = floor(centerY - radiusY / 2.0D);
            int minZ = floor(centerZ - radiusX / 2.0D);
            int maxX = floor(centerX + radiusX / 2.0D);
            int maxY = floor(centerY + radiusY / 2.0D);
            int maxZ = floor(centerZ + radiusX / 2.0D);

            for (int blockX = minX; blockX <= maxX; blockX++) {
                double normalizedX = (blockX + 0.5D - centerX) / (radiusX / 2.0D);
                if (normalizedX * normalizedX >= 1.0D) {
                    continue;
                }
                for (int blockY = minY; blockY <= maxY; blockY++) {
                    if (blockY < 0 || blockY >= 256) {
                        continue;
                    }
                    double normalizedY = (blockY + 0.5D - centerY) / (radiusY / 2.0D);
                    if (normalizedX * normalizedX + normalizedY * normalizedY >= 1.0D) {
                        continue;
                    }
                    for (int blockZ = minZ; blockZ <= maxZ; blockZ++) {
                        double normalizedZ = (blockZ + 0.5D - centerZ) / (radiusX / 2.0D);
                        if (normalizedX * normalizedX + normalizedY * normalizedY + normalizedZ * normalizedZ >= 1.0D) {
                            continue;
                        }
                        pos.set(blockX, blockY, blockZ);
                        if (target.test(level.getBlockState(pos))) {
                            level.setBlock(pos, ore, SET_FLAGS);
                        }
                    }
                }
            }
        }
    }

    private static int floor(double value) {
        int integer = (int) value;
        return value < integer ? integer - 1 : integer;
    }
}

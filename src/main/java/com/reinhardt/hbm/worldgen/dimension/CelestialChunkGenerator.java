package com.reinhardt.hbm.worldgen.dimension;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.registry.HbmChunkGenerators;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modern adapter for the 1.7.10 {@code ChunkProviderCelestial} terrain pass.
 *
 * <p>It intentionally generates only the shared base pass here: five octave
 * groups, a 5x33x5 density grid, 128 vertical blocks and the provider-selected
 * stone/sea states. Old body-specific caves, craters, surface replacement and
 * decoration belong to their own source classes and are added as separate
 * features. This avoids letting vanilla carvers or surface rules alter a planet
 * before those literal ports exist.</p>
 */
public final class CelestialChunkGenerator extends ChunkGenerator {
    public static final MapCodec<CelestialChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(CelestialChunkGenerator::getBiomeSource),
            CelestialTerrainProfile.CODEC.fieldOf("profile").forGetter(CelestialChunkGenerator::profile)
    ).apply(instance, CelestialChunkGenerator::new));

    // ChunkProviderCelestial interpolated 33 density samples in eight-block
    // cells, then iterated all 256 Y levels.  The old providers use their own
    // 63-ish horizon, but they are not 128-high worlds.
    private static final int LEGACY_WORLD_HEIGHT = 256;
    private static final double FIRST_ORDER_FREQUENCY = 684.412D;
    private static final double THIRD_ORDER_XZ_FREQUENCY = 8.555150000000001D;
    private static final double THIRD_ORDER_Y_FREQUENCY = 4.277575000000001D;
    private static final double HEIGHT_ORDER_XZ_FREQUENCY = 200.0D;
    private static final double HEIGHT_ORDER_OUTPUT_SCALE = 0.5D;

    private final CelestialTerrainProfile profile;
    private final ConcurrentHashMap<Long, LegacyNoiseSet> noiseSets = new ConcurrentHashMap<>();

    public CelestialChunkGenerator(BiomeSource biomeSource, CelestialTerrainProfile profile) {
        super(biomeSource);
        this.profile = profile;
    }

    public CelestialTerrainProfile profile() {
        return profile;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return HbmChunkGenerators.CELESTIAL.get();
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomeManager,
                             StructureManager structureManager, ChunkAccess chunk, GenerationStep.Carving step) {
        // Source providers invoke bespoke primer map-generators once, in the
        // AIR carving pass.  Do not introduce modern vanilla carvers or run
        // the legacy generators again for the LIQUID pass.
        if (!profile.isOrbit() && step == GenerationStep.Carving.AIR) {
            LegacyCelestialCarvers.carve(chunk, seed, profile, celestialBiomeSource());
        }
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState,
                                                         StructureManager structureManager, ChunkAccess chunk) {
        if (profile.isOrbit()) {
            return CompletableFuture.completedFuture(chunk);
        }

        LegacyNoiseSet terrain = terrain(randomState);
        fillChunk(chunk, terrain);
        LegacyCelestialTerrainShapers.beforeSurface(chunk, terrain.seed(), profile, celestialBiomeSource());
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
        if (profile.isOrbit()) {
            return;
        }
        LegacyNoiseSet terrain = terrain(random);
        CelestialBiomeSource source = celestialBiomeSource();
        ChunkPos chunkPos = chunk.getPos();
        long chunkSeed = (long) chunkPos.x * 341873128712L + (long) chunkPos.z * 132897987541L;
        Random legacyRandom = new Random(chunkSeed);
        // A number of old biome classes used Math.random() for a surface-only
        // material branch.  Keep that branch independent from the provider's
        // seeded Random, otherwise it would shift every later column's legacy
        // random sequence.  A stable per-chunk source is required by modern
        // parallel world generation.
        Random unseededLegacyBranch = new Random(chunkSeed ^ 0x42A57E5D3BC2F91DL);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            int worldX = chunkPos.getMinBlockX() + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int worldZ = chunkPos.getMinBlockZ() + localZ;
                // ChunkProviderCelestial asks WorldChunkManager for the 16x16
                // surface array, which is biomeDetailLayer (Voronoi), not the
                // coarse density layer used above.
                CelestialBiomeDefinition definition = surfaceBiomeDefinition(source, profile, worldX, worldZ);
                double surfaceNoise = terrain.surfaceNoise(worldX, worldZ);
                if (definition.surface() == CelestialBiomeDefinition.Surface.DUNA_HILLS) {
                    replaceDunaHillsColumn(chunk, pos, worldX, worldZ, surfaceNoise, legacyRandom, terrain.dunaHills());
                } else {
                    replaceSurfaceColumn(chunk, pos, worldX, worldZ, definition, surfaceNoise,
                            legacyRandom, unseededLegacyBranch);
                }
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        // The 1.7.10 celestial bodies did not inherit vanilla biome features.
        // Their Forge generators ran one ordered shared/body-specific pass.
        // Calling super here would inject modern biome decoration on top of
        // that port and make a space body's resource table depend on tags.
        LegacyCelestialBiomeDecorator.decorate(level, chunk, profile, celestialBiomeSource());
        LegacyCelestialPopulation.decorate(level, chunk, profile, celestialBiomeSource());
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        // Celestial body spawn lists (including Laythe's Flesh Creeper) are ported with their source biomes.
    }

    @Override
    public int getGenDepth() {
        return LEGACY_WORLD_HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return profile.seaLevel();
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        if (profile.isOrbit()) {
            return level.getMinBuildHeight();
        }
        LegacyNoiseSet terrain = terrain(random);
        double[] field = terrain.densityGrid((x >> 4) * 4, (z >> 4) * 4, profile, celestialBiomeSource());
        int localX = x & 15;
        int localZ = z & 15;
        for (int y = LEGACY_WORLD_HEIGHT - 1; y >= 0; y--) {
            if (!blockAt(field, localX, y, localZ).isAir()) {
                return y + 1;
            }
        }
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        BlockState[] states = new BlockState[height.getHeight()];
        Arrays.fill(states, Blocks.AIR.defaultBlockState());
        if (profile.isOrbit()) {
            return new NoiseColumn(height.getMinBuildHeight(), states);
        }

        LegacyNoiseSet terrain = terrain(random);
        double[] field = terrain.densityGrid((x >> 4) * 4, (z >> 4) * 4, profile, celestialBiomeSource());
        int localX = x & 15;
        int localZ = z & 15;
        for (int y = 0; y < LEGACY_WORLD_HEIGHT; y++) {
            int index = y - height.getMinBuildHeight();
            if (index >= 0 && index < states.length) {
                states[index] = blockAt(field, localX, y, localZ);
            }
        }
        return new NoiseColumn(height.getMinBuildHeight(), states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("HBM celestial profile: " + profile.serializedName());
        info.add("HBM celestial generator: legacy 1.7 density grid");
    }

    private void fillChunk(ChunkAccess chunk, LegacyNoiseSet terrain) {
        ChunkPos chunkPos = chunk.getPos();
        double[] field = terrain.densityGrid(chunkPos.x * 4, chunkPos.z * 4, profile, celestialBiomeSource());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                for (int y = 0; y < LEGACY_WORLD_HEIGHT; y++) {
                    BlockState state = blockAt(field, localX, y, localZ);
                    if (!state.isAir()) {
                        pos.set(chunkPos.getMinBlockX() + localX, y, chunkPos.getMinBlockZ() + localZ);
                        chunk.setBlockState(pos, state, false);
                    }
                }
            }
        }
    }

    private BlockState blockAt(double[] field, int localX, int y, int localZ) {
        if (interpolatedDensity(field, localX, y, localZ) > 0.0D) {
            return profile.stone();
        }
        return y < profile.seaLevel() ? profile.sea() : Blocks.AIR.defaultBlockState();
    }

    private static double interpolatedDensity(double[] field, int x, int y, int z) {
        int cellX = x >> 2;
        int cellZ = z >> 2;
        int cellY = y >> 3;
        double fractionX = (x & 3) * 0.25D;
        double fractionY = (y & 7) * 0.125D;
        double fractionZ = (z & 3) * 0.25D;
        double lowerNorthWest = field[index(cellX, cellZ, cellY)];
        double lowerSouthWest = field[index(cellX, cellZ + 1, cellY)];
        double lowerNorthEast = field[index(cellX + 1, cellZ, cellY)];
        double lowerSouthEast = field[index(cellX + 1, cellZ + 1, cellY)];
        double upperNorthWest = field[index(cellX, cellZ, cellY + 1)];
        double upperSouthWest = field[index(cellX, cellZ + 1, cellY + 1)];
        double upperNorthEast = field[index(cellX + 1, cellZ, cellY + 1)];
        double upperSouthEast = field[index(cellX + 1, cellZ + 1, cellY + 1)];
        double northWest = lerp(fractionY, lowerNorthWest, upperNorthWest);
        double southWest = lerp(fractionY, lowerSouthWest, upperSouthWest);
        double northEast = lerp(fractionY, lowerNorthEast, upperNorthEast);
        double southEast = lerp(fractionY, lowerSouthEast, upperSouthEast);
        return lerp(fractionX, lerp(fractionZ, northWest, southWest), lerp(fractionZ, northEast, southEast));
    }

    private LegacyNoiseSet terrain(RandomState randomState) {
        RandomSource seedSource = randomState.getOrCreateRandomFactory(
                ReinhardtsHBM.id("celestial/" + profile.serializedName())).at(0, 0, 0);
        long seed = seedSource.nextLong();
        CelestialBiomeSource source = celestialBiomeSource();
        if (source != null) {
            source.bindLegacySeed(seed);
        }
        return noiseSets.computeIfAbsent(seed, LegacyNoiseSet::new);
    }

    private CelestialBiomeSource celestialBiomeSource() {
        return getBiomeSource() instanceof CelestialBiomeSource source ? source : null;
    }

    private static int index(int gridX, int gridZ, int gridY) {
        return (gridX * 5 + gridZ) * 33 + gridY;
    }

    private static double lerp(double fraction, double first, double second) {
        return first + (second - first) * fraction;
    }

    private static CelestialBiomeDefinition biomeDefinition(CelestialBiomeSource source,
                                                             CelestialTerrainProfile profile, int x, int z) {
        return source != null ? source.legacyDefinition(x, z) : CelestialBiomeDefinition.forProfile(profile)[0];
    }

    private static CelestialBiomeDefinition surfaceBiomeDefinition(CelestialBiomeSource source,
                                                                    CelestialTerrainProfile profile, int x, int z) {
        return source != null ? source.legacyDetailDefinition(x, z) : CelestialBiomeDefinition.forProfile(profile)[0];
    }

    /** Direct state-level port of the shared 1.7 biome terrain replacement loop. */
    private void replaceSurfaceColumn(ChunkAccess chunk, BlockPos.MutableBlockPos pos, int x, int z,
                                      CelestialBiomeDefinition definition, double noise, Random legacyRandom,
                                      Random unseededLegacyBranch) {
        CelestialBiomeDefinition.Surface kind = definition.surface();
        // These are source bugs, but they are part of the old generated
        // terrain: Eve Ocean/River and Tekto's river compare their base block
        // with Duna rock, so only the shared bedrock pass is applied.
        if (kind == CelestialBiomeDefinition.Surface.EVE_OCEAN_BUG
                || kind == CelestialBiomeDefinition.Surface.EVE_RIVER_BUG
                || kind == CelestialBiomeDefinition.Surface.TEKTO_RIVER_BUG) {
            placeLegacyBedrock(chunk, pos, x, z, legacyRandom);
            return;
        }
        SurfaceBlocks surface = surfaceBlocks(definition.surface());
        int depth = -1;
        int thickness = (int) (noise / surface.noiseDivisor + surface.noiseOffset
                + legacyRandom.nextDouble() * surface.randomScale);
        for (int y = LEGACY_WORLD_HEIGHT - 1; y >= 0; y--) {
            pos.set(x, y, z);
            // 1.7 calls nextInt(5) for every Y level before the comparison.
            if (y <= legacyRandom.nextInt(5)) {
                chunk.setBlockState(pos, Blocks.BEDROCK.defaultBlockState(), false);
                continue;
            }
            BlockState current = chunk.getBlockState(pos);
            if (current.isAir()) {
                depth = -1;
                continue;
            }
            if (!current.is(surface.base.getBlock())) {
                continue;
            }
            if (depth == -1) {
                BlockState top = surface.top;
                BlockState filler = surface.filler;
                if (thickness <= 0) {
                    top = Blocks.AIR.defaultBlockState();
                    filler = surface.base;
                }
                if (y < 63 && top.isAir()) {
                    top = lowAltitudeTop(definition.surface(), surface);
                }
                depth = thickness;
                if (y >= topStartY(definition.surface())) {
                    chunk.setBlockState(pos, specialTop(definition.surface(), top, unseededLegacyBranch), false);
                } else if (isDeepReplacement(definition.surface(), y, thickness)) {
                    chunk.setBlockState(pos, deepReplacement(definition.surface(), y, legacyRandom, unseededLegacyBranch), false);
                    filler = deepFiller(definition.surface(), surface);
                } else {
                    chunk.setBlockState(pos, filler, false);
                }
            } else if (depth > 0) {
                depth--;
                chunk.setBlockState(pos, surface.filler, false);
            }
        }
    }

    private static void placeLegacyBedrock(ChunkAccess chunk, BlockPos.MutableBlockPos pos, int x, int z,
                                           Random legacyRandom) {
        for (int y = LEGACY_WORLD_HEIGHT - 1; y >= 0; y--) {
            pos.set(x, y, z);
            if (y <= legacyRandom.nextInt(5)) {
                chunk.setBlockState(pos, Blocks.BEDROCK.defaultBlockState(), false);
            }
        }
    }

    /**
     * Direct state-level port of BiomeGenDunaHills.  It is deliberately not a
     * generic surface: the old biome writes a seed-created 64-layer band
     * buffer, includes calcium-bearing layers, and has its own fixed red-clay
     * cliff branch.
     */
    private static void replaceDunaHillsColumn(ChunkAccess chunk, BlockPos.MutableBlockPos pos, int x, int z,
                                               double noise, Random legacyRandom, DunaHillsBands bands) {
        BlockState cliffTop = HbmBlocks.FERRIC_CLAY.get().defaultBlockState();
        BlockState filler = HbmBlocks.DUNA_ROCK.get().defaultBlockState();
        int thickness = (int) (noise / 3.0D + 3.0D + legacyRandom.nextDouble() * .25D);
        boolean sandSlope = Math.cos(noise / 3.0D * Math.PI) > 0.0D;
        int depth = -1;
        boolean ferricFiller = false;

        for (int y = LEGACY_WORLD_HEIGHT - 1; y >= 0; y--) {
            pos.set(x, y, z);
            // field_150626_aH is never assigned in BiomeGenDunaHills, so the
            // inherited Mesa pillar branch is inert in the actual old build.
            if (y <= legacyRandom.nextInt(5)) {
                chunk.setBlockState(pos, Blocks.BEDROCK.defaultBlockState(), false);
                continue;
            }
            BlockState current = chunk.getBlockState(pos);
            if (current.isAir()) {
                depth = -1;
                continue;
            }
            if (!current.is(HbmBlocks.DUNA_ROCK.get())) {
                continue;
            }

            if (depth == -1) {
                ferricFiller = false;
                if (thickness <= 0) {
                    cliffTop = Blocks.AIR.defaultBlockState();
                    filler = HbmBlocks.DUNA_ROCK.get().defaultBlockState();
                } else if (y >= 59 && y <= 64) {
                    cliffTop = HbmBlocks.FERRIC_CLAY.get().defaultBlockState();
                    filler = HbmBlocks.DUNA_ROCK.get().defaultBlockState();
                }
                // The original assigns water here, but the following y<62
                // branch always writes filler instead; retain its observable
                // result rather than inventing a water layer on Duna.
                depth = thickness + Math.max(0, y - 63);

                if (y >= 62) {
                    if (y > 66 + thickness) {
                        int band = 16;
                        if (y >= 64 && y <= 127 && !sandSlope) {
                            band = bands.bandAt(x, y);
                        } else if (y < 64 || y > 127) {
                            band = 1;
                        }
                        // Source metadata is intentionally ignored here: the
                        // cliff always writes red terracotta for any band <16.
                        chunk.setBlockState(pos, band < 16 ? Blocks.RED_TERRACOTTA.defaultBlockState()
                                : HbmBlocks.DUNA_ROCK.get().defaultBlockState(), false);
                    } else {
                        chunk.setBlockState(pos, HbmBlocks.DUNA_SANDS.get().defaultBlockState(), false);
                        ferricFiller = true;
                    }
                } else {
                    chunk.setBlockState(pos, filler, false);
                }
            } else if (depth > 0) {
                depth--;
                if (ferricFiller) {
                    chunk.setBlockState(pos, HbmBlocks.FERRIC_CLAY.get().defaultBlockState(), false);
                } else {
                    int band = bands.bandAt(x, y);
                    chunk.setBlockState(pos, switch (band) {
                        case 4 -> HbmBlocks.FERRIC_CLAY.get().defaultBlockState();
                        case 0 -> HbmBlocks.STONE_RESOURCE_CALCIUM.get().defaultBlockState();
                        case 1, 2, 3, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15 -> terracotta(band);
                        default -> HbmBlocks.DUNA_ROCK.get().defaultBlockState();
                    }, false);
                }
            }
        }
    }

    private static BlockState terracotta(int metadata) {
        return switch (metadata) {
            case 0 -> Blocks.WHITE_TERRACOTTA.defaultBlockState();
            case 1 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
            case 2 -> Blocks.MAGENTA_TERRACOTTA.defaultBlockState();
            case 3 -> Blocks.LIGHT_BLUE_TERRACOTTA.defaultBlockState();
            case 4 -> Blocks.YELLOW_TERRACOTTA.defaultBlockState();
            case 5 -> Blocks.LIME_TERRACOTTA.defaultBlockState();
            case 6 -> Blocks.PINK_TERRACOTTA.defaultBlockState();
            case 7 -> Blocks.GRAY_TERRACOTTA.defaultBlockState();
            case 8 -> Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState();
            case 9 -> Blocks.CYAN_TERRACOTTA.defaultBlockState();
            case 10 -> Blocks.PURPLE_TERRACOTTA.defaultBlockState();
            case 11 -> Blocks.BLUE_TERRACOTTA.defaultBlockState();
            case 12 -> Blocks.BROWN_TERRACOTTA.defaultBlockState();
            case 13 -> Blocks.GREEN_TERRACOTTA.defaultBlockState();
            case 14 -> Blocks.RED_TERRACOTTA.defaultBlockState();
            case 15 -> Blocks.BLACK_TERRACOTTA.defaultBlockState();
            default -> HbmBlocks.DUNA_ROCK.get().defaultBlockState();
        };
    }

    private static BlockState lowAltitudeTop(CelestialBiomeDefinition.Surface surface, SurfaceBlocks blocks) {
        // Laythe alone used the vanilla water/ice branch.  Every other
        // celestial biome assigned its declared top block in this branch.
        return surface == CelestialBiomeDefinition.Surface.LAYTHE_SILT
                ? Blocks.WATER.defaultBlockState() : blocks.top;
    }

    private static int topStartY(CelestialBiomeDefinition.Surface surface) {
        return switch (surface) {
            case DRES_PLAINS -> 82;
            case LAYTHE_POLAR -> 65;
            default -> 62;
        };
    }

    private static BlockState deepFiller(CelestialBiomeDefinition.Surface surface, SurfaceBlocks blocks) {
        return switch (surface) {
            case DUNA_LOWER -> HbmBlocks.DUNA_SANDS.get().defaultBlockState();
            default -> blocks.base;
        };
    }

    private static BlockState specialTop(CelestialBiomeDefinition.Surface surface, BlockState defaultTop,
                                         Random unseededLegacyBranch) {
        return switch (surface) {
            case DUNA_POLAR, DUNA_POLAR_HILLS -> unseededLegacyBranch.nextDouble() > 0.4D
                    ? defaultTop : HbmBlocks.DRY_ICE.get().defaultBlockState();
            default -> defaultTop;
        };
    }

    private static boolean isDeepReplacement(CelestialBiomeDefinition.Surface surface, int y, int thickness) {
        return switch (surface) {
            case DUNA_PLAINS, DUNA_LOWER, THATMO, EVE_PLAINS, EVE_MOUNTAINS,
                    TEKTO_GRASS, TEKTO_SILT, TEKTO_VINYL_SANDS -> y < 62;
            case DRES_CANYON -> y < 68;
            case DRES_PLAINS -> y < 80;
            case LAYTHE_POLAR -> y < 65;
            case MUN, IKE, DUNA_POLAR, DUNA_POLAR_HILLS, DUNA_HILLS, EVE_SEISMIC,
                    MINMUS_HILLS, MINMUS_BASIN, MOHO_REGOLITH, MOHO_BASALT, LAYTHE_SILT -> y < 56 - thickness;
            default -> false;
        };
    }

    private static BlockState deepReplacement(CelestialBiomeDefinition.Surface surface, int y, Random legacyRandom,
                                              Random unseededLegacyBranch) {
        return switch (surface) {
            case MUN, IKE, DUNA_POLAR, DUNA_POLAR_HILLS, DUNA_HILLS, MINMUS_HILLS, MINMUS_BASIN -> Blocks.GRAVEL.defaultBlockState();
            case DUNA_PLAINS -> unseededLegacyBranch.nextDouble() > 0.4D
                    ? HbmBlocks.DUNA_ROCK.get().defaultBlockState() : HbmBlocks.DUNA_SANDS.get().defaultBlockState();
            case DUNA_LOWER -> {
                float choice = legacyRandom.nextFloat();
                // This keeps the original condition ordering intact: the
                // y<54 branch was unreachable because y<54 also satisfies
                // y<55, but the random call itself still occurs once.
                if (y < 55 && choice > .75F) {
                    yield HbmBlocks.DUNA_COBBLE.get().defaultBlockState();
                }
                yield choice > .4F ? HbmBlocks.DUNA_ROCK.get().defaultBlockState()
                        : HbmBlocks.DUNA_SANDS.get().defaultBlockState();
            }
            case THATMO -> unseededLegacyBranch.nextDouble() > .4D
                    ? HbmBlocks.BASALT.get().defaultBlockState() : HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState();
            case DRES_CANYON, DRES_PLAINS -> HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState();
            case EVE_PLAINS, EVE_MOUNTAINS -> unseededLegacyBranch.nextDouble() > .4D
                    ? HbmBlocks.EVE_ROCK.get().defaultBlockState() : HbmBlocks.BASALT_SMOOTH.get().defaultBlockState();
            case EVE_SEISMIC -> HbmBlocks.BASALT.get().defaultBlockState();
            case MOHO_REGOLITH, MOHO_BASALT -> HbmBlocks.BASALT.get().defaultBlockState();
            case LAYTHE_SILT, LAYTHE_POLAR -> HbmBlocks.LAYTHE_SILT.get().defaultBlockState();
            case TEKTO_GRASS, TEKTO_SILT, TEKTO_VINYL_SANDS -> unseededLegacyBranch.nextDouble() > .4D
                    ? HbmBlocks.BASALT.get().defaultBlockState() : HbmBlocks.BASALT_SMOOTH.get().defaultBlockState();
            default -> surfaceBase(surface);
        };
    }

    private static BlockState surfaceBase(CelestialBiomeDefinition.Surface surface) {
        return switch (surface) {
            case DRES_PLAINS, DRES_CANYON -> HbmBlocks.DRES_ROCK.get().defaultBlockState();
            case EVE_PLAINS, EVE_MOUNTAINS, EVE_OCEAN_BUG, EVE_SEISMIC, EVE_RIVER_BUG -> HbmBlocks.EVE_ROCK.get().defaultBlockState();
            case MINMUS_HILLS, MINMUS_BASIN -> HbmBlocks.MINMUS_STONE.get().defaultBlockState();
            case TEKTO_GRASS, TEKTO_SILT, TEKTO_RIVER_BUG, TEKTO_VINYL_SANDS, THATMO -> HbmBlocks.BASALT.get().defaultBlockState();
            case MUN -> HbmBlocks.MOON_ROCK.get().defaultBlockState();
            case IKE -> HbmBlocks.IKE_STONE.get().defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private SurfaceBlocks surfaceBlocks(CelestialBiomeDefinition.Surface surface) {
        return switch (surface) {
            case MUN -> new SurfaceBlocks(HbmBlocks.MOON_ROCK.get().defaultBlockState(), HbmBlocks.MOON_TURF.get().defaultBlockState(), HbmBlocks.MOON_ROCK.get().defaultBlockState(), HbmBlocks.MOON_TURF.get().defaultBlockState(), 3D, 3D, .25D);
            case IKE -> new SurfaceBlocks(HbmBlocks.IKE_STONE.get().defaultBlockState(), HbmBlocks.IKE_REGOLITH.get().defaultBlockState(), HbmBlocks.IKE_REGOLITH.get().defaultBlockState(), HbmBlocks.IKE_REGOLITH.get().defaultBlockState(), 8D, 8D, .5D);
            case DUNA_PLAINS -> new SurfaceBlocks(HbmBlocks.DUNA_ROCK.get().defaultBlockState(), HbmBlocks.DUNA_SANDS.get().defaultBlockState(), HbmBlocks.DUNA_SANDS.get().defaultBlockState(), HbmBlocks.DUNA_SANDS.get().defaultBlockState(), 6D, 6D, .85D);
            case DUNA_LOWER -> new SurfaceBlocks(HbmBlocks.DUNA_ROCK.get().defaultBlockState(), HbmBlocks.DUNA_SANDS.get().defaultBlockState(), HbmBlocks.DUNA_ROCK.get().defaultBlockState(), HbmBlocks.DUNA_SANDS.get().defaultBlockState(), 6D, 6D, .85D);
            // 1.7.10 Blocks.snow was the full snow block; modern Blocks.SNOW
            // is the thin snow layer and cannot be used as terrain filler.
            case DUNA_POLAR, DUNA_POLAR_HILLS -> new SurfaceBlocks(HbmBlocks.DUNA_ROCK.get().defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), 6D, 6D, .85D);
            case DUNA_HILLS -> new SurfaceBlocks(HbmBlocks.DUNA_ROCK.get().defaultBlockState(), HbmBlocks.FERRIC_CLAY.get().defaultBlockState(), HbmBlocks.FERRIC_CLAY.get().defaultBlockState(), HbmBlocks.FERRIC_CLAY.get().defaultBlockState(), 3D, 3D, .25D);
            case DRES_PLAINS -> new SurfaceBlocks(HbmBlocks.DRES_ROCK.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), 8D, 8D, .5D);
            case DRES_CANYON -> new SurfaceBlocks(HbmBlocks.DRES_ROCK.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState(), 6D, 6D, .85D);
            case EVE_PLAINS, EVE_SEISMIC -> new SurfaceBlocks(HbmBlocks.EVE_ROCK.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), 6D, 6D, .85D);
            case EVE_MOUNTAINS -> new SurfaceBlocks(HbmBlocks.EVE_ROCK.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), HbmBlocks.EVE_ROCK.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), 6D, 6D, .85D);
            case EVE_OCEAN_BUG, EVE_RIVER_BUG -> new SurfaceBlocks(HbmBlocks.EVE_ROCK.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), HbmBlocks.EVE_SILT.get().defaultBlockState(), 6D, 6D, .85D);
            case MINMUS_HILLS -> new SurfaceBlocks(HbmBlocks.MINMUS_STONE.get().defaultBlockState(), HbmBlocks.MINMUS_REGOLITH.get().defaultBlockState(), HbmBlocks.MINMUS_REGOLITH.get().defaultBlockState(), HbmBlocks.MINMUS_REGOLITH.get().defaultBlockState(), 3D, 3D, .25D);
            case MINMUS_BASIN -> new SurfaceBlocks(HbmBlocks.MINMUS_STONE.get().defaultBlockState(), HbmBlocks.MINMUS_SMOOTH.get().defaultBlockState(), HbmBlocks.MINMUS_REGOLITH.get().defaultBlockState(), HbmBlocks.MINMUS_SMOOTH.get().defaultBlockState(), 3D, 3D, .25D);
            case MOHO_REGOLITH -> new SurfaceBlocks(HbmBlocks.MOHO_STONE.get().defaultBlockState(), HbmBlocks.MOHO_REGOLITH.get().defaultBlockState(), HbmBlocks.MOHO_REGOLITH.get().defaultBlockState(), HbmBlocks.MOHO_REGOLITH.get().defaultBlockState(), 8D, 8D, .5D);
            case MOHO_BASALT -> new SurfaceBlocks(HbmBlocks.MOHO_STONE.get().defaultBlockState(), HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.BASALT.get().defaultBlockState(), 8D, 8D, .5D);
            case LAYTHE_SILT -> new SurfaceBlocks(Blocks.STONE.defaultBlockState(), HbmBlocks.LAYTHE_SILT.get().defaultBlockState(), HbmBlocks.LAYTHE_SILT.get().defaultBlockState(), Blocks.WATER.defaultBlockState(), 3D, 3D, .25D);
            case LAYTHE_POLAR -> new SurfaceBlocks(Blocks.STONE.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.ICE.defaultBlockState(), Blocks.ICE.defaultBlockState(), 6D, 6D, .85D);
            case TEKTO_GRASS -> new SurfaceBlocks(HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.RUBBER_GRASS.get().defaultBlockState(), HbmBlocks.RUBBER_SILT.get().defaultBlockState(), HbmBlocks.RUBBER_GRASS.get().defaultBlockState(), 6D, 6D, .85D);
            case TEKTO_SILT -> new SurfaceBlocks(HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.RUBBER_SILT.get().defaultBlockState(), HbmBlocks.RUBBER_SILT.get().defaultBlockState(), HbmBlocks.RUBBER_SILT.get().defaultBlockState(), 6D, 6D, .85D);
            case TEKTO_RIVER_BUG, TEKTO_VINYL_SANDS -> new SurfaceBlocks(HbmBlocks.BASALT.get().defaultBlockState(), HbmBlocks.VINYL_SAND.get().defaultBlockState(), HbmBlocks.VINYL_SAND.get().defaultBlockState(), HbmBlocks.VINYL_SAND.get().defaultBlockState(), 6D, 6D, .85D);
            case THATMO -> new SurfaceBlocks(HbmBlocks.BASALT.get().defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.SNOW_BLOCK.defaultBlockState(), HbmBlocks.BASALT.get().defaultBlockState(), 6D, 6D, .85D);
            default -> new SurfaceBlocks(profile.stone(), profile.stone(), profile.stone(), profile.sea(), 3D, 3D, .25D);
        };
    }

    private record SurfaceBlocks(BlockState base, BlockState top, BlockState filler, BlockState subSea,
                                 double noiseDivisor, double noiseOffset, double randomScale) {
    }

    private static final class LegacyNoiseSet {
        private final long seed;
        private final LegacyOctaveNoise firstOrder;
        private final LegacyOctaveNoise secondOrder;
        private final LegacyOctaveNoise thirdOrder;
        private final LegacyNoiseGeneratorPerlin surfaceOrder;
        private final LegacyOctaveNoise heightOrder;
        private final DunaHillsBands dunaHills;

        private LegacyNoiseSet(long seed) {
            this.seed = seed;
            java.util.Random random = new java.util.Random(seed);
            this.firstOrder = new LegacyOctaveNoise(random, 16);
            this.secondOrder = new LegacyOctaveNoise(random, 16);
            this.thirdOrder = new LegacyOctaveNoise(random, 8);
            // The source creates 1.7.10 NoiseGeneratorPerlin (four simplex
            // octaves) before heightOrder.  It is not consumed by the base pass
            // yet, but it must be constructed faithfully: using octave/improved
            // noise here consumes a different Random sequence and moves every
            // height-order sample away from the legacy terrain.
            this.surfaceOrder = new LegacyNoiseGeneratorPerlin(random, 4);
            this.heightOrder = new LegacyOctaveNoise(random, 16);
            this.dunaHills = new DunaHillsBands(seed);
        }

        private double surfaceNoise(int x, int z) {
            // ChunkProviderCelestial invokes func_151599_a with d0 * 2 where
            // d0 is 1/32, hence each column samples 1/16 of its world X/Z.
            return surfaceOrder.noise(x * 0.0625D, z * 0.0625D);
        }

        private long seed() {
            return seed;
        }

        private DunaHillsBands dunaHills() {
            return dunaHills;
        }

        private double[] densityGrid(int x, int z, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource) {
            double[] first = firstOrder.sample3d(null, x, 0, z, 5, 33, 5,
                    FIRST_ORDER_FREQUENCY, FIRST_ORDER_FREQUENCY, FIRST_ORDER_FREQUENCY);
            double[] second = secondOrder.sample3d(null, x, 0, z, 5, 33, 5,
                    FIRST_ORDER_FREQUENCY, FIRST_ORDER_FREQUENCY, FIRST_ORDER_FREQUENCY);
            double[] third = thirdOrder.sample3d(null, x, 0, z, 5, 33, 5,
                    THIRD_ORDER_XZ_FREQUENCY, THIRD_ORDER_Y_FREQUENCY, THIRD_ORDER_XZ_FREQUENCY);
            double[] height = heightOrder.sample2d(null, x, z, 5, 5,
                    HEIGHT_ORDER_XZ_FREQUENCY, HEIGHT_ORDER_XZ_FREQUENCY, HEIGHT_ORDER_OUTPUT_SCALE);
            double[] result = new double[5 * 5 * 33];
            int terrainIndex = 0;
            int heightIndex = 0;
            for (int gridX = 0; gridX < 5; gridX++) {
                for (int gridZ = 0; gridZ < 5; gridZ++) {
                    double heightValue = height[heightIndex++] / 8000.0D;
                    if (heightValue < 0.0D) {
                        heightValue = -heightValue * 0.3D;
                    }
                    heightValue = heightValue * 3.0D - 2.0D;
                    if (heightValue < 0.0D) {
                        heightValue /= 2.0D;
                        if (heightValue < -1.0D) {
                            heightValue = -1.0D;
                        }
                        heightValue /= 1.4D;
                        heightValue /= 2.0D;
                    } else {
                        if (heightValue > 1.0D) {
                            heightValue = 1.0D;
                        }
                        heightValue /= 8.0D;
                    }
                    double variationSum = 0.0D;
                    double rootSum = 0.0D;
                    double weightSum = 0.0D;
                    CelestialBiomeDefinition center = biomeDefinition(biomeSource, profile, x + gridX, z + gridZ);
                    for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                        for (int offsetX = -2; offsetX <= 2; offsetX++) {
                            CelestialBiomeDefinition nearby = biomeDefinition(biomeSource, profile,
                                    x + gridX + offsetX, z + gridZ + offsetZ);
                            double weight = 10.0D / Math.sqrt(offsetX * offsetX + offsetZ * offsetZ + 0.2D)
                                    / (nearby.rootHeight() + 2.0D);
                            if (nearby.rootHeight() > center.rootHeight()) {
                                weight /= 2.0D;
                            }
                            variationSum += nearby.heightVariation() * weight;
                            rootSum += nearby.rootHeight() * weight;
                            weightSum += weight;
                        }
                    }
                    double variation = (variationSum / weightSum) * 0.9D + 0.1D;
                    double baseHeight = ((rootSum / weightSum) * 4.0D - 1.0D) / 8.0D;
                    baseHeight += heightValue * 0.2D;
                    baseHeight = baseHeight * 8.5D / 8.0D;
                    double middle = 8.5D + baseHeight * 4.0D;
                    for (int gridY = 0; gridY < 33; gridY++) {
                        double vertical = (gridY - middle) * 6.0D / variation;
                        if (vertical < 0.0D) {
                            vertical *= 4.0D;
                        }
                        double firstValue = first[terrainIndex] / 512.0D;
                        double secondValue = second[terrainIndex] / 512.0D;
                        double blend = (third[terrainIndex] / 10.0D + 1.0D) / 2.0D;
                        double density = (profile.reclamp() ? lerp(clamp(blend, 0.0D, 1.0D), firstValue, secondValue) : secondValue) - vertical;
                        if (gridY > 29) {
                            double ceiling = (gridY - 29) / 3.0D;
                            density = density * (1.0D - ceiling) - 10.0D * ceiling;
                        }
                        result[terrainIndex++] = density;
                    }
                }
            }
            return result;
        }

        private static CelestialBiomeDefinition biomeDefinition(CelestialBiomeSource source,
                                                                 CelestialTerrainProfile profile, int x, int z) {
            if (source != null) {
                return source.legacyDefinition(x, z);
            }
            return CelestialBiomeDefinition.forProfile(profile)[0];
        }

        private static double clamp(double value, double min, double max) {
            return Math.max(min, Math.min(max, value));
        }
    }

    /** Seed-local equivalent of {@code BiomeGenDunaHills#generateBuffers}. */
    private static final class DunaHillsBands {
        private final byte[] bands = new byte[64];
        private final LegacyNoiseGeneratorPerlin verticalOffset;

        private DunaHillsBands(long seed) {
            Arrays.fill(bands, (byte) 16);
            Random random = new Random(seed);
            this.verticalOffset = new LegacyNoiseGeneratorPerlin(random, 1);

            for (int index = 0; index < 64; index++) {
                index += random.nextInt(5) + 1;
                if (index < 64) {
                    bands[index] = 1;
                }
            }

            int runs = random.nextInt(4) + 2;
            for (int run = 0; run < runs; run++) {
                int length = random.nextInt(3) + 1;
                int start = random.nextInt(64);
                for (int offset = 0; start + offset < 64 && offset < length; offset++) {
                    bands[start + offset] = 4;
                }
            }

            runs = random.nextInt(4) + 2;
            for (int run = 0; run < runs; run++) {
                int length = random.nextInt(3) + 2;
                int start = random.nextInt(64);
                for (int offset = 0; start + offset < 64 && offset < length; offset++) {
                    bands[start + offset] = 12;
                }
            }

            runs = random.nextInt(4) + 2;
            for (int run = 0; run < runs; run++) {
                int length = random.nextInt(3) + 1;
                int start = random.nextInt(64);
                for (int offset = 0; start + offset < 64 && offset < length; offset++) {
                    bands[start + offset] = 14;
                }
            }

            int whiteRuns = random.nextInt(3) + 3;
            int cursor = 0;
            for (int run = 0; run < whiteRuns; run++) {
                cursor += random.nextInt(16) + 4;
                if (cursor >= 64) {
                    continue;
                }
                bands[cursor] = 0;
                if (cursor > 1 && random.nextBoolean()) {
                    bands[cursor - 1] = 8;
                }
                if (cursor < 63 && random.nextBoolean()) {
                    bands[cursor + 1] = 8;
                }
            }
        }

        private int bandAt(int worldX, int y) {
            // The source accidentally supplies X for both simplex coordinates.
            int shift = (int) Math.round(verticalOffset.noise(worldX / 512.0D, worldX / 512.0D) * 2.0D);
            return bands[Math.floorMod(y + shift, 64)] & 255;
        }
    }
}

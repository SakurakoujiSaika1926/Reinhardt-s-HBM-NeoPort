package com.reinhardt.hbm.worldgen.dimension;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reinhardt.hbm.registry.HbmBiomeSources;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * Direct port of the celestial providers' 1.7.10 biome-layer pipelines.
 *
 * <p>The modern biome API samples at quart coordinates, while the old
 * {@code WorldChunkManagerCelestial} sampled block coordinates.  We therefore
 * expand the incoming coordinates back to block coordinates before evaluating
 * the original layer algorithms.  The source has no world-seed constructor in
 * 1.21; {@link CelestialChunkGenerator} binds its world-seed-derived legacy
 * seed before terrain or structure generation starts.</p>
 */
public final class CelestialBiomeSource extends BiomeSource {
    public static final MapCodec<CelestialBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            CelestialTerrainProfile.CODEC.fieldOf("profile").forGetter(CelestialBiomeSource::profile),
            Biome.LIST_CODEC.fieldOf("biomes").forGetter(CelestialBiomeSource::biomes)
    ).apply(instance, CelestialBiomeSource::new));

    private final CelestialTerrainProfile profile;
    private final HolderSet<Biome> biomes;
    private final CelestialBiomeDefinition[] definitions;
    private volatile long boundSeed = Long.MIN_VALUE;
    /**
     * 1.7 kept two deliberately different outputs: the coarse layer drives
     * density/structure viability, while the Voronoi detail layer drives the
     * block-column biome lookup.  Keeping both is important at biome borders.
     */
    private volatile LegacyLayers layers;

    public CelestialBiomeSource(CelestialTerrainProfile profile, HolderSet<Biome> biomes) {
        this.profile = Objects.requireNonNull(profile, "profile");
        this.biomes = Objects.requireNonNull(biomes, "biomes");
        this.definitions = CelestialBiomeDefinition.forProfile(profile);
        if (biomes.size() < definitions.length) {
            throw new IllegalArgumentException("Celestial biome source " + profile.serializedName()
                    + " needs " + definitions.length + " biome entries but received " + biomes.size());
        }
        bindLegacySeed(0L);
    }

    public CelestialTerrainProfile profile() {
        return profile;
    }

    public HolderSet<Biome> biomes() {
        return biomes;
    }

    /** Called by the owning generator once its RandomState is available. */
    public void bindLegacySeed(long seed) {
        if (boundSeed == seed) {
            return;
        }
        synchronized (this) {
            if (boundSeed != seed) {
                LegacyLayers rebuilt = LegacyLayer.build(profile, seed);
                rebuilt.initWorldGenSeed(seed);
                layers = rebuilt;
                boundSeed = seed;
            }
        }
    }

    /** Old WorldChunkManager coordinate semantics, used by the density and surface ports. */
    public int legacyBiomeIndex(int blockX, int blockZ) {
        return layers.terrain().getInts(blockX, blockZ, 1, 1)[0];
    }

    public CelestialBiomeDefinition legacyDefinition(int blockX, int blockZ) {
        int index = legacyBiomeIndex(blockX, blockZ);
        return definitions[Math.floorMod(index, definitions.length)];
    }

    /** Matches WorldChunkManagerCelestial#getBiomeGenAt for surface columns and F3. */
    public int legacyDetailBiomeIndex(int blockX, int blockZ) {
        return layers.detail().getInts(blockX, blockZ, 1, 1)[0];
    }

    public CelestialBiomeDefinition legacyDetailDefinition(int blockX, int blockZ) {
        int index = legacyDetailBiomeIndex(blockX, blockZ);
        return definitions[Math.floorMod(index, definitions.length)];
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return biomes.stream();
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return HbmBiomeSources.CELESTIAL.get();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        return biomes.get(Math.floorMod(legacyDetailBiomeIndex(x << 2, z << 2), biomes.size()));
    }

    private record LegacyLayers(LegacyLayer terrain, LegacyLayer detail) {
        private void initWorldGenSeed(long seed) {
            terrain.initWorldGenSeed(seed);
            detail.initWorldGenSeed(seed);
        }
    }

    private abstract static class LegacyLayer {
        private static final long MULTIPLIER = 6364136223846793005L;
        private static final long ADDEND = 1442695040888963407L;
        static final int RIVER = -2;

        final long baseSeed;
        LegacyLayer parent;
        long worldGenSeed;
        long chunkSeed;

        LegacyLayer(long seed) {
            long mixed = seed;
            mixed = mix(mixed, seed);
            mixed = mix(mixed, seed);
            this.baseSeed = mix(mixed, seed);
        }

        static LegacyLayers build(CelestialTerrainProfile profile, long worldSeed) {
            return switch (profile) {
                case DUNA -> duna(worldSeed);
                case DRES -> dres(worldSeed);
                case EVE -> eve(worldSeed);
                case MINMUS -> minmus(worldSeed);
                case MOHO -> moho(worldSeed);
                case LAYTHE -> laythe(worldSeed);
                case TEKTO -> tekto(worldSeed);
                default -> {
                    LegacyLayer single = new ChoiceLayer(worldSeed, new int[] {0});
                    yield new LegacyLayers(single, single);
                }
            };
        }

        private static LegacyLayers duna(long seed) {
            LegacyLayer biomes = new ChoiceLayer(seed, new int[] {0, 1, 2, 3, 4});
            biomes = new ZoomLayer(2000L, biomes, true);
            biomes = new ZoomLayer(2001L, biomes, false);
            biomes = new DiversifyLayer(1000L, biomes, 2, new int[] {0, 1, 2, 3, 4});
            biomes = new ZoomLayer(1000L, biomes, false);
            biomes = new DiversifyLayer(1001L, biomes, 2, new int[] {0, 1, 2, 3, 4});
            biomes = new ZoomLayer(1001L, biomes, false);
            // GenLayerDunaLowlands only reassigns its current value, so it is a
            // literal no-op in the original output and intentionally omitted.
            biomes = new ZoomLayer(1003L, biomes, false);
            biomes = new SmoothLayer(700L, biomes);
            biomes = new ZoomLayer(1005L, biomes, false);
            biomes = new SmoothLayer(703L, biomes);
            biomes = new ZoomLayer(1000L, biomes, true);
            biomes = new SmoothLayer(705L, biomes);
            biomes = new ZoomLayer(1001L, biomes, true);
            biomes = new ZoomLayer(1006L, biomes, false);
            // The source constructs its detail layer before river mixing.
            LegacyLayer detail = new VoronoiLayer(10L, biomes);
            LegacyLayer rivers = new ZoomLayer(1000L, biomes, false);
            rivers = new RiverLayer(1004L, rivers);
            rivers = new ZoomLayer(105L, rivers, false);
            return new LegacyLayers(new RiverMixLayer(100L, biomes, rivers, 5, -1), detail);
        }

        private static LegacyLayers dres(long seed) {
            LegacyLayer biomes = new ChoiceLayer(seed, new int[] {0, 1});
            biomes = new ZoomLayer(2000L, biomes, true);
            biomes = new ZoomLayer(2001L, biomes, false);
            biomes = new DiversifyLayer(1000L, biomes, 2, new int[] {0, 1});
            biomes = new ZoomLayer(1000L, biomes, false);
            biomes = new DiversifyLayer(1001L, biomes, 2, new int[] {0, 1});
            biomes = new ZoomLayer(1001L, biomes, false);
            biomes = new ZoomLayer(1003L, biomes, false);
            biomes = new SmoothLayer(700L, biomes);
            biomes = new ZoomLayer(1006L, biomes, false);
            return new LegacyLayers(biomes, new VoronoiLayer(10L, biomes));
        }

        private static LegacyLayers eve(long seed) {
            LegacyLayer biomes = new RareChoiceLayer(seed, new int[] {0, 1, 2}, 20, new int[] {3});
            for (int i = 0; i < 6; i++) {
                biomes = new ZoomLayer(1000L + i, biomes, false);
            }
            LegacyLayer rivers = new ZoomLayer(1000L, biomes, false);
            rivers = new RiverLayer(1001L, rivers);
            rivers = new SmoothLayer(1000L, rivers);
            LegacyLayer terrain = new RiverMixLayer(100L, new SmoothLayer(1000L, biomes), rivers, 4, 1);
            return new LegacyLayers(terrain, new VoronoiLayer(10L, terrain));
        }

        private static LegacyLayers minmus(long seed) {
            LegacyLayer biomes = new ChoiceLayer(seed, new int[] {0, 1});
            biomes = new ZoomLayer(2000L, biomes, true);
            biomes = new ZoomLayer(2001L, biomes, false);
            biomes = new DiversifyLayer(1000L, biomes, 2, new int[] {1, 0});
            biomes = new ZoomLayer(1000L, biomes, false);
            biomes = new DiversifyLayer(1001L, biomes, 2, new int[] {1, 0});
            biomes = new ZoomLayer(1001L, biomes, false);
            biomes = new ZoomLayer(1003L, biomes, false);
            biomes = new SmoothLayer(700L, biomes);
            LegacyLayer terrain = new ZoomLayer(1006L, biomes, false);
            return new LegacyLayers(terrain, new VoronoiLayer(10L, terrain));
        }

        private static LegacyLayers moho(long seed) {
            LegacyLayer biomes = new ChoiceLayer(seed, new int[] {0, 0, 2});
            biomes = new ZoomLayer(2000L, biomes, true);
            biomes = new DiversifyLayer(1234L, biomes, 6, new int[] {1});
            biomes = new ZoomLayer(2001L, biomes, false);
            biomes = new PlateauLayer(9944L, biomes);
            biomes = new ZoomLayer(1006L, biomes, false);
            biomes = new SmoothLayer(700L, biomes);
            biomes = new ZoomLayer(1000L, biomes, false);
            biomes = new ZoomLayer(107L, biomes, false);
            // Like Duna, Moho's Voronoi source is taken before its river mix.
            LegacyLayer detail = new VoronoiLayer(10L, biomes);
            LegacyLayer rivers = new RiverLayer(1004L, biomes);
            rivers = new ZoomLayer(105L, rivers, false);
            rivers = new ZoomLayer(106L, rivers, false);
            return new LegacyLayers(new RiverMixLayer(100L, biomes, rivers, 4, -1), detail);
        }

        private static LegacyLayers laythe(long seed) {
            LegacyLayer biomes = new ChoiceLayer(seed, new int[] {0, 1, 3});
            biomes = new LaythePolarLayer(1000L, biomes);
            biomes = new ZoomLayer(1040L, biomes, false);
            biomes = new ZoomLayer(1000L, biomes, false);
            biomes = new LaythePolarLayer(1300L, biomes);
            biomes = new DiversifyLayer(1000L, biomes, 2, new int[] {0, 1, 3});
            biomes = new LaytheOceanLayer(56000L, biomes, 0);
            biomes = new LaytheIslandLayer(200L, biomes);
            biomes = new ZoomLayer(1200L, biomes, false);
            biomes = new ZoomLayer(1001L, biomes, false);
            biomes = new LaytheOceanLayer(4000L, biomes, 0);
            biomes = new LaytheOceanLayer(4001L, biomes, 3);
            biomes = new ZoomLayer(1003L, biomes, false);
            biomes = new LaytheOceanLayer(4342L, biomes, 3);
            biomes = new SmoothLayer(700L, biomes);
            LegacyLayer terrain = new ZoomLayer(1006L, biomes, false);
            return new LegacyLayers(terrain, new VoronoiLayer(10L, terrain));
        }

        private static LegacyLayers tekto(long seed) {
            LegacyLayer biomes = new ChoiceLayer(seed, new int[] {0, 1, 3, 4});
            for (int i = 0; i < 6; i++) {
                biomes = new ZoomLayer(1000L + i, biomes, false);
            }
            LegacyLayer rivers = new ZoomLayer(1000L, biomes, false);
            rivers = new RiverLayer(1001L, rivers);
            rivers = new SmoothLayer(1000L, rivers);
            LegacyLayer terrain = new RiverMixLayer(100L, new SmoothLayer(1000L, biomes), rivers, 2, 0);
            return new LegacyLayers(terrain, new VoronoiLayer(10L, terrain));
        }

        void initWorldGenSeed(long seed) {
            if (parent != null) {
                parent.initWorldGenSeed(seed);
            }
            worldGenSeed = seed;
            worldGenSeed = mix(worldGenSeed, baseSeed);
            worldGenSeed = mix(worldGenSeed, baseSeed);
            worldGenSeed = mix(worldGenSeed, baseSeed);
        }

        void initChunkSeed(long x, long z) {
            chunkSeed = worldGenSeed;
            chunkSeed = mix(chunkSeed, x);
            chunkSeed = mix(chunkSeed, z);
            chunkSeed = mix(chunkSeed, x);
            chunkSeed = mix(chunkSeed, z);
        }

        int nextInt(int bound) {
            int value = (int) ((chunkSeed >> 24) % bound);
            if (value < 0) {
                value += bound;
            }
            chunkSeed = mix(chunkSeed, worldGenSeed);
            return value;
        }

        int selectRandom(int first, int second) {
            return nextInt(2) == 0 ? first : second;
        }

        int selectModeOrRandom(int a, int b, int c, int d) {
            if (b == c && c == d) return b;
            if (a == b && a == c) return a;
            if (a == b && a == d) return a;
            if (a == c && a == d) return a;
            if (a == b && c != d) return a;
            if (a == c && b != d) return a;
            if (a == d && b != c) return a;
            if (b == c && a != d) return b;
            if (b == d && a != c) return b;
            if (c == d && a != b) return c;
            return switch (nextInt(4)) {
                case 0 -> a;
                case 1 -> b;
                case 2 -> c;
                default -> d;
            };
        }

        abstract int[] getInts(int x, int z, int width, int height);

        private static long mix(long value, long salt) {
            return value * MULTIPLIER + ADDEND + salt;
        }
    }

    private static final class ChoiceLayer extends LegacyLayer {
        private final int[] choices;

        private ChoiceLayer(long seed, int[] choices) {
            super(seed);
            this.choices = choices;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    initChunkSeed(x + dx, z + dz);
                    result[dx + dz * width] = choices[nextInt(choices.length)];
                }
            }
            return result;
        }
    }

    /** Literal 1.7.10 GenLayerVoronoiZoom port used by biomeDetailLayer. */
    private static final class VoronoiLayer extends LegacyLayer {
        private VoronoiLayer(long seed, LegacyLayer parent) {
            super(seed);
            this.parent = parent;
        }

        @Override
        int[] getInts(int areaX, int areaZ, int width, int height) {
            areaX -= 2;
            areaZ -= 2;
            int parentX = areaX >> 2;
            int parentZ = areaZ >> 2;
            int parentWidth = (width >> 2) + 2;
            int parentHeight = (height >> 2) + 2;
            int[] input = parent.getInts(parentX, parentZ, parentWidth, parentHeight);
            int expandedWidth = (parentWidth - 1) << 2;
            int expandedHeight = (parentHeight - 1) << 2;
            int[] expanded = new int[expandedWidth * expandedHeight];

            for (int dz = 0; dz < parentHeight - 1; dz++) {
                int northWest = input[dz * parentWidth];
                int southWest = input[(dz + 1) * parentWidth];
                for (int dx = 0; dx < parentWidth - 1; dx++) {
                    initChunkSeed((long) (dx + parentX) << 2, (long) (dz + parentZ) << 2);
                    double northWestX = jitter();
                    double northWestZ = jitter();
                    initChunkSeed((long) (dx + parentX + 1) << 2, (long) (dz + parentZ) << 2);
                    double northEastX = jitter() + 4.0D;
                    double northEastZ = jitter();
                    initChunkSeed((long) (dx + parentX) << 2, (long) (dz + parentZ + 1) << 2);
                    double southWestX = jitter();
                    double southWestZ = jitter() + 4.0D;
                    initChunkSeed((long) (dx + parentX + 1) << 2, (long) (dz + parentZ + 1) << 2);
                    double southEastX = jitter() + 4.0D;
                    double southEastZ = jitter() + 4.0D;
                    int northEast = input[dx + 1 + dz * parentWidth] & 255;
                    int southEast = input[dx + 1 + (dz + 1) * parentWidth] & 255;

                    for (int localZ = 0; localZ < 4; localZ++) {
                        int out = ((dz << 2) + localZ) * expandedWidth + (dx << 2);
                        for (int localX = 0; localX < 4; localX++) {
                            double distanceNorthWest = squared(localZ - northWestZ) + squared(localX - northWestX);
                            double distanceNorthEast = squared(localZ - northEastZ) + squared(localX - northEastX);
                            double distanceSouthWest = squared(localZ - southWestZ) + squared(localX - southWestX);
                            double distanceSouthEast = squared(localZ - southEastZ) + squared(localX - southEastX);
                            if (distanceNorthWest < distanceNorthEast && distanceNorthWest < distanceSouthWest
                                    && distanceNorthWest < distanceSouthEast) {
                                expanded[out++] = northWest;
                            } else if (distanceNorthEast < distanceNorthWest && distanceNorthEast < distanceSouthWest
                                    && distanceNorthEast < distanceSouthEast) {
                                expanded[out++] = northEast;
                            } else if (distanceSouthWest < distanceNorthWest && distanceSouthWest < distanceNorthEast
                                    && distanceSouthWest < distanceSouthEast) {
                                expanded[out++] = southWest;
                            } else {
                                expanded[out++] = southEast;
                            }
                        }
                    }
                    northWest = northEast;
                    southWest = southEast;
                }
            }

            int[] result = new int[width * height];
            int offsetX = areaX & 3;
            int offsetZ = areaZ & 3;
            for (int dz = 0; dz < height; dz++) {
                System.arraycopy(expanded, (dz + offsetZ) * expandedWidth + offsetX,
                        result, dz * width, width);
            }
            return result;
        }

        private double jitter() {
            return ((double) nextInt(1024) / 1024.0D - .5D) * 3.6D;
        }

        private static double squared(double value) {
            return value * value;
        }
    }

    private static final class RareChoiceLayer extends LegacyLayer {
        private final int[] choices;
        private final int chance;
        private final int[] rareChoices;

        private RareChoiceLayer(long seed, int[] choices, int chance, int[] rareChoices) {
            super(seed);
            this.choices = choices;
            this.chance = chance;
            this.rareChoices = rareChoices;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    initChunkSeed(x + dx, z + dz);
                    result[dx + dz * width] = nextInt(chance) == 0
                            ? rareChoices[nextInt(rareChoices.length)]
                            : choices[nextInt(choices.length)];
                }
            }
            return result;
        }
    }

    private static final class DiversifyLayer extends LegacyLayer {
        private final int chance;
        private final int[] choices;

        private DiversifyLayer(long seed, LegacyLayer parent, int chance, int[] choices) {
            super(seed);
            this.parent = parent;
            this.chance = chance;
            this.choices = choices;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int[] input = parent.getInts(x, z, width, height);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int index = dx + dz * width;
                    initChunkSeed(x + dx, z + dz);
                    result[index] = nextInt(chance) == 0 ? choices[nextInt(choices.length)] : input[index];
                }
            }
            return result;
        }
    }

    private static final class ZoomLayer extends LegacyLayer {
        private final boolean fuzzy;

        private ZoomLayer(long seed, LegacyLayer parent, boolean fuzzy) {
            super(seed);
            this.parent = parent;
            this.fuzzy = fuzzy;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentX = x >> 1;
            int parentZ = z >> 1;
            int parentWidth = (width >> 1) + 2;
            int parentHeight = (height >> 1) + 2;
            int[] input = parent.getInts(parentX, parentZ, parentWidth, parentHeight);
            int outputWidth = (parentWidth - 1) << 1;
            int outputHeight = (parentHeight - 1) << 1;
            int[] expanded = new int[outputWidth * outputHeight];

            for (int dz = 0; dz < parentHeight - 1; dz++) {
                int northWest = input[dz * parentWidth];
                int southWest = input[(dz + 1) * parentWidth];
                for (int dx = 0; dx < parentWidth - 1; dx++) {
                    initChunkSeed((long) (dx + parentX) << 1, (long) (dz + parentZ) << 1);
                    int northEast = input[dx + 1 + dz * parentWidth];
                    int southEast = input[dx + 1 + (dz + 1) * parentWidth];
                    int out = (dx << 1) + (dz << 1) * outputWidth;
                    expanded[out] = northWest;
                    expanded[out + outputWidth] = selectRandom(northWest, southWest);
                    expanded[out + 1] = selectRandom(northWest, northEast);
                    expanded[out + outputWidth + 1] = fuzzy
                            ? switch (nextInt(4)) {
                                case 0 -> northWest;
                                case 1 -> northEast;
                                case 2 -> southWest;
                                default -> southEast;
                            }
                            : selectModeOrRandom(northWest, northEast, southWest, southEast);
                    northWest = northEast;
                    southWest = southEast;
                }
            }

            int[] result = new int[width * height];
            int sourceOffsetX = x & 1;
            int sourceOffsetZ = z & 1;
            for (int dz = 0; dz < height; dz++) {
                System.arraycopy(expanded, (dz + sourceOffsetZ) * outputWidth + sourceOffsetX,
                        result, dz * width, width);
            }
            return result;
        }
    }

    private static final class SmoothLayer extends LegacyLayer {
        private SmoothLayer(long seed, LegacyLayer parent) {
            super(seed);
            this.parent = parent;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentWidth = width + 2;
            int[] input = parent.getInts(x - 1, z - 1, parentWidth, height + 2);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int north = input[dx + 1 + dz * parentWidth];
                    int south = input[dx + 1 + (dz + 2) * parentWidth];
                    int west = input[dx + (dz + 1) * parentWidth];
                    int east = input[dx + 2 + (dz + 1) * parentWidth];
                    int center = input[dx + 1 + (dz + 1) * parentWidth];
                    initChunkSeed(x + dx, z + dz);
                    if (north == south && west == east) {
                        center = nextInt(2) == 0 ? north : west;
                    } else {
                        if (north == south) center = north;
                        if (west == east) center = west;
                    }
                    result[dx + dz * width] = center;
                }
            }
            return result;
        }
    }

    private static final class RiverLayer extends LegacyLayer {
        private RiverLayer(long seed, LegacyLayer parent) {
            super(seed);
            this.parent = parent;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentWidth = width + 2;
            int[] input = parent.getInts(x - 1, z - 1, parentWidth, height + 2);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int north = filter(input[dx + 1 + dz * parentWidth]);
                    int east = filter(input[dx + 2 + (dz + 1) * parentWidth]);
                    int west = filter(input[dx + (dz + 1) * parentWidth]);
                    int south = filter(input[dx + 1 + (dz + 2) * parentWidth]);
                    int center = filter(input[dx + 1 + (dz + 1) * parentWidth]);
                    result[dx + dz * width] = center == north && center == east && center == west && center == south
                            ? -1 : RIVER;
                }
            }
            return result;
        }

        private static int filter(int value) {
            return value >= 2 ? 2 + (value & 1) : value;
        }
    }

    private static final class RiverMixLayer extends LegacyLayer {
        private final LegacyLayer river;
        private final int riverBiome;
        private final int protectedBiome;

        private RiverMixLayer(long seed, LegacyLayer parent, LegacyLayer river, int riverBiome, int protectedBiome) {
            super(seed);
            this.parent = parent;
            this.river = river;
            this.riverBiome = riverBiome;
            this.protectedBiome = protectedBiome;
        }

        @Override
        void initWorldGenSeed(long seed) {
            parent.initWorldGenSeed(seed);
            river.initWorldGenSeed(seed);
            super.initWorldGenSeed(seed);
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int[] input = parent.getInts(x, z, width, height);
            int[] rivers = river.getInts(x, z, width, height);
            int[] result = new int[width * height];
            for (int i = 0; i < result.length; i++) {
                result[i] = input[i] != protectedBiome && rivers[i] == RIVER ? riverBiome : input[i];
            }
            return result;
        }
    }

    private static final class PlateauLayer extends LegacyLayer {
        private PlateauLayer(long seed, LegacyLayer parent) {
            super(seed);
            this.parent = parent;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentWidth = width + 2;
            int[] input = parent.getInts(x - 1, z - 1, parentWidth, height + 2);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int north = input[dx + 1 + dz * parentWidth];
                    int east = input[dx + 2 + (dz + 1) * parentWidth];
                    int west = input[dx + (dz + 1) * parentWidth];
                    int south = input[dx + 1 + (dz + 2) * parentWidth];
                    int center = input[dx + 1 + (dz + 1) * parentWidth];
                    initChunkSeed(x + dx, z + dz);
                    if (center == 0 && plateauNeighbour(north) && plateauNeighbour(east)
                            && plateauNeighbour(west) && plateauNeighbour(south)) {
                        center = 3;
                    }
                    result[dx + dz * width] = center;
                }
            }
            return result;
        }

        private static boolean plateauNeighbour(int value) {
            return value == 0 || value == 3;
        }
    }

    private static final class LaythePolarLayer extends LegacyLayer {
        private LaythePolarLayer(long seed, LegacyLayer parent) {
            super(seed);
            this.parent = parent;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentWidth = width + 2;
            int[] input = parent.getInts(x - 1, z - 1, parentWidth, height + 2);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int northWest = input[dx + dz * parentWidth];
                    int northEast = input[dx + 2 + dz * parentWidth];
                    int southWest = input[dx + (dz + 2) * parentWidth];
                    int southEast = input[dx + 2 + (dz + 2) * parentWidth];
                    int center = input[dx + 1 + (dz + 1) * parentWidth];
                    initChunkSeed(x + dx, z + dz);
                    result[dx + dz * width] = center == 1 && northWest == 1 && northEast == 1
                            && southWest == 1 && southEast == 1 ? 2 : center;
                }
            }
            return result;
        }
    }

    private static final class LaytheOceanLayer extends LegacyLayer {
        private final int target;

        private LaytheOceanLayer(long seed, LegacyLayer parent, int target) {
            super(seed);
            this.parent = parent;
            this.target = target;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentWidth = width + 2;
            int[] input = parent.getInts(x - 1, z - 1, parentWidth, height + 2);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int north = input[dx + 1 + dz * parentWidth];
                    int east = input[dx + 2 + (dz + 1) * parentWidth];
                    int west = input[dx + (dz + 1) * parentWidth];
                    int south = input[dx + 1 + (dz + 2) * parentWidth];
                    int center = input[dx + 1 + (dz + 1) * parentWidth];
                    initChunkSeed(x + dx, z + dz);
                    if (center == 1 && (north == target || east == target || west == target || south == target)) {
                        center = 3;
                    }
                    result[dx + dz * width] = center;
                }
            }
            return result;
        }
    }

    private static final class LaytheIslandLayer extends LegacyLayer {
        private LaytheIslandLayer(long seed, LegacyLayer parent) {
            super(seed);
            this.parent = parent;
        }

        @Override
        int[] getInts(int x, int z, int width, int height) {
            int parentWidth = width + 2;
            int[] input = parent.getInts(x - 1, z - 1, parentWidth, height + 2);
            int[] result = new int[width * height];
            for (int dz = 0; dz < height; dz++) {
                for (int dx = 0; dx < width; dx++) {
                    int north = input[dx + 1 + dz * parentWidth];
                    int east = input[dx + 2 + (dz + 1) * parentWidth];
                    int west = input[dx + (dz + 1) * parentWidth];
                    int south = input[dx + 1 + (dz + 2) * parentWidth];
                    int center = input[dx + 1 + (dz + 1) * parentWidth];
                    initChunkSeed(x + dx, z + dz);
                    if (center == 3) {
                        boolean touchesIsland = north == 0 || east == 0 || west == 0 || south == 0;
                        if (!(touchesIsland && nextInt(50) == 0)) {
                            center = 1;
                        }
                    } else if (center == 0 && nextInt(3) == 0) {
                        center = 3;
                    }
                    result[dx + dz * width] = center;
                }
            }
            return result;
        }
    }
}

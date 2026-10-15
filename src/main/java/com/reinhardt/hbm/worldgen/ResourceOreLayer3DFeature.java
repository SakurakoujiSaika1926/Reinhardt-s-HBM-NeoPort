package com.reinhardt.hbm.worldgen;

import com.mojang.serialization.Codec;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Port of HBM 1.7.10 {@code OreLayer3D} for the hematite,
 * bauxite and malachite deposits.  These are broad noise layers, not vanilla
 * ore veins; keep the per-layer constants and legacy construction-order noise
 * ids instead of folding them into the generic ore JSON pipeline.
 */
public final class ResourceOreLayer3DFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS;

    private final Supplier<? extends Block> resource;
    private final double scaleH;
    private final double scaleV;
    private final double threshold;
    private final BooleanSupplier enabled;
    private final IntSupplier legacyId;
    private volatile CachedNoise cachedNoise;

    public static ResourceOreLayer3DFeature hematite() {
        return new ResourceOreLayer3DFeature(
                HbmBlocks.STONE_RESOURCE_HEMATITE,
                0.04D,
                0.25D,
                230.0D,
                () -> HbmConfig.ENABLE_HEMATITE_DEPOSITS.get(),
                () -> 0
        );
    }

    public static ResourceOreLayer3DFeature bauxite() {
        return new ResourceOreLayer3DFeature(
                HbmBlocks.STONE_RESOURCE_BAUXITE,
                0.03D,
                0.15D,
                300.0D,
                () -> HbmConfig.ENABLE_BAUXITE_DEPOSITS.get(),
                () -> HbmConfig.ENABLE_HEMATITE_DEPOSITS.get() ? 1 : 0
        );
    }

    public static ResourceOreLayer3DFeature malachite() {
        return new ResourceOreLayer3DFeature(
                HbmBlocks.STONE_RESOURCE_MALACHITE,
                0.1D,
                0.15D,
                275.0D,
                () -> HbmConfig.ENABLE_MALACHITE_DEPOSITS.get(),
                () -> (HbmConfig.ENABLE_HEMATITE_DEPOSITS.get() ? 1 : 0)
                        + (HbmConfig.ENABLE_BAUXITE_DEPOSITS.get() ? 1 : 0)
        );
    }

    private ResourceOreLayer3DFeature(Supplier<? extends Block> resource, double scaleH, double scaleV, double threshold,
                                      BooleanSupplier enabled, IntSupplier legacyId) {
        super(NoneFeatureConfiguration.CODEC);
        this.resource = resource;
        this.scaleH = scaleH;
        this.scaleV = scaleV;
        this.threshold = threshold;
        this.enabled = enabled;
        this.legacyId = legacyId;
    }

    public ResourceOreLayer3DFeature(Codec<NoneFeatureConfiguration> codec, Supplier<? extends Block> resource, double scaleH,
                                     double scaleV, double threshold, BooleanSupplier enabled,
                                     IntSupplier legacyId) {
        super(codec);
        this.resource = resource;
        this.scaleH = scaleH;
        this.scaleV = scaleV;
        this.threshold = threshold;
        this.enabled = enabled;
        this.legacyId = legacyId;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!this.enabled.getAsBoolean()) {
            return false;
        }
        if (context.level().getLevel() != null && context.level().getLevel().dimension() != Level.OVERWORLD) {
            return false;
        }

        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        int chunkX = origin.getX() & ~15;
        int chunkZ = origin.getZ() & ~15;
        int id = this.legacyId.getAsInt();
        NoiseBundle noise = this.noiseFor(level.getSeed(), id);
        double[][] cacheX = new double[16][65];
        double[][] cacheZ = new double[16][65];

        for (int o = 0; o < 16; o++) {
            for (int y = 64; y > 5; y--) {
                cacheX[o][y] = noise.x().noise(y * this.scaleV, (chunkZ + 8 + o) * this.scaleH);
                cacheZ[o][y] = noise.z().noise((chunkX + 8 + o) * this.scaleH, y * this.scaleV);
            }
        }

        BlockState resource = this.resource.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;

        for (int ox = 0; ox < 16; ox++) {
            int x = chunkX + 8 + ox;

            for (int oz = 0; oz < 16; oz++) {
                int z = chunkZ + 8 + oz;
                double ny = noise.y().noise(x * this.scaleH, z * this.scaleH);

                for (int y = 64; y > 5; y--) {
                    if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    double nx = cacheX[oz][y];
                    // 1.7.10 computed cacheZ but used cacheX here; keep the effective old output.
                    double nz = cacheX[ox][y];

                    if (nx * ny * nz <= this.threshold) {
                        continue;
                    }

                    pos.set(x, y, z);
                    if (level.getBlockState(pos).is(Blocks.STONE)) {
                        level.setBlock(pos, resource, SET_FLAGS);
                        placed = true;
                    }
                }
            }
        }

        return placed;
    }

    private NoiseBundle noiseFor(long worldSeed, int id) {
        CachedNoise current = this.cachedNoise;
        if (current != null && current.worldSeed() == worldSeed && current.legacyId() == id) {
            return current.noise();
        }

        synchronized (this) {
            current = this.cachedNoise;
            if (current == null || current.worldSeed() != worldSeed || current.legacyId() != id) {
                NoiseBundle noise = new NoiseBundle(
                            new LegacyNoiseGeneratorPerlin(new Random(worldSeed + 101L + id), 4),
                            new LegacyNoiseGeneratorPerlin(new Random(worldSeed + 102L + id), 4),
                            new LegacyNoiseGeneratorPerlin(new Random(worldSeed + 103L + id), 4)
                );
                current = new CachedNoise(worldSeed, id, noise);
                this.cachedNoise = current;
            }
            return current.noise();
        }
    }

    private record NoiseBundle(LegacyNoiseGeneratorPerlin x, LegacyNoiseGeneratorPerlin y,
                               LegacyNoiseGeneratorPerlin z) {
    }

    private record CachedNoise(long worldSeed, int legacyId, NoiseBundle noise) {
    }
}

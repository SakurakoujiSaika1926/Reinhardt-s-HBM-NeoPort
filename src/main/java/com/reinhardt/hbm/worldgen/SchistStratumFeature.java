package com.reinhardt.hbm.worldgen;

import com.mojang.serialization.Codec;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.Random;

public class SchistStratumFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final double SCALE = 0.01D;
    private static final int THRESHOLD = 5;

    private static final OreEntry[] ORES = {
            new OreEntry(25, 6, HbmBlocks.ORE_GNEISS_IRON),
            new OreEntry(10, 6, HbmBlocks.ORE_GNEISS_GOLD),
            new OreEntry(21, 6, HbmBlocks.ORE_GNEISS_URANIUM),
            new OreEntry(36, 6, HbmBlocks.ORE_GNEISS_COPPER),
            new OreEntry(6, 6, HbmBlocks.ORE_GNEISS_ASBESTOS),
            new OreEntry(6, 6, HbmBlocks.ORE_GNEISS_LITHIUM),
            new OreEntry(6, 6, HbmBlocks.ORE_GNEISS_RARE),
            new OreEntry(15, 10, HbmBlocks.ORE_GNEISS_GAS)
    };
    private volatile CachedNoise cachedNoise;

    public SchistStratumFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    public SchistStratumFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (context.level().getLevel() != null && context.level().getLevel().dimension() != Level.OVERWORLD) {
            return false;
        }
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        int chunkX = origin.getX() & ~15;
        int chunkZ = origin.getZ() & ~15;
        LegacyNoiseGeneratorPerlin noise = this.noiseFor(level.getSeed());
        boolean placed = generateStratum(level, noise, chunkX, chunkZ);
        for (OreEntry ore : ORES) {
            placed |= generateOre(level, random, chunkX, chunkZ, ore);
        }
        return placed;
    }

    private static boolean generateStratum(WorldGenLevel level, LegacyNoiseGeneratorPerlin noise, int chunkX, int chunkZ) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int x = chunkX + 8; x < chunkX + 24; x++) {
            for (int z = chunkZ + 8; z < chunkZ + 24; z++) {
                double n = noise.noise(x * SCALE, z * SCALE);
                if (n <= THRESHOLD) {
                    continue;
                }
                int range = (int) ((n - THRESHOLD) * 3.0D);
                if (range > 4) {
                    range = 8 - range;
                }
                if (range < 0) {
                    continue;
                }
                for (int y = 30 - range; y <= 30 + range; y++) {
                    if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    pos.set(x, y, z);
                    BlockState target = level.getBlockState(pos);
                    if (target.is(BlockTags.STONE_ORE_REPLACEABLES)) {
                        level.setBlock(pos, HbmBlocks.STONE_GNEISS.get().defaultBlockState(), SET_FLAGS);
                        placed = true;
                    }
                }
            }
        }
        return placed;
    }

    private static boolean generateOre(WorldGenLevel level, RandomSource random, int chunkX, int chunkZ, OreEntry ore) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int i = 0; i < ore.veinCount; i++) {
            int centerX = chunkX + random.nextInt(16);
            int centerY = 30 + random.nextInt(10);
            int centerZ = chunkZ + random.nextInt(16);
            placed |= generateMinable(level, random, pos, centerX, centerY, centerZ, ore.amount, ore.block.get());
        }
        return placed;
    }

    private static boolean generateMinable(WorldGenLevel level, RandomSource random, BlockPos.MutableBlockPos pos,
                                           int centerX, int centerY, int centerZ, int amount, Block ore) {
        float angle = random.nextFloat() * (float) Math.PI;
        double startX = centerX + 8.0D + Mth.sin(angle) * amount / 8.0F;
        double endX = centerX + 8.0D - Mth.sin(angle) * amount / 8.0F;
        double startZ = centerZ + 8.0D + Mth.cos(angle) * amount / 8.0F;
        double endZ = centerZ + 8.0D - Mth.cos(angle) * amount / 8.0F;
        double startY = centerY + random.nextInt(3) - 2;
        double endY = centerY + random.nextInt(3) - 2;
        boolean placed = false;

        for (int i = 0; i <= amount; i++) {
            double x = startX + (endX - startX) * i / amount;
            double y = startY + (endY - startY) * i / amount;
            double z = startZ + (endZ - startZ) * i / amount;
            double radiusRand = random.nextDouble() * amount / 16.0D;
            double horizontal = (Mth.sin(i * (float) Math.PI / amount) + 1.0F) * radiusRand + 1.0D;
            double vertical = (Mth.sin(i * (float) Math.PI / amount) + 1.0F) * radiusRand + 1.0D;
            int minX = Mth.floor(x - horizontal / 2.0D);
            int minY = Mth.floor(y - vertical / 2.0D);
            int minZ = Mth.floor(z - horizontal / 2.0D);
            int maxX = Mth.floor(x + horizontal / 2.0D);
            int maxY = Mth.floor(y + vertical / 2.0D);
            int maxZ = Mth.floor(z + horizontal / 2.0D);

            for (int px = minX; px <= maxX; px++) {
                double dx = (px + 0.5D - x) / (horizontal / 2.0D);
                if (dx * dx >= 1.0D) {
                    continue;
                }
                for (int py = minY; py <= maxY; py++) {
                    if (py < level.getMinBuildHeight() || py >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    double dy = (py + 0.5D - y) / (vertical / 2.0D);
                    if (dx * dx + dy * dy >= 1.0D) {
                        continue;
                    }
                    for (int pz = minZ; pz <= maxZ; pz++) {
                        double dz = (pz + 0.5D - z) / (horizontal / 2.0D);
                        if (dx * dx + dy * dy + dz * dz >= 1.0D) {
                            continue;
                        }
                        pos.set(px, py, pz);
                        if (level.getBlockState(pos).is(HbmBlocks.STONE_GNEISS.get())) {
                            level.setBlock(pos, ore.defaultBlockState(), SET_FLAGS);
                            placed = true;
                        }
                    }
                }
            }
        }
        return placed;
    }

    private record OreEntry(int veinCount, int amount, net.neoforged.neoforge.registries.DeferredBlock<Block> block) {
    }

    private LegacyNoiseGeneratorPerlin noiseFor(long worldSeed) {
        CachedNoise current = this.cachedNoise;
        if (current != null && current.worldSeed() == worldSeed) {
            return current.noise();
        }

        synchronized (this) {
            current = this.cachedNoise;
            if (current == null || current.worldSeed() != worldSeed) {
                current = new CachedNoise(worldSeed, new LegacyNoiseGeneratorPerlin(new Random(worldSeed), 4));
                this.cachedNoise = current;
            }
            return current.noise();
        }
    }

    private record CachedNoise(long worldSeed, LegacyNoiseGeneratorPerlin noise) {
    }
}

package com.reinhardt.hbm.worldgen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runtime crater-biome conversion and radiation from the latest 1.7.10
 * {@code EntityFalloutRain}/{@code BiomeGenCraterBase} implementation.
 * Modern biome containers use quart coordinates, so every vertical quart in
 * a converted column is replaced and the changed chunk is explicitly synced.
 */
public final class CraterBiomeEffects {
    public static final ResourceKey<Biome> CRATER = key("crater");
    public static final ResourceKey<Biome> CRATER_INNER = key("crater_inner");
    public static final ResourceKey<Biome> CRATER_OUTER = key("crater_outer");

    private CraterBiomeEffects() {
    }

    public static void applyToChunk(ServerLevel level, LevelChunk chunk, BlockPos center,
                                    int scale, boolean outerChunk) {
        if (!craterBiomesEnabled() || scale < 25) {
            return;
        }

        var biomeRegistry = level.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> crater = biomeRegistry.getHolderOrThrow(CRATER);
        Holder<Biome> inner = biomeRegistry.getHolderOrThrow(CRATER_INNER);
        Holder<Biome> outer = biomeRegistry.getHolderOrThrow(CRATER_OUTER);
        AtomicBoolean changed = new AtomicBoolean();

        chunk.fillBiomesFromNoise((quartX, quartY, quartZ, sampler) -> {
            Holder<Biome> original = chunk.getNoiseBiome(quartX, quartY, quartZ);
            double distance = Math.hypot(
                    QuartPos.toBlock(quartX) - (center.getX() + 0.5D),
                    QuartPos.toBlock(quartZ) - (center.getZ() + 0.5D));
            if (outerChunk && distance > scale) {
                return original;
            }

            double percent = distance * 100.0D / scale;
            Holder<Biome> replacement = selectBiome(original, inner, crater, outer, scale, percent);
            if (!replacement.equals(original)) {
                changed.set(true);
            }
            return replacement;
        }, level.getChunkSource().randomState().sampler());

        if (changed.get()) {
            chunk.setUnsaved(true);
            level.getChunkSource().chunkMap.resendBiomesForChunks(List.of(chunk));
        }
    }

    public static double radiationPerSecond(LivingEntity living) {
        if (!craterBiomesEnabled()) {
            return 0.0D;
        }
        Holder<Biome> biome = living.level().getBiome(living.blockPosition());
        double radiation;
        if (biome.is(CRATER_INNER)) {
            radiation = configDouble(HbmConfig.CRATER_INNER_BIOME_RADIATION, 25.0D);
        } else if (biome.is(CRATER)) {
            radiation = configDouble(HbmConfig.CRATER_BIOME_RADIATION, 5.0D);
        } else if (biome.is(CRATER_OUTER)) {
            radiation = configDouble(HbmConfig.CRATER_OUTER_BIOME_RADIATION, 0.5D);
        } else {
            return 0.0D;
        }
        if (living.isInWaterRainOrBubble()) {
            radiation *= configDouble(HbmConfig.CRATER_BIOME_WATER_MULTIPLIER, 5.0D);
        }
        return radiation;
    }

    private static Holder<Biome> selectBiome(Holder<Biome> original,
                                              Holder<Biome> inner,
                                              Holder<Biome> crater,
                                              Holder<Biome> outer,
                                              int scale,
                                              double percent) {
        if (scale >= 150 && percent < 15.0D) {
            return inner;
        }
        if (scale >= 100 && percent < 55.0D && !original.is(CRATER_INNER)) {
            return crater;
        }
        if (!original.is(CRATER_INNER) && !original.is(CRATER)) {
            return outer;
        }
        return original;
    }

    private static boolean craterBiomesEnabled() {
        try {
            return HbmConfig.ENABLE_CRATER_BIOMES.get();
        } catch (IllegalStateException ignored) {
            return true;
        }
    }

    private static double configDouble(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue value,
                                       double fallback) {
        try {
            return Math.max(0.0D, value.get());
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    private static ResourceKey<Biome> key(String path) {
        return ResourceKey.create(Registries.BIOME, ReinhardtsHBM.id(path));
    }
}

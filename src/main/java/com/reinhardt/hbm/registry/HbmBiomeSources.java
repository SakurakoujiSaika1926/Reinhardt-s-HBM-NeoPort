package com.reinhardt.hbm.registry;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.worldgen.dimension.CelestialBiomeSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Codecs for biome sources owned by the celestial-dimension port. */
public final class HbmBiomeSources {
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, ReinhardtsHBM.MOD_ID);
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<CelestialBiomeSource>> CELESTIAL =
            BIOME_SOURCES.register("celestial", () -> CelestialBiomeSource.CODEC);

    private HbmBiomeSources() {
    }

    public static void register(IEventBus eventBus) {
        BIOME_SOURCES.register(eventBus);
    }
}

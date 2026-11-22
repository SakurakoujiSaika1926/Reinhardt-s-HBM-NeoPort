package com.reinhardt.hbm.worldgen;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmEntityTypes;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

/**
 * Spawn entries owned by the 1.7.10 celestial biome constructors.
 *
 * <p>Mun's cow switch was a live MobConfig option in the source branch, so
 * this must be a biome modifier rather than an unconditional entry in the
 * biome JSON.  Thatmo always had its single moon-cow entry.</p>
 */
public final class LegacyCelestialMobSpawnsModifier implements BiomeModifier {
    public static final MapCodec<LegacyCelestialMobSpawnsModifier> CODEC =
            MapCodec.unit(LegacyCelestialMobSpawnsModifier::new);

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || biome.unwrapKey().isEmpty()) {
            return;
        }
        ResourceLocation id = biome.unwrapKey().get().location();
        if (!"reinhardtshbm".equals(id.getNamespace())) {
            return;
        }
        if ("mun".equals(id.getPath()) && HbmConfig.ENABLE_MUN_COWS.get()) {
            builder.getMobSpawnSettings().addSpawn(MobCategory.CREATURE,
                    new MobSpawnSettings.SpawnerData(HbmEntityTypes.MOON_COW.get(), 10, 4, 4));
        } else if ("thatmo".equals(id.getPath())) {
            builder.getMobSpawnSettings().addSpawn(MobCategory.CREATURE,
                    new MobSpawnSettings.SpawnerData(HbmEntityTypes.TANKBOT.get(), 6, 1, 1));
            builder.getMobSpawnSettings().addSpawn(MobCategory.CREATURE,
                    new MobSpawnSettings.SpawnerData(HbmEntityTypes.WAR_BEHEMOTH.get(), 2, 1, 1));
            builder.getMobSpawnSettings().addSpawn(MobCategory.CREATURE,
                    new MobSpawnSettings.SpawnerData(HbmEntityTypes.MOON_COW.get(), 10, 1, 1));
        }

        // These were waterCreatures entries on the source Laythe biome
        // constructors.  Keep their individual biome weights and group sizes;
        // they are not a generic ocean spawn table.
        switch (id.getPath()) {
            case "laythe" -> {
                builder.getMobSpawnSettings().addSpawn(MobCategory.WATER_CREATURE,
                        new MobSpawnSettings.SpawnerData(HbmEntityTypes.SCUTTERFISH.get(), 10, 4, 4));
                builder.getMobSpawnSettings().addSpawn(MobCategory.WATER_CREATURE,
                        new MobSpawnSettings.SpawnerData(HbmEntityTypes.SIFTER_EEL.get(), 10, 1, 3));
            }
            case "laythe_coast" -> builder.getMobSpawnSettings().addSpawn(MobCategory.WATER_CREATURE,
                    new MobSpawnSettings.SpawnerData(HbmEntityTypes.SCUTTLECRAB.get(), 4, 1, 3));
            case "laythe_ocean" -> {
                builder.getMobSpawnSettings().addSpawn(MobCategory.WATER_CREATURE,
                        new MobSpawnSettings.SpawnerData(HbmEntityTypes.SCRAPFISH.get(), 2, 1, 4));
                builder.getMobSpawnSettings().addSpawn(MobCategory.WATER_CREATURE,
                        new MobSpawnSettings.SpawnerData(HbmEntityTypes.SIFTER_EEL.get(), 1, 1, 4));
                builder.getMobSpawnSettings().addSpawn(MobCategory.WATER_CREATURE,
                        new MobSpawnSettings.SpawnerData(HbmEntityTypes.DEPTH_SQUID.get(), 1, 1, 4));
            }
            default -> {
            }
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}

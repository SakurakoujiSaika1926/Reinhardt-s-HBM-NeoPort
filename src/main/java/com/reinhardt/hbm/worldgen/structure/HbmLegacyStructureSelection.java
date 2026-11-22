package com.reinhardt.hbm.worldgen.structure;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Predicate;

public final class HbmLegacyStructureSelection {
    private static final TagKey<Biome> LEGACY_PLAINS_BIOMES = TagKey.create(
            Registries.BIOME,
            ReinhardtsHBM.id("legacy_plains")
    );
    private static final List<Candidate> CANDIDATES = createCandidates();

    private HbmLegacyStructureSelection() {
    }

    static SelectedStructure select(Holder<Biome> biome, RandomSource random) {
        int totalWeight = 0;
        for (Candidate candidate : CANDIDATES) {
            if (candidate.canSpawn.test(biome)) {
                totalWeight += Math.max(0, candidate.weight.getAsInt());
            }
        }
        if (totalWeight <= 0) {
            return null;
        }

        int selected = random.nextInt(totalWeight);
        for (Candidate candidate : CANDIDATES) {
            if (!candidate.canSpawn.test(biome)) {
                continue;
            }
            selected -= Math.max(0, candidate.weight.getAsInt());
            if (selected < 0) {
                return candidate.toSelected();
            }
        }
        return null;
    }

    static List<String> listStructures() {
        return CANDIDATES.stream()
                .map(Candidate::spawnName)
                .filter(name -> name != null && !name.isBlank())
                .toList();
    }

    static boolean isKnownStructureName(String name) {
        return name != null && listStructures().contains(name);
    }

    /**
     * Parse every selectable old template during common setup.  A missing NBT
     * file used to stay hidden until a random celestial chunk selected that
     * rare structure; startup validation turns it into a deterministic load
     * failure instead of silently shipping an unreachable structure.
     */
    public static void validateTemplates() {
        for (Candidate candidate : CANDIDATES) {
            if (candidate.templateName != null && !candidate.templateName.isBlank()) {
                HbmLegacyNbtTemplate.get(candidate.templateName);
            }
        }
        // This template belongs to the old Martian WorldType rather than the
        // random structure table, so validate it explicitly as well.
        HbmLegacyNbtTemplate.get("martian-base");
        // StructureManager also loaded this standalone radio-repeater asset.
        // No legacy SpawnCondition selected it directly, but retaining and
        // validating it prevents a silent gap in the copied structure set.
        HbmLegacyNbtTemplate.get("repeater_radio");
        HbmLegacyJigsawGenerator.validateTemplates();
        // A template that parses but contains an unregistered HBM palette
        // entry is not a successful migration: it would become a barrier at
        // generation time.  Fail common setup instead, while the missing
        // source block can still be corrected before release.
        HbmLegacyNbtTemplate.requireCompleteLoadedPalettes();
    }

    private static List<Candidate> createCandidates() {
        List<Candidate> candidates = new ArrayList<>();
        add(candidates, "spire", "spire", -1, 1, 128, false, HbmConfig.HBM_STRUCTURE_SPIRE_WEIGHT, HbmLegacyStructureSelection::isVeryFlatNonInvalid);
        add(candidates, "vertibird", "vertibird", -3, 1, 128, false, HbmConfig.HBM_STRUCTURE_VERTIBIRD_WEIGHT, HbmLegacyStructureSelection::isSandy);
        add(candidates, "crashed_vertibird", "crashed-vertibird", -10, 1, 128, false, HbmConfig.HBM_STRUCTURE_CRASHED_VERTIBIRD_WEIGHT, HbmLegacyStructureSelection::isSandy);
        add(candidates, "aircraft_carrier", "aircraft_carrier", -6, 1, 42, false, oceanWeight(HbmConfig.HBM_STRUCTURE_AIRCRAFT_CARRIER_WEIGHT), HbmLegacyStructureSelection::isOcean);
        add(candidates, "oil_rig", "oil_rig", -20, 11, 12, false, oceanWeight(HbmConfig.HBM_STRUCTURE_OIL_RIG_WEIGHT), HbmLegacyStructureSelection::isOcean);
        add(candidates, "submarine", "submarine", -10, 1, 128, false, oceanWeight(HbmConfig.HBM_STRUCTURE_SUBMARINE_WEIGHT), HbmLegacyStructureSelection::isOcean);
        add(candidates, "lighthouse", "lighthouse", -40, 28, 29, false, oceanWeight(HbmConfig.HBM_STRUCTURE_LIGHTHOUSE_WEIGHT), HbmLegacyStructureSelection::isOceanOrBeach);
        add(candidates, "beached_patrol", "beached_patrol", -5, 58, 67, false, HbmConfig.HBM_STRUCTURE_BEACHED_PATROL_WEIGHT, HbmLegacyStructureSelection::isBeach);
        add(candidates, "dish", "dish", -10, 53, 65, false, HbmConfig.HBM_STRUCTURE_DISH_WEIGHT, HbmLegacyStructureSelection::isPlainsLike);
        add(candidates, "water_pump", "water_pump", -10, 1, 128, false, HbmConfig.HBM_STRUCTURE_WATER_PUMP_WEIGHT, HbmLegacyStructureSelection::isWaterPumpBiome);
        add(candidates, "forestchem", "forest_chem", -9, 1, 128, false, HbmConfig.HBM_STRUCTURE_FOREST_CHEM_WEIGHT, HbmLegacyStructureSelection::isGentleNonInvalid);
        add(candidates, "plane1", "crashed_plane_1", -5, 1, 128, false, HbmConfig.HBM_STRUCTURE_PLANE1_WEIGHT, HbmLegacyStructureSelection::isGentleNonInvalid);
        add(candidates, "plane2", "crashed_plane_2", -8, 1, 128, false, HbmConfig.HBM_STRUCTURE_PLANE2_WEIGHT, HbmLegacyStructureSelection::isGentleNonInvalid);
        add(candidates, "desert_shack_1", "desert_shack_1", -7, 1, 128, false, HbmConfig.HBM_STRUCTURE_DESERT_SHACK1_WEIGHT, HbmLegacyStructureSelection::isSandy);
        add(candidates, "desert_shack_2", "desert_shack_2", -7, 1, 128, false, HbmConfig.HBM_STRUCTURE_DESERT_SHACK2_WEIGHT, HbmLegacyStructureSelection::isSandy);
        add(candidates, "desert_shack_3", "desert_shack_3", -5, 1, 128, false, HbmConfig.HBM_STRUCTURE_DESERT_SHACK3_WEIGHT, HbmLegacyStructureSelection::isSandy);
        add(candidates, "dead_dish_small", "dead_dish_small", -5, 1, 128, false, HbmConfig.HBM_STRUCTURE_DEAD_DISH_SMALL_WEIGHT, HbmLegacyStructureSelection::isSandyTagged);
        add(candidates, "labolatory", "laboratory", -10, 53, 65, false, HbmConfig.HBM_STRUCTURE_LABORATORY_WEIGHT, HbmLegacyStructureSelection::isFlatBiome);
        add(candidates, "forest_post", "forest_post", -10, 1, 128, false, HbmConfig.HBM_STRUCTURE_FOREST_POST_WEIGHT, HbmLegacyStructureSelection::isGentleNonInvalid);
        add(candidates, "factory", "factory", -10, 1, 128, false, HbmConfig.HBM_STRUCTURE_FACTORY_WEIGHT, HbmLegacyStructureSelection::isFlatBiome);
        // The ordinary 1.7.10 world generator anchors this crane at -9.
        // The space-travel branch used -13, which placed the overworld crane
        // four blocks deeper than the source version.
        add(candidates, "crane", "crane_mod", -9, 1, 128, false, HbmConfig.HBM_STRUCTURE_CRANE_WEIGHT, HbmLegacyStructureSelection::isFlatBiome);
        add(candidates, "broadcaster_tower", "broadcasting_tower", -9, 1, 128, false, HbmConfig.HBM_STRUCTURE_BROADCASTING_TOWER_WEIGHT, HbmLegacyStructureSelection::isFlatBiome);
        add(candidates, "radio", "radio_house", -6, 1, 128, false, HbmConfig.HBM_STRUCTURE_RADIO_WEIGHT, HbmLegacyStructureSelection::isFlatBiome);
        addProcedural(candidates, "features", HbmLegacyProceduralPiece.Kind.FEATURES, HbmConfig.HBM_STRUCTURE_FEATURES_WEIGHT, HbmLegacyStructureSelection::isProceduralBiome);
        addProcedural(candidates, "bunker", HbmLegacyProceduralPiece.Kind.BUNKER, HbmConfig.HBM_STRUCTURE_BUNKER_WEIGHT, HbmLegacyStructureSelection::isProceduralBiome);
        addJigsaw(candidates, "meteor_dungeon", "meteor/meteor-core", 0, 32, 32, false, HbmConfig.HBM_STRUCTURE_METEOR_DUNGEON_WEIGHT, HbmLegacyStructureSelection::isMeteorDungeonBiome, "start", 128, 128);

        // Space-travel branch dimension structures.  These weights, height
        // bounds and pool limits are copied from the individual 1.7.10
        // WorldGenerator* registrations rather than inherited from the
        // overworld structure table.
        addJigsaw(candidates, "mun_base", "munbase/base", -1, 1, 128, false, () -> 6, biome("mun"), "start", 32, 0);
        addNull(candidates, () -> 18, biome("mun"));
        add(candidates, "duna_comms", "duna-comms", -1, 1, 128, false, () -> 6, HbmLegacyStructureSelection::isDunaLowRelief);
        addNull(candidates, () -> 18, HbmLegacyStructureSelection::isDunaBiome);
        add(candidates, "ike_artifact", "ike_artifact", -5, 1, 128, false, () -> 4, biome("ike"));
        addNull(candidates, () -> 12, biome("ike"));
        addNull(candidates, () -> 24, biome("eve"));
        addJigsaw(candidates, "dres_rbmk", "dresbmk/core", 0, 40, 40, false, () -> 8, HbmLegacyStructureSelection::isDresPlains, "start", 128, 64);
        addNull(candidates, () -> 16, HbmLegacyStructureSelection::isDresBiome);
        addJigsaw(candidates, "moho_base", "mohobase/moho-core", -11, 52, 63, false, () -> 4, biome("moho"), "start", 64, 64);
        addNull(candidates, () -> 20, biome("moho"));
        addJigsaw(candidates, "minmus_base", "munbase/base", -1, 1, 128, false, () -> 6, biome("minmus"), "start", 32, 0);
        addNull(candidates, () -> 18, biome("minmus"));
        add(candidates, "laythe_nuke_sub", "nuke-sub", 0, 1, 54, false, () -> 6, HbmLegacyStructureSelection::isLaytheOcean);
        add(candidates, "laythe_vertibird", "vertibird", -3, 1, 128, false, () -> 6, HbmLegacyStructureSelection::isLaytheIslands);
        add(candidates, "laythe_crashed_vertibird", "crashed-vertibird", -10, 1, 128, false, () -> 6, HbmLegacyStructureSelection::isLaytheIslands);
        addNull(candidates, () -> 24, biome("tekto"));
        add(candidates, "thatmotest", "thatmotestmo", -1, 1, 128, false, () -> 1, HbmLegacyStructureSelection::isThatmoLowRelief);
        add(candidates, "thatmo2", "thatmo2", 1, 1, 128, false, () -> 1, HbmLegacyStructureSelection::isThatmoLowRelief);
        addWithReplacement(candidates, "trenches", "trenches", -1, 1, 128, true, "thatmo_concrete", () -> 2,
                HbmLegacyStructureSelection::isThatmoLowRelief);
        addJigsaw(candidates, "city", "intersection", 0, 1, 128, false, () -> 1,
                HbmLegacyStructureSelection::isThatmoLowRelief, "default", 128, 0);
        add(candidates, "ruin1", "ntmruins_a", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_A_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin2", "ntmruins_b", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_B_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin3", "ntmruins_c", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_C_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin4", "ntmruins_d", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_D_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin5", "ntmruins_e", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_E_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin6", "ntmruins_f", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_F_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin7", "ntmruins_g", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_G_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin8", "ntmruins_h", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_H_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin9", "ntmruins_i", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_I_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "ruin10", "ntmruins_j", -1, 1, 128, true, ruinWeight(HbmConfig.HBM_STRUCTURE_RUIN_J_WEIGHT), HbmLegacyStructureSelection::canSpawnRainRuin);
        add(candidates, "tower_base", "tower_base", -6, 1, 128, false, HbmConfig.HBM_STRUCTURE_TOWER_BASE_WEIGHT, HbmLegacyStructureSelection::isTowerBaseBiome);
        add(candidates, "falloutshelter_house", "falloutshelter_house", -8, 1, 128, false, HbmConfig.HBM_STRUCTURE_FALLOUT_SHELTER_HOUSE_WEIGHT, HbmLegacyStructureSelection::isPlainsTagged);
        add(candidates, "abandoned_arcticstation", "abandoned_arcticstation", 0, 1, 128, false, HbmConfig.HBM_STRUCTURE_ABANDONED_ARCTIC_STATION_WEIGHT, HbmLegacyStructureSelection::isSnowyTagged);
        add(candidates, "military_base", "military_base", -5, 1, 128, false, HbmConfig.HBM_STRUCTURE_MILITARY_BASE_WEIGHT, HbmLegacyStructureSelection::isSnowyTagged);
        addNull(candidates, HbmConfig.HBM_STRUCTURE_PLAINS_NULL_WEIGHT, HbmLegacyStructureSelection::isPlains);
        addNull(candidates, HbmConfig.HBM_STRUCTURE_OCEAN_NULL_WEIGHT, HbmLegacyStructureSelection::isOcean);

        return candidates;
    }

    private static void add(List<Candidate> candidates, String spawnName, String templateName, int heightOffset, int minHeight, int maxHeight, boolean conformToTerrain, IntSupplier weight, Predicate<Holder<Biome>> canSpawn) {
        candidates.add(new Candidate(spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain, weight, canSpawn));
    }

    private static void addWithReplacement(
            List<Candidate> candidates,
            String spawnName,
            String templateName,
            int heightOffset,
            int minHeight,
            int maxHeight,
            boolean conformToTerrain,
            String replacementProfile,
            IntSupplier weight,
            Predicate<Holder<Biome>> canSpawn
    ) {
        candidates.add(new Candidate(spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain,
                weight, canSpawn, false, "", 0, 0, null, replacementProfile));
    }

    private static void add(List<Candidate> candidates, String spawnName, String templateName, int heightOffset, int minHeight, int maxHeight, boolean conformToTerrain, ModConfigSpec.IntValue weight, Predicate<Holder<Biome>> canSpawn) {
        add(candidates, spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain, weight::get, canSpawn);
    }

    private static void addJigsaw(
            List<Candidate> candidates,
            String spawnName,
            String templateName,
            int heightOffset,
            int minHeight,
            int maxHeight,
            boolean conformToTerrain,
            IntSupplier weight,
            Predicate<Holder<Biome>> canSpawn,
            String startPool,
            int sizeLimit,
            int rangeLimit
    ) {
        candidates.add(new Candidate(spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain, weight, canSpawn, true, startPool, sizeLimit, rangeLimit));
    }

    private static void addJigsaw(
            List<Candidate> candidates,
            String spawnName,
            String templateName,
            int heightOffset,
            int minHeight,
            int maxHeight,
            boolean conformToTerrain,
            ModConfigSpec.IntValue weight,
            Predicate<Holder<Biome>> canSpawn,
            String startPool,
            int sizeLimit,
            int rangeLimit
    ) {
        addJigsaw(candidates, spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain,
                weight::get, canSpawn, startPool, sizeLimit, rangeLimit);
    }

    private static void addProcedural(List<Candidate> candidates, String spawnName, HbmLegacyProceduralPiece.Kind proceduralKind, ModConfigSpec.IntValue weight, Predicate<Holder<Biome>> canSpawn) {
        candidates.add(new Candidate(spawnName, "", 0, 1, 128, false, weight::get, canSpawn,
                false, "", 0, 0, proceduralKind, ""));
    }

    private static void addNull(List<Candidate> candidates, IntSupplier weight, Predicate<Holder<Biome>> canSpawn) {
        candidates.add(new Candidate(null, null, 0, 1, 128, false, weight, canSpawn));
    }

    private static void addNull(List<Candidate> candidates, ModConfigSpec.IntValue weight, Predicate<Holder<Biome>> canSpawn) {
        addNull(candidates, weight::get, canSpawn);
    }

    private static IntSupplier oceanWeight(IntSupplier delegate) {
        return () -> HbmConfig.HBM_STRUCTURE_ENABLE_OCEAN.get() ? delegate.getAsInt() : 0;
    }

    private static IntSupplier oceanWeight(ModConfigSpec.IntValue delegate) {
        return oceanWeight(delegate::get);
    }

    private static IntSupplier ruinWeight(IntSupplier delegate) {
        return () -> HbmConfig.HBM_STRUCTURE_ENABLE_RUINS.get() ? delegate.getAsInt() : 0;
    }

    private static IntSupplier ruinWeight(ModConfigSpec.IntValue delegate) {
        return ruinWeight(delegate::get);
    }

    private static boolean isInvalidBiome(Holder<Biome> biome) {
        return biome.is(Biomes.THE_VOID) || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER);
    }

    private static boolean isVeryFlatNonInvalid(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome) && !biome.is(BiomeTags.IS_MOUNTAIN) && !biome.is(BiomeTags.IS_HILL);
    }

    private static boolean isGentleNonInvalid(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome) && !biome.is(BiomeTags.IS_MOUNTAIN);
    }

    private static boolean isFlatBiome(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome)
                && (isPlainsLike(biome)
                || biome.is(Biomes.DESERT)
                || biome.is(Biomes.SNOWY_PLAINS)
                // Preserve the legacy Forge SPARSE classification for
                // modded biomes through NeoForge's compatibility tag.
                || biome.is(Tags.Biomes.IS_SPARSE_VEGETATION_OVERWORLD))
                && !biome.is(BiomeTags.IS_MOUNTAIN)
                && !biome.is(BiomeTags.IS_HILL);
    }

    private static boolean isSandy(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome)
                && biome.is(Tags.Biomes.IS_SANDY);
    }

    private static boolean isSandyTagged(Holder<Biome> biome) {
        return isSandy(biome);
    }

    private static boolean isWaterPumpBiome(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome)
                && (biome.is(Tags.Biomes.IS_PLAINS) || biome.is(Tags.Biomes.IS_SWAMP));
    }

    private static boolean isTowerBaseBiome(Holder<Biome> biome) {
        // Latest 1.7.10 uses heightVariation <= 0.3 plus !WATER/!SANDY.
        // Modern biomes no longer expose that scalar; the established modern
        // equivalent is the non-mountain tag boundary, while preserving the
        // upstream water and sandy exclusions exactly through biome tags.
        return isOverworldBiome(biome) && !isInvalidBiome(biome)
                && !biome.is(BiomeTags.IS_MOUNTAIN)
                && !biome.is(Tags.Biomes.IS_SANDY);
    }

    private static boolean isPlainsTagged(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome) && biome.is(Tags.Biomes.IS_PLAINS);
    }

    private static boolean isSnowyTagged(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome) && biome.is(Tags.Biomes.IS_SNOWY);
    }

    private static boolean isOcean(Holder<Biome> biome) {
        return isOverworldBiome(biome) && biome.is(BiomeTags.IS_OCEAN);
    }

    private static boolean isBeach(Holder<Biome> biome) {
        return isOverworldBiome(biome) && biome.is(BiomeTags.IS_BEACH);
    }

    private static boolean isOceanOrBeach(Holder<Biome> biome) {
        return isOverworldBiome(biome) && (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_BEACH));
    }

    private static boolean isPlains(Holder<Biome> biome) {
        return isOverworldBiome(biome) && biome.is(Biomes.PLAINS);
    }

    private static boolean isPlainsLike(Holder<Biome> biome) {
        return isOverworldBiome(biome) && biome.is(LEGACY_PLAINS_BIOMES);
    }

    private static boolean canSpawnRainRuin(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome) && biome.value().hasPrecipitation();
    }

    private static boolean isMeteorDungeonBiome(Holder<Biome> biome) {
        // WorldGeneratorCelestial registers meteor dungeons only for the
        // space-dimension registry.  The original port accidentally allowed
        // this broad predicate to treat every overworld biome as celestial.
        return isCelestialBiome(biome);
    }

    private static boolean isProceduralBiome(Holder<Biome> biome) {
        return isOverworldBiome(biome) && !isInvalidBiome(biome);
    }

    private static Predicate<Holder<Biome>> biome(String profile) {
        return holder -> isCelestialProfile(holder, profile);
    }

    private static boolean isCelestialBiome(Holder<Biome> biome) {
        return biome.unwrapKey()
                .map(key -> ReinhardtsHBM.MOD_ID.equals(key.location().getNamespace()))
                .orElse(false);
    }

    private static boolean isOverworldBiome(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_OVERWORLD);
    }

    private static boolean isCelestialProfile(Holder<Biome> biome, String profile) {
        return biome.unwrapKey()
                .map(key -> ReinhardtsHBM.MOD_ID.equals(key.location().getNamespace())
                        && (profile.equals(key.location().getPath())
                        || key.location().getPath().startsWith(profile + "_")))
                .orElse(false);
    }

    // The source SpawnCondition predicates used the old biome's exact height
    // parameters.  These modern predicates intentionally name the matching
    // split biomes instead of widening the condition to the whole planet.
    private static boolean isDunaBiome(Holder<Biome> biome) {
        return isCelestialProfile(biome, "duna");
    }

    private static boolean isDunaLowRelief(Holder<Biome> biome) {
        return isCelestialBiome(biome, "duna_plains")
                || isCelestialBiome(biome, "duna_lowlands")
                || isCelestialBiome(biome, "duna_polar");
    }

    private static boolean isDresBiome(Holder<Biome> biome) {
        return isCelestialProfile(biome, "dres");
    }

    private static boolean isDresPlains(Holder<Biome> biome) {
        return isCelestialBiome(biome, "dres_plains");
    }

    private static boolean isThatmoLowRelief(Holder<Biome> biome) {
        // All four old WorldGeneratorThatmo registrations used
        // biome.heightVariation < 0.1F.  The split modern biomes retain the
        // corresponding lowland/flat regions rather than widening this to
        // every Thatmo biome.
        return isCelestialBiome(biome, "thatmo")
                || isCelestialBiome(biome, "thatmo_lowlands")
                || isCelestialBiome(biome, "thatmo_plains");
    }

    private static boolean isLaytheOcean(Holder<Biome> biome) {
        return isCelestialBiome(biome, "laythe_ocean");
    }

    private static boolean isLaytheIslands(Holder<Biome> biome) {
        return isCelestialBiome(biome, "laythe_islands");
    }

    private static boolean isCelestialBiome(Holder<Biome> biome, String path) {
        return biome.unwrapKey()
                .map(key -> ReinhardtsHBM.MOD_ID.equals(key.location().getNamespace())
                        && path.equals(key.location().getPath()))
                .orElse(false);
    }

    private record Candidate(
            String spawnName,
            String templateName,
            int heightOffset,
            int minHeight,
            int maxHeight,
            boolean conformToTerrain,
            IntSupplier weight,
            Predicate<Holder<Biome>> canSpawn,
            boolean jigsaw,
            String startPool,
            int sizeLimit,
            int rangeLimit,
            HbmLegacyProceduralPiece.Kind proceduralKind,
            String replacementProfile
    ) {
        private Candidate(String spawnName, String templateName, int heightOffset, int minHeight, int maxHeight, boolean conformToTerrain, IntSupplier weight, Predicate<Holder<Biome>> canSpawn) {
            this(spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain, weight, canSpawn, false, "", 0, 0, null, "");
        }

        private Candidate(String spawnName, String templateName, int heightOffset, int minHeight, int maxHeight, boolean conformToTerrain, IntSupplier weight, Predicate<Holder<Biome>> canSpawn, boolean jigsaw, String startPool, int sizeLimit, int rangeLimit) {
            this(spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain, weight, canSpawn, jigsaw, startPool, sizeLimit, rangeLimit, null, "");
        }

        SelectedStructure toSelected() {
            if (templateName == null) {
                return null;
            }
            return new SelectedStructure(spawnName, templateName, heightOffset, minHeight, maxHeight, conformToTerrain,
                    jigsaw, startPool, sizeLimit, rangeLimit, proceduralKind, replacementProfile);
        }
    }

    record SelectedStructure(
            String spawnName,
            String templateName,
            int heightOffset,
            int minHeight,
            int maxHeight,
            boolean conformToTerrain,
            boolean jigsaw,
            String startPool,
            int sizeLimit,
            int rangeLimit,
            HbmLegacyProceduralPiece.Kind proceduralKind,
            String replacementProfile
    ) {
        boolean procedural() {
            return proceduralKind != null;
        }
    }
}

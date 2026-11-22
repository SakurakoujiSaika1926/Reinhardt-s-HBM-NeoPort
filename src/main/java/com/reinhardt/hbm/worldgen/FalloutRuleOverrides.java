package com.reinhardt.hbm.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LegacyVariantBlock;
import com.reinhardt.hbm.block.SellafieldSlakedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.FMLPaths;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Optional compatibility reader for the 1.7.10 hbmFallout.json rule table.
 * When present, the file replaces the built-in conversion table, as it did in
 * the legacy implementation. No file means the native built-in rules apply.
 */
final class FalloutRuleOverrides {
    private static final Path LEGACY_CONFIG = FMLPaths.CONFIGDIR.get()
            .resolve("hbmConfig").resolve("hbmFallout.json");
    private static final Path MODERN_CONFIG = FMLPaths.CONFIGDIR.get()
            .resolve(ReinhardtsHBM.MOD_ID).resolve("hbmFallout.json");
    private static boolean loaded;
    private static List<Rule> rules;

    private FalloutRuleOverrides() {
    }

    static List<Rule> rulesOrNull() {
        if (!loaded) {
            load();
        }
        return rules;
    }

    static Result apply(ServerLevel level, BlockPos pos, BlockState state, double distancePercent,
                        RandomSource random, List<Rule> rules) {
        for (Rule rule : rules) {
            Result result = rule.apply(level, pos, state, distancePercent, random);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path source = Files.isRegularFile(LEGACY_CONFIG) ? LEGACY_CONFIG : MODERN_CONFIG;
        if (!Files.isRegularFile(source)) {
            return;
        }

        try (Reader reader = Files.newBufferedReader(source)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray entries = root.getAsJsonArray("entries");
            if (entries == null) {
                throw new IllegalArgumentException("Missing 'entries' array");
            }
            List<Rule> parsed = new ArrayList<>(entries.size());
            for (int index = 0; index < entries.size(); index++) {
                JsonElement element = entries.get(index);
                try {
                    Rule rule = Rule.read(element.getAsJsonObject());
                    if (rule != null) {
                        parsed.add(rule);
                    }
                } catch (RuntimeException exception) {
                    ReinhardtsHBM.LOGGER.warn("Skipping invalid fallout rule {} in {}: {}",
                            index, source, exception.getMessage());
                    throw new IllegalArgumentException("Invalid fallout rule at index " + index, exception);
                }
            }
            rules = List.copyOf(parsed);
            ReinhardtsHBM.LOGGER.info("Loaded {} fallout conversion rules from {}", rules.size(), source);
        } catch (Exception exception) {
            // Legacy behavior kept the default table if the custom file could not be read.
            rules = null;
            ReinhardtsHBM.LOGGER.error("Could not read fallout override {}; using built-in fallout rules",
                    source, exception);
        }
    }

    record Result(BlockState state, boolean restrictDepth) {
    }

    record WeightedOutput(Block block, int metadata, int weight) {
        private BlockState state() {
            BlockState result = block.defaultBlockState();
            if (result.hasProperty(SellafieldSlakedBlock.FALLOUT_LEVEL)) {
                int level = Math.max(0, Math.min(9, metadata));
                return result.setValue(SellafieldSlakedBlock.FALLOUT_LEVEL, level);
            }
            if (result.hasProperty(LegacyVariantBlock.VARIANT)) {
                int max = ((IntegerProperty) LegacyVariantBlock.VARIANT).getPossibleValues().stream()
                        .mapToInt(Integer::intValue).max().orElse(0);
                return result.setValue(LegacyVariantBlock.VARIANT, Math.max(0, Math.min(max, metadata)));
            }
            for (Property<?> property : result.getProperties()) {
                if (property instanceof IntegerProperty integerProperty
                        && (property.getName().equals("meta") || property.getName().equals("variant"))) {
                    if (integerProperty.getPossibleValues().contains(metadata)) {
                        return setIntegerProperty(result, integerProperty, metadata);
                    }
                }
            }
            return result;
        }

        private static <T extends Comparable<T>> BlockState setIntegerProperty(
                BlockState state, IntegerProperty property, int value) {
            return state.setValue(property, value);
        }
    }

    record Rule(Block matchBlock, int matchMetadata, String matchMaterial, boolean mustBeOpaque,
                List<WeightedOutput> primary, List<WeightedOutput> secondary, double chance,
                double minDistance, double maxDistance, double falloffStart, boolean restrictDepth) {
        private static Rule read(JsonObject object) {
            Block matchBlock = object.has("matchesBlock") ? resolveBlock(object.get("matchesBlock").getAsString()) : null;
            if (object.has("matchesBlock") && matchBlock == null) {
                throw new IllegalArgumentException("Unknown matchesBlock " + object.get("matchesBlock"));
            }
            String material = object.has("matchesMaterial")
                    ? object.get("matchesMaterial").getAsString().toLowerCase(Locale.ROOT) : null;
            if (material != null && !isSupportedMaterial(material)) {
                throw new IllegalArgumentException("Unknown matchesMaterial " + material);
            }
            List<WeightedOutput> primary = readOutputs(object.get("primarySubstitution"));
            List<WeightedOutput> secondary = readOutputs(object.get("secondarySubstitutions"));
            return new Rule(matchBlock,
                    object.has("matchesMeta") ? object.get("matchesMeta").getAsInt() : -1,
                    material,
                    object.has("mustBeOpaque") && object.get("mustBeOpaque").getAsBoolean(),
                    primary,
                    secondary,
                    object.has("chance") ? finiteChance(object.get("chance").getAsDouble()) : 1.0D,
                    object.has("minimumDistancePercent") ? object.get("minimumDistancePercent").getAsDouble() : 0.0D,
                    object.has("maximumDistancePercent") ? object.get("maximumDistancePercent").getAsDouble() : 100.0D,
                    object.has("falloffStartFactor") ? object.get("falloffStartFactor").getAsDouble() : 0.9D,
                    object.has("restrictDepth") && object.get("restrictDepth").getAsBoolean());
        }

        private Result apply(ServerLevel level, BlockPos pos, BlockState state, double distancePercent,
                             RandomSource random) {
            if (distancePercent < minDistance || distancePercent > maxDistance
                    || (matchBlock != null && state.getBlock() != matchBlock)
                    || (matchMetadata >= 0 && legacyMetadata(state) != matchMetadata)
                    || (matchMaterial != null && !matchesMaterial(state, matchMaterial))
                    || (mustBeOpaque && !state.canOcclude())) {
                return null;
            }
            if (distancePercent > maxDistance * falloffStart) {
                double denominator = maxDistance - maxDistance * falloffStart;
                if (denominator <= 0.0D) {
                    return null;
                }
                double normalized = (distancePercent - maxDistance * falloffStart) / denominator;
                if (Math.abs(random.nextGaussian()) < Math.pow(normalized, 2.0D) * 3.0D) {
                    return null;
                }
            }

            List<WeightedOutput> outputs = chance == 1.0D || random.nextDouble() < chance ? primary : secondary;
            WeightedOutput output = choose(outputs, random);
            if (output == null) {
                return null;
            }
            BlockState target = output.state();
            Block targetBlock = target.getBlock();
            if ((targetBlock == com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_SLAKED.get()
                    && state.is(com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_SLAKED.get())
                    && target.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL)
                    <= state.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL))
                    || (targetBlock == com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_BEDROCK.get()
                    && state.is(com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_BEDROCK.get())
                    && target.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL)
                    <= state.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL))
                    || (state.is(com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_BEDROCK.get())
                    && !target.is(com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_BEDROCK.get()))
                    || (pos.getY() == 0 && !target.is(com.reinhardt.hbm.registry.HbmBlocks.SELLAFIELD_BEDROCK.get()))) {
                return null;
            }
            level.setBlock(pos, target, Block.UPDATE_ALL);
            return new Result(target, restrictDepth);
        }

        private static WeightedOutput choose(List<WeightedOutput> outputs, RandomSource random) {
            if (outputs == null || outputs.isEmpty()) {
                return null;
            }
            long total = outputs.stream().mapToLong(WeightedOutput::weight).sum();
            if (total <= 0L || total > Integer.MAX_VALUE) {
                return null;
            }
            int choice = random.nextInt((int) total);
            for (WeightedOutput output : outputs) {
                choice -= output.weight();
                if (choice < 0) {
                    return output;
                }
            }
            return outputs.get(0);
        }
    }

    private static List<WeightedOutput> readOutputs(JsonElement element) {
        if (element == null || !element.isJsonArray()) {
            return null;
        }
        List<WeightedOutput> outputs = new ArrayList<>();
        for (JsonElement outputElement : element.getAsJsonArray()) {
            JsonArray tuple = outputElement.getAsJsonArray();
            if (tuple.size() != 3) {
                throw new IllegalArgumentException("Substitution must be [block id, metadata, weight]");
            }
            Block block = resolveBlock(tuple.get(0).getAsString());
            int metadata = tuple.get(1).getAsInt();
            int weight = tuple.get(2).getAsInt();
            if (block == null || weight <= 0) {
                throw new IllegalArgumentException("Unknown substitution block or non-positive weight");
            }
            outputs.add(new WeightedOutput(block, metadata, weight));
        }
        return List.copyOf(outputs);
    }

    private static Block resolveBlock(String text) {
        ResourceLocation id = ResourceLocation.tryParse(text);
        if (id == null) {
            return null;
        }
        if (id.getNamespace().equals("hbm")) {
            id = ResourceLocation.fromNamespaceAndPath(ReinhardtsHBM.MOD_ID, id.getPath());
        }
        if (id.equals(ResourceLocation.withDefaultNamespace("hardened_clay"))) {
            id = ResourceLocation.withDefaultNamespace("terracotta");
        }
        return BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
    }

    private static int legacyMetadata(BlockState state) {
        if (state.hasProperty(SellafieldSlakedBlock.FALLOUT_LEVEL)) {
            return state.getValue(SellafieldSlakedBlock.FALLOUT_LEVEL);
        }
        if (state.hasProperty(LegacyVariantBlock.VARIANT)) {
            return state.getValue(LegacyVariantBlock.VARIANT);
        }
        return 0;
    }

    private static boolean matchesMaterial(BlockState state, String material) {
        Block block = state.getBlock();
        return switch (material) {
            case "wood" -> state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)
                    || state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS)
                    || state.is(BlockTags.WOODEN_FENCES) || state.is(BlockTags.WOODEN_STAIRS)
                    || state.is(BlockTags.WOODEN_SLABS) || state.is(BlockTags.SIGNS);
            case "leaves" -> state.is(BlockTags.LEAVES) || block instanceof LeavesBlock;
            case "plants" -> state.getBlock() instanceof BushBlock || state.is(BlockTags.FLOWERS)
                    || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS);
            case "vine" -> state.is(Blocks.VINE) || state.is(Blocks.GLOW_LICHEN);
            case "grass" -> state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SHORT_GRASS)
                    || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN);
            case "ground" -> state.is(BlockTags.DIRT);
            case "sand" -> state.is(BlockTags.SAND);
            case "rock" -> state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
                    || (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !state.is(BlockTags.DIRT)
                    && !state.is(BlockTags.SAND) && !state.is(BlockTags.LOGS));
            case "iron" -> state.is(BlockTags.NEEDS_IRON_TOOL) || state.is(BlockTags.NEEDS_DIAMOND_TOOL);
            case "anvil" -> state.is(Blocks.ANVIL) || state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL);
            case "water" -> hasFluid(state, Fluids.WATER);
            case "lava" -> hasFluid(state, Fluids.LAVA);
            case "sponge" -> state.is(Blocks.SPONGE) || state.is(Blocks.WET_SPONGE);
            case "cloth" -> state.is(BlockTags.WOOL);
            case "fire" -> state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE);
            case "circuits" -> state.is(Blocks.POWERED_RAIL) || state.is(Blocks.DETECTOR_RAIL)
                    || state.is(Blocks.REDSTONE_WIRE)
                    || state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR);
            case "carpet" -> state.is(BlockTags.WOOL_CARPETS);
            case "redstonelight" -> state.is(Blocks.REDSTONE_LAMP);
            case "tnt" -> state.is(Blocks.TNT);
            case "coral" -> state.is(BlockTags.CORAL_BLOCKS) || state.is(BlockTags.CORALS);
            case "ice" -> state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE);
            case "packedice" -> state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE);
            case "snow" -> state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK);
            case "craftedsnow" -> state.is(Blocks.SNOW_BLOCK);
            case "cactus" -> state.is(Blocks.CACTUS);
            case "clay" -> state.is(Blocks.CLAY);
            case "gourd" -> state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON);
            case "dragonegg" -> state.is(Blocks.DRAGON_EGG);
            case "portal" -> state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL);
            case "cake" -> state.is(Blocks.CAKE);
            case "web" -> state.is(Blocks.COBWEB);
            default -> false;
        };
    }

    private static boolean hasFluid(BlockState state, net.minecraft.world.level.material.Fluid fluid) {
        FluidState fluidState = state.getFluidState();
        return fluidState.getType() == fluid || fluidState.getType().isSame(fluid);
    }

    private static double finiteChance(double chance) {
        if (!Double.isFinite(chance)) {
            throw new IllegalArgumentException("chance must be finite");
        }
        return chance;
    }

    private static boolean isSupportedMaterial(String material) {
        return switch (material) {
            case "grass", "ground", "wood", "rock", "iron", "anvil", "water", "lava", "leaves",
                    "plants", "vine", "sponge", "cloth", "fire", "sand", "circuits", "carpet",
                    "redstonelight", "tnt", "coral", "ice", "packedice", "snow", "craftedsnow",
                    "cactus", "clay", "gourd", "dragonegg", "portal", "cake", "web" -> true;
            default -> false;
        };
    }
}

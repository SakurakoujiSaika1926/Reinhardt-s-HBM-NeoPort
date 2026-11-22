package com.reinhardt.hbm.recipe;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.item.LegacyBedrockOreStageItem;
import com.reinhardt.hbm.item.LegacyByproductItem;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The metadata-based bedrock-ore route from the 1.7.10 recipe tables.
 * Kept separate from the grade-based {@link CelestialBedrockOreProcessing}
 * route used by modern bedrock deposits.
 */
public final class LegacyBedrockOreProcessing {
    private static final int CRYSTALLIZER_TIME = 200;
    private static final int CRYSTALLIZER_ACID = 500;

    private LegacyBedrockOreProcessing() {
    }

    public static Optional<CentrifugeRecipe> centrifuge(ItemStack input) {
        Stage stage = Stage.from(input);
        if (stage == null) {
            return Optional.empty();
        }
        LegacyBedrockOreStageItem.Type type = LegacyBedrockOreStageItem.type(input);
        return centrifuge(stage, type);
    }

    public static Optional<CrystallizerRecipe> crystallizer(ItemStack input, HbmFluidStack tank) {
        Stage stage = Stage.from(input);
        if (stage == null) {
            return Optional.empty();
        }
        LegacyBedrockOreStageItem.Type type = LegacyBedrockOreStageItem.type(input);
        return switch (stage) {
            case CENTRIFUGED -> Optional.of(crystallizer(stage, Stage.CLEANED, type, null, 0));
            case SEPARATED -> {
                String fluid = tank.type().name();
                if (fluid.equals("sulfuric_acid")) {
                    yield Optional.of(crystallizer(stage, Stage.PURIFIED, type, fluid, tank.pressure()));
                }
                if (fluid.equals("nitric_acid")) {
                    yield Optional.of(crystallizer(stage, Stage.NITRATED, type, fluid, tank.pressure()));
                }
                yield Optional.empty();
            }
            case NITROCRYSTALLINE -> {
                String fluid = tank.type().name();
                if (fluid.equals("solvent")) {
                    yield Optional.of(crystallizer(stage, Stage.DEEPCLEANED, type, fluid, tank.pressure()));
                }
                if (fluid.equals("radiosolvent")) {
                    yield Optional.of(crystallizer(stage, Stage.SEARED, type, fluid, tank.pressure()));
                }
                yield Optional.empty();
            }
            default -> Optional.empty();
        };
    }

    public static boolean hasCrystallizerInput(ItemStack input) {
        Stage stage = Stage.from(input);
        return stage == Stage.CENTRIFUGED || stage == Stage.SEPARATED || stage == Stage.NITROCRYSTALLINE;
    }

    public static Optional<RecipeHolder<ShredderRecipe>> shredder(ItemStack input) {
        Stage stage = Stage.from(input);
        if (stage == null || !stage.hasShredderRecipe()) {
            return Optional.empty();
        }
        LegacyBedrockOreStageItem.Type type = LegacyBedrockOreStageItem.type(input);
        return Optional.of(shredderHolder(stage, type));
    }

    public static List<RecipeHolder<CentrifugeRecipe>> centrifugeJeiRecipes() {
        List<RecipeHolder<CentrifugeRecipe>> recipes = new ArrayList<>();
        for (LegacyBedrockOreStageItem.Type type : LegacyBedrockOreStageItem.Type.values()) {
            for (Stage stage : Stage.values()) {
                centrifuge(stage, type).ifPresent(recipe -> recipes.add(new RecipeHolder<>(
                        ReinhardtsHBM.id("jei/legacy_bedrock_ore/centrifuge_" + type.id() + "_" + stage.id), recipe)));
            }
        }
        return recipes;
    }

    public static List<RecipeHolder<CrystallizerRecipe>> crystallizerJeiRecipes() {
        List<RecipeHolder<CrystallizerRecipe>> recipes = new ArrayList<>();
        for (LegacyBedrockOreStageItem.Type type : LegacyBedrockOreStageItem.Type.values()) {
            recipes.add(crystallizerHolder(Stage.CENTRIFUGED, Stage.CLEANED, type, null));
            recipes.add(crystallizerHolder(Stage.SEPARATED, Stage.PURIFIED, type, "sulfuric_acid"));
            recipes.add(crystallizerHolder(Stage.SEPARATED, Stage.NITRATED, type, "nitric_acid"));
            recipes.add(crystallizerHolder(Stage.NITROCRYSTALLINE, Stage.DEEPCLEANED, type, "solvent"));
            recipes.add(crystallizerHolder(Stage.NITROCRYSTALLINE, Stage.SEARED, type, "radiosolvent"));
        }
        return recipes;
    }

    public static List<RecipeHolder<ShredderRecipe>> shredderJeiRecipes() {
        List<RecipeHolder<ShredderRecipe>> recipes = new ArrayList<>();
        for (LegacyBedrockOreStageItem.Type type : LegacyBedrockOreStageItem.Type.values()) {
            for (Stage stage : Stage.values()) {
                if (stage.hasShredderRecipe()) {
                    recipes.add(shredderHolder(stage, type));
                }
            }
        }
        return recipes;
    }

    private static Optional<CentrifugeRecipe> centrifuge(Stage stage, LegacyBedrockOreStageItem.Type type) {
        List<ItemStack> results = switch (stage) {
            case BEDROCK -> repeated(Stage.CENTRIFUGED, type, 4);
            case CLEANED -> repeated(Stage.SEPARATED, type, 4);
            case PURIFIED -> repeated(Stage.ENRICHED, type, 4);
            case NITRATED -> List.of(
                    ore(Stage.NITROCRYSTALLINE, type), ore(Stage.NITROCRYSTALLINE, type),
                    byproduct(type, 0), byproduct(type, 0));
            case DEEPCLEANED -> List.of(
                    ore(Stage.ENRICHED, type), ore(Stage.ENRICHED, type),
                    byproduct(type, 1), byproduct(type, 1));
            case SEARED -> List.of(
                    ore(Stage.ENRICHED, type), ore(Stage.ENRICHED, type),
                    byproduct(type, 2), byproduct(type, 2));
            default -> List.of();
        };
        if (results.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CentrifugeRecipe("centrifuge.legacy_bedrock_ore",
                ingredient(stage, type), 1, results));
    }

    private static RecipeHolder<ShredderRecipe> shredderHolder(Stage stage, LegacyBedrockOreStageItem.Type type) {
        ShredderRecipe recipe = new ShredderRecipe("shredder.legacy_bedrock_ore", ingredient(stage, type), 1,
                ore(Stage.ENRICHED, type));
        return new RecipeHolder<>(ReinhardtsHBM.id("jei/legacy_bedrock_ore/shredder_" + type.id() + "_" + stage.id), recipe);
    }

    private static RecipeHolder<CrystallizerRecipe> crystallizerHolder(Stage input, Stage output,
                                                                        LegacyBedrockOreStageItem.Type type,
                                                                        String fluid) {
        CrystallizerRecipe recipe = crystallizer(input, output, type, fluid, 0);
        String path = "jei/legacy_bedrock_ore/crystallizer_" + type.id() + "_" + input.id + "_" + output.id;
        return new RecipeHolder<>(ReinhardtsHBM.id(path), recipe);
    }

    private static CrystallizerRecipe crystallizer(Stage input, Stage output,
                                                    LegacyBedrockOreStageItem.Type type,
                                                    String fluid, int pressure) {
        HbmFluidDefinition fluidType = fluid == null
                ? HbmFluids.none()
                : HbmFluids.byName(fluid).orElse(HbmFluids.none());
        CrystallizerRecipe.AcidStack acid = fluid == null
                ? new CrystallizerRecipe.AcidStack(HbmFluids.none(), 0, 0)
                : new CrystallizerRecipe.AcidStack(fluidType, CRYSTALLIZER_ACID, pressure);
        return new CrystallizerRecipe("crystallizer.legacy_bedrock_ore", ingredient(input, type), 1,
                acid, CRYSTALLIZER_TIME, 0.0F, ore(output, type));
    }

    private static Ingredient ingredient(Stage stage, LegacyBedrockOreStageItem.Type type) {
        return Ingredient.of(ore(stage, type));
    }

    private static List<ItemStack> repeated(Stage stage, LegacyBedrockOreStageItem.Type type, int count) {
        List<ItemStack> results = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            results.add(ore(stage, type));
        }
        return results;
    }

    private static ItemStack ore(Stage stage, LegacyBedrockOreStageItem.Type type) {
        return LegacyBedrockOreStageItem.stackFor(stage.item(), type);
    }

    private static ItemStack byproduct(LegacyBedrockOreStageItem.Type type, int tier) {
        LegacyByproductItem.Type output = switch (type) {
            case IRON, HEMATITE -> tier == 0 ? LegacyByproductItem.Type.SULFUR : LegacyByproductItem.Type.TITANIUM;
            case COPPER, MALACHITE -> LegacyByproductItem.Type.SULFUR;
            case BORAX -> tier == 0 ? LegacyByproductItem.Type.LITHIUM : LegacyByproductItem.Type.CALCIUM;
            case ASBESTOS -> LegacyByproductItem.Type.SILICON;
            case NIOBIUM -> LegacyByproductItem.Type.IRON;
            case TITANIUM -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.SILICON;
                case 1 -> LegacyByproductItem.Type.CALCIUM;
                default -> LegacyByproductItem.Type.ALUMINIUM;
            };
            case TUNGSTEN -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.LEAD;
                case 1 -> LegacyByproductItem.Type.IRON;
                default -> LegacyByproductItem.Type.BISMUTH;
            };
            case GOLD -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.LEAD;
                case 1 -> LegacyByproductItem.Type.COPPER;
                default -> LegacyByproductItem.Type.BISMUTH;
            };
            case URANIUM -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.LEAD;
                case 1 -> LegacyByproductItem.Type.RADIUM;
                default -> LegacyByproductItem.Type.POLONIUM;
            };
            case THORIUM232 -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.SILICON;
                case 1 -> LegacyByproductItem.Type.URANIUM;
                default -> LegacyByproductItem.Type.TECHNETIUM;
            };
            case CHLOROCALCITE -> tier == 0 ? LegacyByproductItem.Type.LITHIUM : LegacyByproductItem.Type.SILICON;
            case FLUORITE -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.SILICON;
                case 1 -> LegacyByproductItem.Type.LITHIUM;
                default -> LegacyByproductItem.Type.ALUMINIUM;
            };
            case NEODYMIUM -> switch (tier) {
                case 0 -> LegacyByproductItem.Type.LITHIUM;
                case 1 -> LegacyByproductItem.Type.SILICON;
                default -> LegacyByproductItem.Type.BISMUTH;
            };
        };
        return LegacyByproductItem.stackFor(HbmItems.ORE_BYPRODUCT.get(), output);
    }

    private enum Stage {
        BEDROCK("ore_bedrock"),
        CENTRIFUGED("ore_centrifuged"),
        CLEANED("ore_cleaned"),
        SEPARATED("ore_separated"),
        PURIFIED("ore_purified"),
        NITRATED("ore_nitrated"),
        NITROCRYSTALLINE("ore_nitrocrystalline"),
        DEEPCLEANED("ore_deepcleaned"),
        SEARED("ore_seared"),
        ENRICHED("ore_enriched");

        private final String id;

        Stage(String id) {
            this.id = id;
        }

        private boolean hasShredderRecipe() {
            return this != ENRICHED;
        }

        private Item item() {
            return switch (this) {
                case BEDROCK -> HbmItems.ORE_BEDROCK.get();
                case CENTRIFUGED -> HbmItems.ORE_CENTRIFUGED.get();
                case CLEANED -> HbmItems.ORE_CLEANED.get();
                case SEPARATED -> HbmItems.ORE_SEPARATED.get();
                case PURIFIED -> HbmItems.ORE_PURIFIED.get();
                case NITRATED -> HbmItems.ORE_NITRATED.get();
                case NITROCRYSTALLINE -> HbmItems.ORE_NITROCRYSTALLINE.get();
                case DEEPCLEANED -> HbmItems.ORE_DEEPCLEANED.get();
                case SEARED -> HbmItems.ORE_SEARED.get();
                case ENRICHED -> HbmItems.ORE_ENRICHED.get();
            };
        }

        private static Stage from(ItemStack stack) {
            if (stack.isEmpty()) {
                return null;
            }
            for (Stage stage : values()) {
                if (stack.is(stage.item())) {
                    return stage;
                }
            }
            return null;
        }
    }
}

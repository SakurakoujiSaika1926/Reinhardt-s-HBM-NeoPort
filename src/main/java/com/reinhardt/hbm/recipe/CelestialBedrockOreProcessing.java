package com.reinhardt.hbm.recipe;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.foundry.FoundryMaterial;
import com.reinhardt.hbm.foundry.FoundryMaterialStack;
import com.reinhardt.hbm.foundry.FoundryShape;
import com.reinhardt.hbm.item.BedrockOreFragments;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.item.CelestialBedrockOres;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Literal runtime counterpart of the celestial {@code CelestialBedrockOre}
 * loops in the 1.7.10 recipe registries.  The old item identifies a fraction
 * by both its body and its type.  JSON recipes written for the previous
 * six-type port intentionally remain for old save data; these methods serve
 * only body-tagged, source-faithful stacks.
 */
public final class CelestialBedrockOreProcessing {
    private static final int WASHING_TIME = 100;
    private static final int BEDROCK_TIME = 200;

    private CelestialBedrockOreProcessing() {
    }

    public static Optional<CentrifugeRecipe> centrifuge(ItemStack input) {
        CelestialBedrockOres.Definition definition = celestialDefinition(input);
        if (definition == null) {
            return Optional.empty();
        }

        BedrockOreItem.Grade grade = BedrockOreItem.gradeOf(input);
        List<ItemStack> results = switch (grade) {
            case BASE, BASE_ROASTED -> List.of(ore(BedrockOreItem.Grade.PRIMARY, definition, 1), new ItemStack(Blocks.GRAVEL));
            case BASE_WASHED -> List.of(ore(BedrockOreItem.Grade.PRIMARY, definition, 2), new ItemStack(Blocks.GRAVEL));
            case PRIMARY_SULFURIC -> List.of(ore(BedrockOreItem.Grade.PRIMARY_NOSULFURIC, definition, 2),
                    ore(BedrockOreItem.Grade.SULFURIC_BYPRODUCT, definition, 2));
            // This seemingly asymmetric sulfuric byproduct is present in the
            // source CentrifugeRecipes table and is deliberately preserved.
            case PRIMARY_SOLVENT -> List.of(ore(BedrockOreItem.Grade.PRIMARY_NOSOLVENT, definition, 2),
                    ore(BedrockOreItem.Grade.SULFURIC_BYPRODUCT, definition, 2),
                    ore(BedrockOreItem.Grade.SOLVENT_BYPRODUCT, definition, 2));
            case PRIMARY_RAD -> List.of(ore(BedrockOreItem.Grade.PRIMARY_NORAD, definition, 2),
                    ore(BedrockOreItem.Grade.SULFURIC_BYPRODUCT, definition, 2),
                    ore(BedrockOreItem.Grade.SOLVENT_BYPRODUCT, definition, 2),
                    ore(BedrockOreItem.Grade.RAD_BYPRODUCT, definition, 2));
            case PRIMARY, PRIMARY_ROASTED -> List.of(fragment(definition.primary(), 1));
            case PRIMARY_NOSULFURIC -> List.of(fragment(definition.primary(), 1), ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            case PRIMARY_NOSOLVENT -> List.of(fragment(definition.primary(), 1), ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            case PRIMARY_NORAD -> List.of(fragment(definition.primary(), 1), ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            case PRIMARY_FIRST -> List.of(fragment(definition.primary(), 1), fragment(definition.primary(), 1),
                    ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            case SULFURIC_WASHED -> List.of(fragment(definition.acid(), 1), ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            case SOLVENT_WASHED -> List.of(fragment(definition.solvent(), 1), ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            case RAD_WASHED -> List.of(fragment(definition.rad(), 1), ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
            default -> List.of();
        };
        if (results.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CentrifugeRecipe("centrifuge.celestial_bedrock_ore",
                ingredient(input), 1, results));
    }

    public static Optional<CrystallizerRecipe> crystallizer(ItemStack input, HbmFluidStack acidTank) {
        CelestialBedrockOres.Definition definition = celestialDefinition(input);
        if (definition == null) {
            return Optional.empty();
        }
        HbmFluidDefinition acid = acidTank.type();
        BedrockOreItem.Grade grade = BedrockOreItem.gradeOf(input);
        BedrockOreItem.Grade result = null;
        int amount = 250;
        int duration = BEDROCK_TIME;
        int inputCount = 1;

        if ((grade == BedrockOreItem.Grade.BASE || grade == BedrockOreItem.Grade.BASE_ROASTED) && named(acid, "water")) {
            result = BedrockOreItem.Grade.BASE_WASHED;
            duration = WASHING_TIME;
        } else if ((grade == BedrockOreItem.Grade.PRIMARY || grade == BedrockOreItem.Grade.PRIMARY_ROASTED) && named(acid, "sulfuric_acid")) {
            result = BedrockOreItem.Grade.PRIMARY_SULFURIC;
        } else if ((grade == BedrockOreItem.Grade.PRIMARY || grade == BedrockOreItem.Grade.PRIMARY_ROASTED
                || grade == BedrockOreItem.Grade.PRIMARY_NOSULFURIC) && named(acid, "solvent")) {
            result = BedrockOreItem.Grade.PRIMARY_SOLVENT;
        } else if ((grade == BedrockOreItem.Grade.PRIMARY || grade == BedrockOreItem.Grade.PRIMARY_ROASTED
                || grade == BedrockOreItem.Grade.PRIMARY_NOSULFURIC || grade == BedrockOreItem.Grade.PRIMARY_NOSOLVENT)
                && named(acid, "radiosolvent")) {
            result = BedrockOreItem.Grade.PRIMARY_RAD;
        } else if ((grade == BedrockOreItem.Grade.PRIMARY || grade == BedrockOreItem.Grade.PRIMARY_ROASTED
                || grade == BedrockOreItem.Grade.PRIMARY_SULFURIC || grade == BedrockOreItem.Grade.PRIMARY_NOSULFURIC
                || grade == BedrockOreItem.Grade.PRIMARY_SOLVENT || grade == BedrockOreItem.Grade.PRIMARY_NOSOLVENT
                || grade == BedrockOreItem.Grade.PRIMARY_RAD || grade == BedrockOreItem.Grade.PRIMARY_NORAD)
                && named(acid, "hydrogen")) {
            result = BedrockOreItem.Grade.PRIMARY_FIRST;
        } else if (isSulfuricByproduct(grade) && named(acid, "water")) {
            result = BedrockOreItem.Grade.SULFURIC_WASHED;
            duration = WASHING_TIME;
            inputCount = 4;
        } else if (isSolventByproduct(grade) && named(acid, "water")) {
            result = BedrockOreItem.Grade.SOLVENT_WASHED;
            duration = WASHING_TIME;
            inputCount = 4;
        } else if (isRadByproduct(grade) && named(acid, "water")) {
            result = BedrockOreItem.Grade.RAD_WASHED;
            duration = WASHING_TIME;
            inputCount = 4;
        } else if (grade == BedrockOreItem.Grade.CRUMBS && named(acid, "slop")) {
            result = BedrockOreItem.Grade.BASE_WASHED;
            amount = 1_000;
            inputCount = 64;
        }

        if (result == null) {
            return Optional.empty();
        }
        return Optional.of(new CrystallizerRecipe("crystallizer.celestial_bedrock_ore",
                ingredient(input), inputCount,
                new CrystallizerRecipe.AcidStack(acid, amount, 0), duration, 0.0F,
                ore(result, definition, 1)));
    }

    public static Optional<CombinationOvenRecipe> combination(ItemStack input) {
        CelestialBedrockOres.Definition definition = celestialDefinition(input);
        if (definition == null) {
            return Optional.empty();
        }
        BedrockOreItem.Grade output = roasted(BedrockOreItem.gradeOf(input));
        if (output == null) {
            return Optional.empty();
        }
        return Optional.of(new CombinationOvenRecipe("combination.celestial_bedrock_ore",
                ingredient(input), ore(output, definition, 1),
                new CombinationOvenRecipe.FluidOutput(fluid("vitriol"), 50)));
    }

    public static Optional<ArcFurnaceRecipe> arc(ItemStack input) {
        CelestialBedrockOres.Definition definition = celestialDefinition(input);
        if (definition == null) {
            return Optional.empty();
        }
        BedrockOreItem.Grade grade = BedrockOreItem.gradeOf(input);
        BedrockOreItem.Grade solid = switch (grade) {
            case SULFURIC_BYPRODUCT -> BedrockOreItem.Grade.SULFURIC_ARC;
            case SULFURIC_ROASTED -> BedrockOreItem.Grade.SULFURIC_ARC;
            case SOLVENT_BYPRODUCT -> BedrockOreItem.Grade.SOLVENT_ARC;
            case SOLVENT_ROASTED -> BedrockOreItem.Grade.SOLVENT_ARC;
            case RAD_BYPRODUCT -> BedrockOreItem.Grade.RAD_ARC;
            case RAD_ROASTED -> BedrockOreItem.Grade.RAD_ARC;
            default -> null;
        };
        if (solid != null) {
            int outputCount = switch (grade) {
                case SULFURIC_ROASTED, SOLVENT_ROASTED, RAD_ROASTED -> 4;
                default -> 2;
            };
            return Optional.of(new ArcFurnaceRecipe("arc.celestial_bedrock_ore", ingredient(input),
                    1, ore(solid, definition, outputCount), List.of(), 400));
        }

        CelestialBedrockOres.Output output = switch (grade) {
            case PRIMARY_FIRST -> definition.primary();
            case CRUMBS -> definition.primary();
            case SULFURIC_WASHED -> definition.acid();
            case SOLVENT_WASHED -> definition.solvent();
            case RAD_WASHED -> definition.rad();
            default -> null;
        };
        if (output == null) {
            return Optional.empty();
        }
        int multiplier = switch (grade) {
            case PRIMARY_FIRST -> 5;
            case CRUMBS -> 1;
            default -> 3;
        };
        Optional<FoundryMaterialStack> molten = molten(output, multiplier);
        if (molten.isPresent()) {
            FoundryMaterialStack stack = molten.get();
            return Optional.of(new ArcFurnaceRecipe("arc.celestial_bedrock_ore", ingredient(input),
                    1, ItemStack.EMPTY, List.of(new ArcFurnaceRecipe.MaterialOutput(stack.material(), stack.amount())), 400));
        }
        // ArcFurnaceRecipe.fluidNull(null) in 1.7.10 still registered the
        // recipe and consumed its input.  Its lack of a molten result is part
        // of the original route for non-smeltable materials.
        return Optional.of(new ArcFurnaceRecipe("arc.celestial_bedrock_void", ingredient(input),
                1, ItemStack.EMPTY, List.of(), 400));
    }

    public static Optional<ElectrolyzerMetalRecipe> electrolysis(ItemStack input) {
        CelestialBedrockOres.Definition definition = celestialDefinition(input);
        if (definition == null) {
            return Optional.empty();
        }
        int multiplier = switch (BedrockOreItem.gradeOf(input)) {
            case PRIMARY_FIRST -> 8;
            case CRUMBS -> 2;
            default -> 0;
        };
        if (multiplier == 0) {
            return Optional.empty();
        }

        List<ItemStack> byproducts = new ArrayList<>();
        Optional<FoundryMaterialStack> molten = molten(definition.primary(), multiplier);
        ElectrolyzerMetalRecipe.MaterialOutput output1;
        if (molten.isPresent()) {
            output1 = new ElectrolyzerMetalRecipe.MaterialOutput(molten.get().material().name(), molten.get().amount());
        } else {
            output1 = new ElectrolyzerMetalRecipe.MaterialOutput("slag", FoundryShape.INGOT.q(2));
            byproducts.add(fragment(definition.primary(), multiplier));
        }
        if (BedrockOreItem.gradeOf(input) == BedrockOreItem.Grade.PRIMARY_FIRST) {
            byproducts.add(ore(BedrockOreItem.Grade.CRUMBS, definition, 1));
        }
        return Optional.of(new ElectrolyzerMetalRecipe("electrolyzer.celestial_bedrock_ore",
                ingredient(input), output1, ElectrolyzerMetalRecipe.MaterialOutput.EMPTY,
                20, byproducts));
    }

    public static Optional<PyroOvenRecipe> pyro(ItemStack input) {
        CelestialBedrockOres.Definition definition = celestialDefinition(input);
        if (definition == null) {
            return Optional.empty();
        }
        BedrockOreItem.Grade output = roasted(BedrockOreItem.gradeOf(input));
        if (output == null) {
            return Optional.empty();
        }
        return Optional.of(new PyroOvenRecipe("pyrolysis.celestial_bedrock_ore",
                new PyroOvenRecipe.ItemInput(ingredient(input), 1),
                PyroOvenRecipe.FluidInput.EMPTY, ore(output, definition, 1),
                new PyroOvenRecipe.FluidOutput(fluid("vitriol"), 50), 10));
    }

    public static boolean hasCrystallizerInput(ItemStack input) {
        if (input.isEmpty() || celestialDefinition(input) == null) {
            return false;
        }
        return switch (BedrockOreItem.gradeOf(input)) {
            case BASE, BASE_ROASTED, PRIMARY, PRIMARY_ROASTED, PRIMARY_SULFURIC, PRIMARY_NOSULFURIC,
                    PRIMARY_SOLVENT, PRIMARY_NOSOLVENT, PRIMARY_RAD, PRIMARY_NORAD,
                    CRUMBS, SULFURIC_BYPRODUCT, SULFURIC_ROASTED, SULFURIC_ARC,
                    SOLVENT_BYPRODUCT, SOLVENT_ROASTED, SOLVENT_ARC,
                    RAD_BYPRODUCT, RAD_ROASTED, RAD_ARC -> true;
            default -> false;
        };
    }

    public static List<RecipeHolder<CentrifugeRecipe>> centrifugeJeiRecipes() {
        List<RecipeHolder<CentrifugeRecipe>> recipes = new ArrayList<>();
        forEachInput((key, input) -> centrifuge(input).ifPresent(recipe -> recipes.add(holder(key, "centrifuge", recipe))));
        return List.copyOf(recipes);
    }

    public static List<RecipeHolder<CrystallizerRecipe>> crystallizerJeiRecipes() {
        List<RecipeHolder<CrystallizerRecipe>> recipes = new ArrayList<>();
        for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions()) {
            if (definition.body() == CelestialBedrockOres.Body.KERBIN) {
                continue;
            }
            for (BedrockOreItem.Grade grade : BedrockOreItem.Grade.values()) {
                ItemStack input = ore(grade, definition, 1);
                for (String fluidName : List.of("water", "sulfuric_acid", "solvent", "radiosolvent", "hydrogen", "slop")) {
                    HbmFluidDefinition fluid = HbmFluids.byName(fluidName).orElse(HbmFluids.none());
                    crystallizer(input, new HbmFluidStack(fluid, 1_000, 0)).ifPresent(recipe ->
                            recipes.add(holder(key(definition, grade), "crystallizer_" + fluidName, recipe)));
                }
            }
        }
        return List.copyOf(recipes);
    }

    public static List<RecipeHolder<CombinationOvenRecipe>> combinationJeiRecipes() {
        List<RecipeHolder<CombinationOvenRecipe>> recipes = new ArrayList<>();
        forEachInput((key, input) -> combination(input).ifPresent(recipe -> recipes.add(holder(key, "combination", recipe))));
        return List.copyOf(recipes);
    }

    public static List<RecipeHolder<ArcFurnaceRecipe>> arcJeiRecipes() {
        List<RecipeHolder<ArcFurnaceRecipe>> recipes = new ArrayList<>();
        forEachInput((key, input) -> arc(input).ifPresent(recipe -> recipes.add(holder(key, "arc", recipe))));
        return List.copyOf(recipes);
    }

    public static List<RecipeHolder<ElectrolyzerMetalRecipe>> electrolysisJeiRecipes() {
        List<RecipeHolder<ElectrolyzerMetalRecipe>> recipes = new ArrayList<>();
        forEachInput((key, input) -> electrolysis(input).ifPresent(recipe -> recipes.add(holder(key, "electrolysis", recipe))));
        return List.copyOf(recipes);
    }

    public static List<RecipeHolder<PyroOvenRecipe>> pyroJeiRecipes() {
        List<RecipeHolder<PyroOvenRecipe>> recipes = new ArrayList<>();
        forEachInput((key, input) -> pyro(input).ifPresent(recipe -> recipes.add(holder(key, "pyro", recipe))));
        return List.copyOf(recipes);
    }

    private static void forEachInput(InputConsumer consumer) {
        for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions()) {
            if (definition.body() == CelestialBedrockOres.Body.KERBIN) {
                continue;
            }
            for (BedrockOreItem.Grade grade : BedrockOreItem.Grade.values()) {
                consumer.accept(key(definition, grade), ore(grade, definition, 1));
            }
        }
    }

    private static Ingredient ingredient(ItemStack input) {
        return Ingredient.of(input.copyWithCount(1));
    }

    private static String key(CelestialBedrockOres.Definition definition, BedrockOreItem.Grade grade) {
        return definition.body().id() + "_" + definition.suffix() + "_" + grade.id();
    }

    private static CelestialBedrockOres.Definition celestialDefinition(ItemStack input) {
        CelestialBedrockOres.Definition definition = BedrockOreItem.definitionOf(input);
        // Mainline 1.7.10 had a single global six-fraction route for Kerbin.
        // Body-tagged, per-deposit recipes belong only to space dimensions.
        return definition == null || definition.body() == CelestialBedrockOres.Body.KERBIN ? null : definition;
    }

    private static <T extends Recipe<?>> RecipeHolder<T> holder(String key, String machine, T recipe) {
        return new RecipeHolder<>(ReinhardtsHBM.id("jei/celestial_bedrock_ore/" + machine + "/" + key), recipe);
    }

    @FunctionalInterface
    private interface InputConsumer {
        void accept(String key, ItemStack input);
    }

    private static BedrockOreItem.Grade roasted(BedrockOreItem.Grade grade) {
        return switch (grade) {
            case BASE -> BedrockOreItem.Grade.BASE_ROASTED;
            case PRIMARY -> BedrockOreItem.Grade.PRIMARY_ROASTED;
            case SULFURIC_BYPRODUCT -> BedrockOreItem.Grade.SULFURIC_ROASTED;
            case SOLVENT_BYPRODUCT -> BedrockOreItem.Grade.SOLVENT_ROASTED;
            case RAD_BYPRODUCT -> BedrockOreItem.Grade.RAD_ROASTED;
            default -> null;
        };
    }

    private static boolean isSulfuricByproduct(BedrockOreItem.Grade grade) {
        return grade == BedrockOreItem.Grade.SULFURIC_BYPRODUCT || grade == BedrockOreItem.Grade.SULFURIC_ROASTED
                || grade == BedrockOreItem.Grade.SULFURIC_ARC;
    }

    private static boolean isSolventByproduct(BedrockOreItem.Grade grade) {
        return grade == BedrockOreItem.Grade.SOLVENT_BYPRODUCT || grade == BedrockOreItem.Grade.SOLVENT_ROASTED
                || grade == BedrockOreItem.Grade.SOLVENT_ARC;
    }

    private static boolean isRadByproduct(BedrockOreItem.Grade grade) {
        return grade == BedrockOreItem.Grade.RAD_BYPRODUCT || grade == BedrockOreItem.Grade.RAD_ROASTED
                || grade == BedrockOreItem.Grade.RAD_ARC;
    }

    private static boolean named(HbmFluidDefinition fluid, String name) {
        return fluid != null && fluid.name().equals(name);
    }

    private static HbmFluidDefinition fluid(String name) {
        return HbmFluids.byName(name).orElse(HbmFluids.none());
    }

    private static ItemStack ore(BedrockOreItem.Grade grade, CelestialBedrockOres.Definition definition, int count) {
        return BedrockOreItem.stackFor(HbmItems.BEDROCK_ORE_NEW, grade, definition, count);
    }

    /** Source {@code ItemBedrockOreNew.extract}: one source output unit is one fragment. */
    private static ItemStack fragment(CelestialBedrockOres.Output output, int multiplier) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ReinhardtsHBM.MOD_ID,
                BedrockOreFragments.independentItemPath(output.material()));
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == net.minecraft.world.item.Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, Math.min((int) Math.ceil(output.amount() * (double) multiplier), 64));
    }

    /** Source {@code ItemBedrockOreNew.toFluid}: fragment quanta (8) times source output amount. */
    private static Optional<FoundryMaterialStack> molten(CelestialBedrockOres.Output output, int multiplier) {
        return FoundryMaterial.byName(output.material())
                .filter(material -> material.behavior() == FoundryMaterial.SmeltingBehavior.SMELTABLE)
                .map(material -> new FoundryMaterialStack(material,
                        FoundryShape.NUGGET.q((int) Math.ceil(output.amount() * (double) multiplier))));
    }
}

package com.reinhardt.hbm.recipe;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Restores the mainline 1.7.10 wildcard shredder recipe for the generic
 * bedrock-ore grades. Body-tagged space ores are excluded to preserve the
 * mainline recipe behavior.
 */
public final class BedrockOreShredderProcessing {
    private BedrockOreShredderProcessing() {
    }

    public static Optional<RecipeHolder<ShredderRecipe>> shredder(ItemStack input) {
        if (input.isEmpty()
                || !input.is(HbmItems.BEDROCK_ORE_NEW.get())
                || BedrockOreItem.definitionOf(input) != null) {
            return Optional.empty();
        }
        return Optional.ofNullable(Recipes.CACHE.byVariant().get(
                new Key(BedrockOreItem.typeOf(input), BedrockOreItem.gradeOf(input))));
    }

    public static List<RecipeHolder<ShredderRecipe>> shredderJeiRecipes() {
        return Recipes.CACHE.jeiRecipes();
    }

    private static Cache createCache() {
        Map<Key, RecipeHolder<ShredderRecipe>> recipes = new LinkedHashMap<>();
        for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
            for (BedrockOreItem.Grade grade : BedrockOreItem.Grade.values()) {
                ItemStack input = BedrockOreItem.stackFor(HbmItems.BEDROCK_ORE_NEW, grade, type);
                recipes.put(new Key(type, grade), shredderHolder(input, type, grade));
            }
        }
        return new Cache(Collections.unmodifiableMap(recipes), List.copyOf(recipes.values()));
    }

    private static RecipeHolder<ShredderRecipe> shredderHolder(ItemStack input,
                                                               BedrockOreItem.Type type,
                                                               BedrockOreItem.Grade grade) {
        ShredderRecipe recipe = new ShredderRecipe("shredder.bedrock_ore",
                Ingredient.of(input.copyWithCount(1)), 1, new ItemStack(Items.GRAVEL));
        return new RecipeHolder<>(ReinhardtsHBM.id("jei/bedrock_ore/shredder_" + type.id() + "_" + grade.id()), recipe);
    }

    private record Key(BedrockOreItem.Type type, BedrockOreItem.Grade grade) {
    }

    private record Cache(Map<Key, RecipeHolder<ShredderRecipe>> byVariant,
                         List<RecipeHolder<ShredderRecipe>> jeiRecipes) {
    }

    private static final class Recipes {
        private static final Cache CACHE = createCache();
    }
}

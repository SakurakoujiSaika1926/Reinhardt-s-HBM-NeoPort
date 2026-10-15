package com.reinhardt.hbm.recipe;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.LegacyHotItem;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/**
 * Exact replacement for the ten metadata-specific 1.7.10 furnace entries for
 * {@code ingot_steel_dusted}. Modern item components carry the forged grade,
 * so a normal data recipe cannot preserve it in the output. This recipe keeps
 * the input grade, discards any previous heat value, and applies the legacy
 * fixed furnace heat of 100 ticks.
 */
public final class DustedSteelSmeltingRecipe extends SmeltingRecipe {
    private static final ResourceLocation ITEM_ID = ReinhardtsHBM.id("ingot_steel_dusted");
    private static final int LEGACY_FURNACE_HEAT = 100;

    public DustedSteelSmeltingRecipe() {
        super("legacy_dusted_steel_heating", CookingBookCategory.MISC, gradeIngredient(),
                heatedStack(0), 1.0F, 200);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return !input.item().isEmpty() && BuiltInRegistries.ITEM.getKey(input.item().getItem()).equals(ITEM_ID);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        if (!matches(input, null)) {
            return ItemStack.EMPTY;
        }
        return heatedStack(LegacyHotItem.grade(input.item()));
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(gradeIngredient());
        return ingredients;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HbmRecipeTypes.DUSTED_STEEL_SMELTING_SERIALIZER.get();
    }

    private static Ingredient gradeIngredient() {
        Ingredient[] grades = new Ingredient[10];
        for (int grade = 0; grade <= 9; grade++) {
            ItemStack display = new ItemStack(dustedSteel());
            LegacyHotItem.withGrade(display, grade);
            grades[grade] = DataComponentIngredient.of(false, display);
        }
        return CompoundIngredient.of(grades);
    }

    private static ItemStack heatedStack(int grade) {
        ItemStack result = new ItemStack(dustedSteel());
        LegacyHotItem.withGrade(result, grade);
        if (!(result.getItem() instanceof LegacyHotItem hot)) {
            throw new IllegalStateException(ITEM_ID + " is not registered as LegacyHotItem");
        }
        hot.setHeat(result, LEGACY_FURNACE_HEAT);
        return result;
    }

    private static Item dustedSteel() {
        Item item = BuiltInRegistries.ITEM.get(ITEM_ID);
        if (BuiltInRegistries.ITEM.getKey(item).equals(ITEM_ID)) {
            return item;
        }
        throw new IllegalStateException("Missing registered item " + ITEM_ID);
    }

    public static final class Serializer implements RecipeSerializer<DustedSteelSmeltingRecipe> {
        private static final MapCodec<DustedSteelSmeltingRecipe> CODEC = MapCodec.unit(DustedSteelSmeltingRecipe::new);
        private static final StreamCodec<RegistryFriendlyByteBuf, DustedSteelSmeltingRecipe> STREAM_CODEC =
                new StreamCodec<>() {
                    @Override
                    public DustedSteelSmeltingRecipe decode(RegistryFriendlyByteBuf buffer) {
                        return new DustedSteelSmeltingRecipe();
                    }

                    @Override
                    public void encode(RegistryFriendlyByteBuf buffer, DustedSteelSmeltingRecipe recipe) {
                    }
                };

        @Override
        public MapCodec<DustedSteelSmeltingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, DustedSteelSmeltingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

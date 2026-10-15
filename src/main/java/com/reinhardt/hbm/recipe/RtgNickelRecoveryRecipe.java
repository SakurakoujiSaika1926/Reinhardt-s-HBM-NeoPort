package com.reinhardt.hbm.recipe;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.item.RtgDepletedPelletItem;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/**
 * 1.7.10 registered the cobalt RTG recovery only when another mod supplied an
 * {@code ingotNickel} entry, then returned that entry directly.  Recipe JSON
 * cannot express a tag-selected result, so preserve that conditional behavior
 * here with the modern common nickel-ingot tag.
 */
public final class RtgNickelRecoveryRecipe extends CustomRecipe {
    public static final TagKey<Item> NICKEL_INGOTS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/nickel")
    );
    private static final String DEPLETED_MATERIAL_TAG = "rtg_depleted_material";
    private static final String NICKEL = "nickel";

    public RtgNickelRecoveryRecipe() {
        super(CraftingBookCategory.MISC);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return onlyNickelPellet(input) && nickelResult().isPresent();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return onlyNickelPellet(input) ? nickelResult().orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return nickelResult().orElse(ItemStack.EMPTY);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(DataComponentIngredient.of(false, nickelPellet()));
        return ingredients;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HbmRecipeTypes.RTG_NICKEL_RECOVERY_SERIALIZER.get();
    }

    public static ItemStack nickelPellet() {
        return RtgDepletedPelletItem.stackFor((RtgDepletedPelletItem) HbmItems.PELLET_RTG_DEPLETED.get(), NICKEL);
    }

    public static java.util.Optional<ItemStack> nickelResult() {
        return BuiltInRegistries.ITEM.getTag(NICKEL_INGOTS)
                .flatMap(entries -> entries.stream().findFirst())
                .map(entry -> new ItemStack(entry.value(), 2));
    }

    private static boolean onlyNickelPellet(CraftingInput input) {
        ItemStack found = ItemStack.EMPTY;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (!found.isEmpty()) {
                return false;
            }
            found = stack;
        }
        if (!found.is(HbmItems.PELLET_RTG_DEPLETED.get())) {
            return false;
        }
        CompoundTag data = found.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return NICKEL.equals(data.getString(DEPLETED_MATERIAL_TAG));
    }

    public static final class Serializer implements RecipeSerializer<RtgNickelRecoveryRecipe> {
        private static final MapCodec<RtgNickelRecoveryRecipe> CODEC = MapCodec.unit(RtgNickelRecoveryRecipe::new);
        private static final StreamCodec<RegistryFriendlyByteBuf, RtgNickelRecoveryRecipe> STREAM_CODEC =
                new StreamCodec<>() {
                    @Override
                    public RtgNickelRecoveryRecipe decode(RegistryFriendlyByteBuf buffer) {
                        return new RtgNickelRecoveryRecipe();
                    }

                    @Override
                    public void encode(RegistryFriendlyByteBuf buffer, RtgNickelRecoveryRecipe recipe) {
                    }
                };

        @Override
        public MapCodec<RtgNickelRecoveryRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RtgNickelRecoveryRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

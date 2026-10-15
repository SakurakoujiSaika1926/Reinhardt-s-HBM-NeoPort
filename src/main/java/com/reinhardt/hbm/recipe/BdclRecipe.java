package com.reinhardt.hbm.recipe;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.item.HbmFluidContainerItem;
import com.reinhardt.hbm.item.LegacyCrayonItem;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.Optional;

/**
 * 1.7.10's BDCL recipe accepted every legacy tar container and any 1000mB
 * water container. A vanilla JSON ingredient cannot express either predicate.
 */
public final class BdclRecipe extends CustomRecipe {
    private static final int WATER_AMOUNT = 1_000;
    private static final TagKey<Item> WHITE_DYES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "dyes/white"));

    public BdclRecipe() {
        super(CraftingBookCategory.MISC);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return state(input).valid();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return state(input).valid() ? new ItemStack(HbmItems.BDCL.get()) : ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 3;
    }

    /**
     * This is a normal player-facing crafting recipe. {@link CustomRecipe} defaults to
     * special, which makes vanilla's recipe-book and JEI refuse to render it even though
     * {@link #getIngredients()} supplies a complete displayable ingredient list.
     */
    @Override
    public boolean isSpecial() {
        return false;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return new ItemStack(HbmItems.BDCL.get());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.is(Items.WATER_BUCKET)) {
                remaining.set(slot, new ItemStack(Items.BUCKET));
            } else if (isWaterContainer(stack)) {
                Optional<ItemStack> drained = drainWater(stack);
                if (drained.isPresent()) {
                    remaining.set(slot, drained.get());
                }
            }
        }
        return remaining;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(Ingredient.of(
                HbmItems.OIL_TAR.get(),
                HbmItems.OIL_TAR_CRACK.get(),
                HbmItems.OIL_TAR_COAL.get(),
                HbmItems.OIL_TAR_WOOD.get()
        ));
        // JEI needs a concrete stack here. A generic filled tank has no fluid component and
        // therefore advertises an impossible input; the actual matcher below remains open to
        // every compatible container holding exactly one bucket of water.
        ingredients.add(CompoundIngredient.of(
                Ingredient.of(Items.WATER_BUCKET),
                DataComponentIngredient.of(false, HbmFluidContainerItem.makeFull(
                        HbmItems.FLUID_TANK_FULL::get,
                        HbmFluids.byName("water").orElseThrow()
                ))
        ));
        ingredients.add(CompoundIngredient.of(
                Ingredient.of(WHITE_DYES),
                Ingredient.of(
                        HbmItems.CHEMICAL_DYE_ITEMS.get("white").get(),
                        HbmItems.FLUORITE.get()
                ),
                DataComponentIngredient.of(false, LegacyCrayonItem.stackFor(HbmItems.CRAYON.get(), 15))
        ));
        return ingredients;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HbmRecipeTypes.BDCL_SERIALIZER.get();
    }

    private static State state(CraftingInput input) {
        int tar = 0;
        int water = 0;
        int dye = 0;
        int total = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            total++;
            if (isTar(stack)) {
                tar++;
            } else if (isWaterContainer(stack)) {
                water++;
            } else if (isWhiteDye(stack)) {
                dye++;
            } else {
                return State.INVALID;
            }
        }
        return total == 3 && tar == 1 && water == 1 && dye == 1 ? State.VALID : State.INVALID;
    }

    private static boolean isTar(ItemStack stack) {
        return stack.is(HbmItems.OIL_TAR.get())
                || stack.is(HbmItems.OIL_TAR_CRACK.get())
                || stack.is(HbmItems.OIL_TAR_COAL.get())
                || stack.is(HbmItems.OIL_TAR_WOOD.get());
    }

    private static boolean isWaterContainer(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET)
                || fluidHandlerWithExactly(stack, HbmFluids.byName("water").orElse(HbmFluids.none()), WATER_AMOUNT).isPresent();
    }

    private static boolean isWhiteDye(ItemStack stack) {
        return stack.is(WHITE_DYES)
                || stack.is(HbmItems.CHEMICAL_DYE_ITEMS.get("white").get())
                || stack.is(HbmItems.FLUORITE.get())
                || (stack.is(HbmItems.CRAYON.get()) && LegacyCrayonItem.variantOf(stack) == 15);
    }

    private static Optional<IFluidHandlerItem> fluidHandlerWithExactly(ItemStack stack,
                                                                        com.reinhardt.hbm.fluid.HbmFluidDefinition fluid,
                                                                        int amount) {
        if (stack.isEmpty() || fluid.isNone()) {
            return Optional.empty();
        }
        Optional<IFluidHandlerItem> optional = FluidUtil.getFluidHandler(stack.copyWithCount(1));
        if (optional.isEmpty()) {
            return Optional.empty();
        }
        IFluidHandlerItem handler = optional.get();
        int containedAmount = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack contained = handler.getFluidInTank(tank);
            if (contained.isEmpty()) {
                continue;
            }
            if (HbmFluids.fromNeoFluid(contained.getFluid()).orElse(HbmFluids.none()) != fluid) {
                return Optional.empty();
            }
            containedAmount += contained.getAmount();
        }
        if (containedAmount != amount) {
            return Optional.empty();
        }
        FluidStack simulated = handler.drain(HbmFluids.toNeoStack(fluid, amount), IFluidHandler.FluidAction.SIMULATE);
        return simulated.getAmount() == amount ? optional : Optional.empty();
    }

    private static Optional<ItemStack> drainWater(ItemStack stack) {
        var water = HbmFluids.byName("water").orElse(HbmFluids.none());
        Optional<IFluidHandlerItem> optional = fluidHandlerWithExactly(stack, water, WATER_AMOUNT);
        if (optional.isEmpty()) {
            return Optional.empty();
        }
        IFluidHandlerItem handler = optional.get();
        FluidStack drained = handler.drain(HbmFluids.toNeoStack(water, WATER_AMOUNT), IFluidHandler.FluidAction.EXECUTE);
        if (drained.getAmount() != WATER_AMOUNT) {
            return Optional.empty();
        }
        ItemStack result = handler.getContainer().copy();
        result.setCount(1);
        return result.isEmpty() ? Optional.empty() : Optional.of(result);
    }

    private enum State {
        VALID,
        INVALID;

        private boolean valid() {
            return this == VALID;
        }
    }

    public static final class Serializer implements RecipeSerializer<BdclRecipe> {
        private static final MapCodec<BdclRecipe> CODEC = MapCodec.unit(BdclRecipe::new);
        private static final StreamCodec<RegistryFriendlyByteBuf, BdclRecipe> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public BdclRecipe decode(RegistryFriendlyByteBuf buffer) {
                return new BdclRecipe();
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, BdclRecipe recipe) {
            }
        };

        @Override
        public MapCodec<BdclRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BdclRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

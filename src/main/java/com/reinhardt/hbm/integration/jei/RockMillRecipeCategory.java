package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.recipe.RockMillRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class RockMillRecipeCategory implements IRecipeCategory<RecipeHolder<RockMillRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public RockMillRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_ROCKMILL.get()));
    }

    @Override
    public RecipeType<RecipeHolder<RockMillRecipe>> getRecipeType() {
        return HbmJeiPlugin.ROCK_MILL;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.rock_mill");
    }

    @Override
    public IDrawable getBackground() {
        return this.background;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RockMillRecipe> holder, IFocusGroup focuses) {
        RockMillRecipe recipe = holder.value();
        int inputCount = (recipe.input().isPresent() ? 1 : 0) + (recipe.inputFluid().isPresent() ? 1 : 0);
        int outputCount = recipe.outputs().size() + (recipe.outputFluid().isPresent() ? 1 : 0);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.generic(builder, inputCount, outputCount);
        if (recipe.input().isPresent()) {
            RockMillRecipe.CountedIngredient required = recipe.input().get();
            List<ItemStack> inputs = Arrays.stream(required.ingredient().getItems())
                    .map(ItemStack::copy)
                    .peek(stack -> stack.setCount(required.count()))
                    .toList();
            builder.addInputSlot(8, 8)
                    .addItemStacks(inputs);
        }

        int totalWeight = recipe.outputs().stream().mapToInt(RockMillRecipe.WeightedOutput::weight).sum();
        for (int index = 0; index < recipe.outputs().size(); index++) {
            RockMillRecipe.WeightedOutput output = recipe.outputs().get(index);
            double chance = output.weight() * 100.0D / totalWeight;
            builder.addOutputSlot(104 + index % 3 * 18, 8 + index / 3 * 18)
                    .addItemStack(output.stack().copy())
                    .addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable(
                            "jei.reinhardtshbm.rock_mill.weight",
                            String.format(Locale.ROOT, "%.1f", chance))));
        }
        if (recipe.inputFluid().isPresent()) {
            addFluid(builder.addInputSlot(8, 40), recipe.inputFluid().get());
        }
        if (recipe.outputFluid().isPresent()) {
            addFluid(builder.addOutputSlot(106, 40), recipe.outputFluid().get());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_ROCKMILL.get()));
    }

    @Override
    public void draw(RecipeHolder<RockMillRecipe> recipe,
                     mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlots,
                     GuiGraphics graphics, double mouseX, double mouseY) {
        RockMillRecipe value = recipe.value();
        LegacyNeiPanel.drawGeneric(graphics,
                (value.input().isPresent() ? 1 : 0) + (value.inputFluid().isPresent() ? 1 : 0),
                value.outputs().size() + (value.outputFluid().isPresent() ? 1 : 0), false);
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot,
                                 RockMillRecipe.FluidStack stack) {
        Fluid fluid = HbmFluids.toNeoFluid(stack.type());
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, stack.amount()), false, 16, 16)
                .addFluidStack(fluid, stack.amount());
        HbmJeiFluidTooltips.addTo(slot);
    }
}

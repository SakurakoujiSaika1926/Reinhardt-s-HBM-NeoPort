package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.PurexRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.Arrays;
import java.util.List;

public class PurexRecipeCategory implements IRecipeCategory<RecipeHolder<PurexRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public PurexRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_PUREX.get()));
    }

    @Override
    public RecipeType<RecipeHolder<PurexRecipe>> getRecipeType() {
        return HbmJeiPlugin.PUREX;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.purex");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<PurexRecipe> holder, IFocusGroup focuses) {
        PurexRecipe recipe = holder.value();
        int inputs = recipe.inputFluids().size() + recipe.inputItems().size();
        int outputs = (recipe.outputFluids().isEmpty() ? 0 : 1) + recipe.outputItems().size();
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.generic(builder, inputs, outputs);
        for (int index = 0; index < recipe.inputFluids().size(); index++) {
            addFluid(builder.addInputSlot(8 + index * 18, 18), recipe.inputFluids().get(index));
        }
        if (!recipe.outputFluids().isEmpty()) {
            addFluid(builder.addOutputSlot(116, 36), recipe.outputFluids().getFirst());
        }
        for (int index = 0; index < recipe.inputItems().size(); index++) {
            PurexRecipe.CountedIngredient ingredient = recipe.inputItems().get(index);
            List<ItemStack> inputStacks = stacks(ingredient.ingredient().getItems());
            inputStacks.forEach(stack -> stack.setCount(ingredient.count()));
            builder.addInputSlot(8, 90 + index * 18).addItemStacks(inputStacks);
        }
        for (int index = 0; index < recipe.outputItems().size(); index++) {
            PurexRecipe.PurexItemOutput output = recipe.outputItems().get(index);
            builder.addOutputSlot(80 + (index % 3) * 18, 36 + (index / 3) * 18)
                    .addItemStack(output.stack().copy())
                    .addRichTooltipCallback((view, tooltip) -> {
                        if (output.chance() < 1.0F) {
                            tooltip.add(Component.literal((int) (output.chance() * 1000.0F) / 10.0F + "%"));
                        }
                    });
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_PUREX.get()));
    }

    @Override
    public void draw(RecipeHolder<PurexRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        PurexRecipe value = recipe.value();
        LegacyNeiPanel.drawGeneric(guiGraphics, value.inputFluids().size() + value.inputItems().size(),
                (value.outputFluids().isEmpty() ? 0 : 1) + value.outputItems().size(), false);
    }

    private static List<ItemStack> stacks(ItemStack[] stacks) {
        return Arrays.stream(stacks).map(ItemStack::copy).toList();
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, PurexRecipe.PurexFluidStack stack) {
        Fluid fluid = HbmFluids.toNeoFluid(stack.type());
        if (fluid == Fluids.EMPTY) {
            return;
        }
        // NEI's generic recipe sheet rendered fluids as ItemFluidIcon entries: one 16x16
        // recipe slot, not the 16x52 tank from PUREX's actual machine GUI.
        slot.setFluidRenderer(Math.max(1, stack.amount()), false, 16, 16).addFluidStack(fluid, stack.amount());
        HbmJeiFluidTooltips.addTo(slot);
    }
}

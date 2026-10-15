package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.CombinationOvenRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class CombinationOvenRecipeCategory implements IRecipeCategory<RecipeHolder<CombinationOvenRecipe>> {
    private static final int TANK_CAPACITY = 1_000;

    private final IDrawable background;
    private final IDrawable icon;

    public CombinationOvenRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.FURNACE_COMBINATION.get()));
    }

    @Override
    public RecipeType<RecipeHolder<CombinationOvenRecipe>> getRecipeType() {
        return HbmJeiPlugin.COMBINATION_OVEN;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.furnace_combination");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CombinationOvenRecipe> holder, IFocusGroup focuses) {
        CombinationOvenRecipe recipe = holder.value();
        int outputs = (recipe.hasItemOutput() ? 1 : 0) + (recipe.hasFluid() ? 1 : 0);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, outputs);
        builder.addInputSlot(26, 36)
                .addIngredients(recipe.input());

        if (recipe.hasItemOutput()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 89, 36)
                    .addItemStack(recipe.output().copy());
        }
        if (recipe.hasFluid()) {
            addFluid(builder.addOutputSlot(118, 18), recipe.fluid().fluid(), recipe.fluid().amount());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.FURNACE_COMBINATION.get()));
    }

    @Override
    public void draw(RecipeHolder<CombinationOvenRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        CombinationOvenRecipe value = recipe.value();
        LegacyNeiPanel.drawUniversal(guiGraphics, 1,
                (value.hasItemOutput() ? 1 : 0) + (value.hasFluid() ? 1 : 0));
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16)
                .addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

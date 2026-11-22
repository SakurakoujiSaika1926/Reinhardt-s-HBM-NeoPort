package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.registry.HbmBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class IcfWorkRecipeCategory implements IRecipeCategory<IcfWorkJeiRecipe> {
    private final IDrawable background;
    private final IDrawable icon;

    public IcfWorkRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.ICF.get()));
    }

    @Override
    public RecipeType<IcfWorkJeiRecipe> getRecipeType() {
        return HbmJeiPlugin.ICF_WORK;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.icf_work");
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
    public void setRecipe(IRecipeLayoutBuilder builder, IcfWorkJeiRecipe recipe, IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, 1);
        builder.addInputSlot(48, 24).addItemStacks(recipe.fuelPellets());
        builder.addOutputSlot(102, 24).addItemStack(recipe.depletedPellet().copy());
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.ICF.get()));
    }

    @Override
    public void draw(IcfWorkJeiRecipe recipe,
                     mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 1, 1);
    }
}

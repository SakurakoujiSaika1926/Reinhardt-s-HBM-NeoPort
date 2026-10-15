package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.registry.HbmBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class WatzConstructionRecipeCategory implements IRecipeCategory<WatzConstructionJeiRecipe> {
    private final IDrawable background;
    private final IDrawable icon;

    public WatzConstructionRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.STRUCT_WATZ_CORE.get()));
    }

    @Override
    public RecipeType<WatzConstructionJeiRecipe> getRecipeType() {
        return HbmJeiPlugin.WATZ_CONSTRUCTION;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.watz_construction");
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
    public void setRecipe(IRecipeLayoutBuilder builder, WatzConstructionJeiRecipe recipe, IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, recipe.materials().size() + 1, 1);
        for (int i = 0; i < recipe.materials().size(); i++) {
            int x = 4 + i % 3 * 18;
            int y = 8 + i / 3 * 18;
            builder.addInputSlot(x, y).addItemStack(recipe.materials().get(i).copy());
        }
        builder.addInputSlot(74, 17).addItemStack(recipe.tool().copy());
        builder.addOutputSlot(147, 17).addItemStack(recipe.result().copy());
        LegacyNeiPanel.addMachine(rawBuilder, recipe.core().copy());
    }

    @Override
    public void draw(WatzConstructionJeiRecipe recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, recipe.materials().size() + 1, 1);
    }
}

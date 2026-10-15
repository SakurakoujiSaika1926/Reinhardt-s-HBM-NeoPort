package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.ExposureChamberRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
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

import java.util.Arrays;
import java.util.List;

public class ExposureChamberRecipeCategory implements IRecipeCategory<RecipeHolder<ExposureChamberRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public ExposureChamberRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_EXPOSURE_CHAMBER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<ExposureChamberRecipe>> getRecipeType() {
        return HbmJeiPlugin.EXPOSURE_CHAMBER;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.machine_exposure_chamber");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ExposureChamberRecipe> holder, IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 2, 1);
        ExposureChamberRecipe recipe = holder.value();
        builder.addInputSlot(8, 18).addItemStacks(stacks(recipe.particle().getItems()));
        builder.addInputSlot(80, 36).addItemStacks(stacks(recipe.ingredient().getItems()));
        builder.addOutputSlot(116, 36).addItemStack(recipe.output().copy());
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_EXPOSURE_CHAMBER.get()));
    }

    @Override
    public void draw(RecipeHolder<ExposureChamberRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 2, 1);
    }

    private static List<ItemStack> stacks(ItemStack[] stacks) {
        return Arrays.stream(stacks).map(ItemStack::copy).toList();
    }
}

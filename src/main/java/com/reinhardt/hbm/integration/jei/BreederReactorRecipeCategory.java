package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.BreederReactorRecipe;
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

public class BreederReactorRecipeCategory implements IRecipeCategory<RecipeHolder<BreederReactorRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public BreederReactorRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_REACTOR_BREEDING.get()));
    }

    @Override
    public RecipeType<RecipeHolder<BreederReactorRecipe>> getRecipeType() {
        return HbmJeiPlugin.BREEDER_REACTOR;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.breeder_reactor");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<BreederReactorRecipe> holder, IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, 1);
        BreederReactorRecipe recipe = holder.value();
        List<ItemStack> inputs = Arrays.stream(recipe.ingredient().getItems())
                .map(ItemStack::copy)
                .toList();
        builder.addInputSlot(35, 35).addItemStacks(inputs);
        builder.addOutputSlot(125, 35).addItemStack(recipe.result().copy());
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_REACTOR_BREEDING.get()));
    }

    @Override
    public void draw(RecipeHolder<BreederReactorRecipe> holder, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 1, 1);
    }
}

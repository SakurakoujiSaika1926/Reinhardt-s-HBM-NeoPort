package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.ParticleAcceleratorRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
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

public class ParticleAcceleratorRecipeCategory implements IRecipeCategory<RecipeHolder<ParticleAcceleratorRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public ParticleAcceleratorRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.PA_DETECTOR.get()));
    }

    @Override
    public RecipeType<RecipeHolder<ParticleAcceleratorRecipe>> getRecipeType() {
        return HbmJeiPlugin.PARTICLE_ACCELERATOR;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.particle_accelerator");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ParticleAcceleratorRecipe> holder, IFocusGroup focuses) {
        ParticleAcceleratorRecipe recipe = holder.value();
        int outputCount = recipe.output2().isEmpty() ? 1 : 2;
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 2, outputCount);
        builder.addInputSlot(62, 18).addItemStacks(stacks(recipe.input1().getItems()));
        builder.addInputSlot(80, 18).addItemStacks(stacks(recipe.input2().getItems()));
        builder.addOutputSlot(62, 45).addItemStack(recipe.output1().copy());
        if (!recipe.output2().isEmpty()) {
            builder.addOutputSlot(80, 45).addItemStack(recipe.output2().copy());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.PA_DETECTOR.get()));
    }

    @Override
    public void draw(RecipeHolder<ParticleAcceleratorRecipe> holder, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 2, holder.value().output2().isEmpty() ? 1 : 2);
    }

    private static List<ItemStack> stacks(ItemStack[] stacks) {
        return Arrays.stream(stacks).map(ItemStack::copy).toList();
    }
}

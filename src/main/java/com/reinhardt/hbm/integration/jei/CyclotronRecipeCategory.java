package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.CyclotronRecipe;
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

public class CyclotronRecipeCategory implements IRecipeCategory<RecipeHolder<CyclotronRecipe>> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/jei/gui_nei_cyclotron.png");

    private final IDrawable background;
    private final IDrawable icon;

    public CyclotronRecipeCategory(IGuiHelper helper) {
        this.background = helper.createDrawable(TEXTURE, 5, 11, 166, 65);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_CYCLOTRON.get()));
    }

    @Override
    public RecipeType<RecipeHolder<CyclotronRecipe>> getRecipeType() {
        return HbmJeiPlugin.CYCLOTRON;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.machine_cyclotron");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CyclotronRecipe> holder, IFocusGroup focuses) {
        CyclotronRecipe recipe = holder.value();
        builder.addInputSlot(21, 24).addItemStacks(stacks(recipe.particle().getItems()));
        builder.addInputSlot(75, 24).addItemStacks(stacks(recipe.input().getItems()));
        builder.addOutputSlot(129, 24).addItemStack(recipe.output().copy());
    }

    @Override
    public void draw(RecipeHolder<CyclotronRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        // The legacy cyclotron NEI sheet contains the static process display.
    }

    private static List<ItemStack> stacks(ItemStack[] stacks) {
        return Arrays.stream(stacks).map(ItemStack::copy).toList();
    }
}

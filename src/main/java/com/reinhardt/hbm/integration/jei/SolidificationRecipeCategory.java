package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.SolidificationRecipe;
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

public class SolidificationRecipeCategory implements IRecipeCategory<RecipeHolder<SolidificationRecipe>> {
    private static final int TANK_CAPACITY = 1_000;

    private final IDrawable background;
    private final IDrawable icon;

    public SolidificationRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_SOLIDIFIER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<SolidificationRecipe>> getRecipeType() {
        return HbmJeiPlugin.SOLIDIFICATION;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_solidifier");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<SolidificationRecipe> holder, IFocusGroup focuses) {
        SolidificationRecipe recipe = holder.value();
        int outputs = recipe.output().isEmpty() ? 0 : 1;
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, outputs);
        Fluid fluid = HbmFluids.toNeoFluid(recipe.input().fluid());
        if (fluid != Fluids.EMPTY) {
            var slot = builder.addInputSlot(35, 36)
                .setFluidRenderer(Math.max(1, recipe.input().amount()), false, 16, 16)
                    .addFluidStack(fluid, recipe.input().amount());
            HbmJeiFluidTooltips.addTo(slot);
        }

        if (!recipe.output().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 71, 45)
                    .addItemStack(recipe.output().copy());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_SOLIDIFIER.get()));
    }

    @Override
    public void draw(RecipeHolder<SolidificationRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 1, recipe.value().output().isEmpty() ? 0 : 1);
    }
}

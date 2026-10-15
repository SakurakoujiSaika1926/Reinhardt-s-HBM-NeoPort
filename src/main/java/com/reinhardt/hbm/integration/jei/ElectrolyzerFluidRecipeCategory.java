package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.ElectrolyzerFluidRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class ElectrolyzerFluidRecipeCategory implements IRecipeCategory<RecipeHolder<ElectrolyzerFluidRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public ElectrolyzerFluidRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_ELECTROLYSER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<ElectrolyzerFluidRecipe>> getRecipeType() {
        return HbmJeiPlugin.ELECTROLYZER_FLUID;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.electrolyzer_fluid");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ElectrolyzerFluidRecipe> holder, IFocusGroup focuses) {
        ElectrolyzerFluidRecipe recipe = holder.value();
        int outputs = 2 + recipe.byproducts().size();
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, outputs);
        addFluid(builder, RecipeIngredientRole.INPUT, 42, 18, recipe.input().fluid(), recipe.input().amount());
        addFluid(builder, RecipeIngredientRole.OUTPUT, 96, 18, recipe.output1().fluid(), recipe.output1().amount());
        addFluid(builder, RecipeIngredientRole.OUTPUT, 116, 18, recipe.output2().fluid(), recipe.output2().amount());
        for (int i = 0; i < recipe.byproducts().size(); i++) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 154, 18 + i * 18).addItemStack(recipe.byproducts().get(i).copy());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_ELECTROLYSER.get()));
    }

    @Override
    public void draw(RecipeHolder<ElectrolyzerFluidRecipe> holder, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     net.minecraft.client.gui.GuiGraphics graphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(graphics, 1, 2 + holder.value().byproducts().size());
    }

    private static void addFluid(IRecipeLayoutBuilder builder, RecipeIngredientRole role, int x, int y, com.reinhardt.hbm.fluid.HbmFluidDefinition fluid, int amount) {
        Fluid neoFluid = HbmFluids.toNeoFluid(fluid);
        if (neoFluid != Fluids.EMPTY && amount > 0) {
            var slot = builder.addSlot(role, x, y).setFluidRenderer(Math.max(1, amount), false, 16, 16).addFluidStack(neoFluid, amount);
            HbmJeiFluidTooltips.addTo(slot);
        }
    }
}

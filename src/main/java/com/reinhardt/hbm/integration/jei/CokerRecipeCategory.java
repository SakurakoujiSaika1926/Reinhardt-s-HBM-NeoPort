package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.CokerRecipe;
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

public class CokerRecipeCategory implements IRecipeCategory<RecipeHolder<CokerRecipe>> {
    private static final int TANK_CAPACITY = 1_000;

    private final IDrawable background;
    private final IDrawable icon;

    public CokerRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_COKER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<CokerRecipe>> getRecipeType() {
        return HbmJeiPlugin.COKER;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_coker");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CokerRecipe> holder, IFocusGroup focuses) {
        CokerRecipe recipe = holder.value();
        int outputs = (recipe.output().isEmpty() ? 0 : 1) + (recipe.hasByproduct() ? 1 : 0);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, outputs);
        addFluid(builder.addInputSlot(35, 18), recipe.input().fluid(), recipe.input().amount());

        if (!recipe.output().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 97, 27)
                    .addItemStack(recipe.output().copy());
        }
        if (recipe.hasByproduct()) {
            addFluid(builder.addOutputSlot(125, 18), recipe.byproduct().fluid(), recipe.byproduct().amount());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_COKER.get()));
    }

    @Override
    public void draw(RecipeHolder<CokerRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        CokerRecipe value = recipe.value();
        LegacyNeiPanel.drawUniversal(guiGraphics, 1,
                (value.output().isEmpty() ? 0 : 1) + (value.hasByproduct() ? 1 : 0));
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

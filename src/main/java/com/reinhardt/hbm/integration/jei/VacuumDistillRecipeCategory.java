package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.VacuumDistillRecipe;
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

public class VacuumDistillRecipeCategory implements IRecipeCategory<RecipeHolder<VacuumDistillRecipe>> {
    private static final int TANK_CAPACITY = 100;

    private final IDrawable background;
    private final IDrawable icon;

    public VacuumDistillRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_VACUUM_DISTILL.get()));
    }

    @Override
    public RecipeType<RecipeHolder<VacuumDistillRecipe>> getRecipeType() {
        return HbmJeiPlugin.VACUUM_DISTILL;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_vacuum_distill");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<VacuumDistillRecipe> holder, IFocusGroup focuses) {
        VacuumDistillRecipe recipe = holder.value();
        int outputs = recipe.outputs().size() + (recipe.byproduct().isEmpty() ? 0 : 1);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, outputs);

        addFluid(builder.addInputSlot(46, 19), recipe.input().fluid(), recipe.input().amount());

        int[][] outputSlots = {
                {109, 1},
                {127, 10},
                {109, 19},
                {127, 28}
        };
        for (int index = 0; index < recipe.outputs().size(); index++) {
            VacuumDistillRecipe.FluidOutput output = recipe.outputs().get(index);
            addFluid(builder.addOutputSlot(outputSlots[index][0], outputSlots[index][1]), output.fluid(), output.amount());
        }

        if (!recipe.byproduct().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 109, 37)
                    .addItemStack(recipe.byproduct().copy());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_VACUUM_DISTILL.get()));
    }

    @Override
    public void draw(RecipeHolder<VacuumDistillRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        VacuumDistillRecipe value = recipe.value();
        LegacyNeiPanel.drawUniversal(guiGraphics, 1, value.outputs().size() + (value.byproduct().isEmpty() ? 0 : 1));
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


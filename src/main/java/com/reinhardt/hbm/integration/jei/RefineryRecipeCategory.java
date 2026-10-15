package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.RefineryRecipe;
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

public class RefineryRecipeCategory implements IRecipeCategory<RecipeHolder<RefineryRecipe>> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/jei/gui_nei_refinery.png");
    private static final int TANK_CAPACITY = 100;

    private final IDrawable background;
    private final IDrawable icon;

    public RefineryRecipeCategory(IGuiHelper helper) {
        this.background = helper.createDrawable(TEXTURE, 5, 11, 166, 65);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_REFINERY.get()));
    }

    @Override
    public RecipeType<RecipeHolder<RefineryRecipe>> getRecipeType() {
        return HbmJeiPlugin.REFINERY;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_refinery");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RefineryRecipe> holder, IFocusGroup focuses) {
        RefineryRecipe recipe = holder.value();

        addFluid(builder.addInputSlot(48, 24), recipe.input().fluid(), recipe.input().amount());

        int[][] outputSlots = {
                {111, 6},
                {129, 15},
                {111, 24},
                {129, 33}
        };
        for (int index = 0; index < recipe.outputs().size(); index++) {
            RefineryRecipe.FluidOutput output = recipe.outputs().get(index);
            addFluid(builder.addOutputSlot(outputSlots[index][0], outputSlots[index][1]), output.fluid(), output.amount());
        }

        if (!recipe.byproduct().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 111, 42)
                    .addItemStack(recipe.byproduct().copy());
        }
    }

    @Override
    public void draw(RecipeHolder<RefineryRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        // The legacy refinery NEI sheet contains its fixed power column and arrow.
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(TANK_CAPACITY, false, 16, 16)
                .addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

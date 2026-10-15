package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.CompressorRecipe;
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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class CompressorRecipeCategory implements IRecipeCategory<RecipeHolder<CompressorRecipe>> {
    private static final int TANK_CAPACITY = 16_000;

    private final IDrawable background;
    private final IDrawable icon;

    public CompressorRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_COMPRESSOR.get()));
    }

    @Override
    public RecipeType<RecipeHolder<CompressorRecipe>> getRecipeType() {
        return HbmJeiPlugin.COMPRESSOR;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.compressor");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<CompressorRecipe> holder, IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, 1);
        CompressorRecipe recipe = holder.value();
        addFluid(builder.addInputSlot(17, 18), recipe.input().fluid(), recipe.input().amount(), recipe.input().pressure());
        addFluid(builder.addOutputSlot(107, 18), recipe.output().fluid(), recipe.output().amount(), recipe.output().pressure());
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_COMPRESSOR.get()));
    }

    @Override
    public void draw(RecipeHolder<CompressorRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 1, 1);
    }

    private static void addFluid(
            mezz.jei.api.gui.builder.IRecipeSlotBuilder slot,
            com.reinhardt.hbm.fluid.HbmFluidDefinition definition,
            int amount,
            int pressure
    ) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16)
                .addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
        slot.addRichTooltipCallback((view, tooltip) ->
                tooltip.add(Component.translatable("info.reinhardtshbm.fluid.pressure", pressure)));
    }
}

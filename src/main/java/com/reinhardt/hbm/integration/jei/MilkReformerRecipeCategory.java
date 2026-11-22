package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.recipe.MilkReformerRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

public final class MilkReformerRecipeCategory implements IRecipeCategory<RecipeHolder<MilkReformerRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public MilkReformerRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_MILK_REFORMER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<MilkReformerRecipe>> getRecipeType() {
        return HbmJeiPlugin.MILK_REFORMER;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.milk_reformer");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MilkReformerRecipe> holder,
                          IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 1, 4);
        MilkReformerRecipe recipe = holder.value();
        FluidStack milkInput = recipe.input().getFluids()[0];
        var milkSlot = builder.addInputSlot(48, 24)
                .setFluidRenderer(Math.max(1, milkInput.getAmount()), false, 16, 16)
                .addFluidStack(milkInput.getFluid(), milkInput.getAmount());
        HbmJeiFluidTooltips.addTo(milkSlot);
        addFluid(builder.addOutputSlot(102, 15), recipe.emilk().fluid(), recipe.emilk().amount());
        addFluid(builder.addOutputSlot(120, 15), recipe.cmilk().fluid(), recipe.cmilk().amount());
        addFluid(builder.addOutputSlot(102, 33), recipe.cream().fluid(), recipe.cream().amount());
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_MILK_REFORMER.get()));
    }

    @Override
    public void draw(RecipeHolder<MilkReformerRecipe> recipe,
                     mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     GuiGraphics graphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(graphics, 1, 4);
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot,
                                 com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16).addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

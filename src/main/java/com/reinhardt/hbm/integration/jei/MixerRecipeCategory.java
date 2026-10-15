package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.MixerRecipe;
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

public class MixerRecipeCategory implements IRecipeCategory<RecipeHolder<MixerRecipe>> {
    private static final int INPUT_CAPACITY = 16_000;
    private static final int OUTPUT_CAPACITY = 24_000;

    private final IDrawable background;
    private final IDrawable icon;

    public MixerRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_MIXER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<MixerRecipe>> getRecipeType() {
        return HbmJeiPlugin.MIXER;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.mixer");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MixerRecipe> holder, IFocusGroup focuses) {
        MixerRecipe recipe = holder.value();
        int inputs = (recipe.input1().isPresent() ? 1 : 0) + (recipe.input2().isPresent() ? 1 : 0)
                + (recipe.solidInput().isPresent() ? 1 : 0);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, inputs, 1);
        if (recipe.input1().isPresent()) {
            MixerRecipe.FluidStackDef input = recipe.input1().get();
            addFluid(builder.addInputSlot(43, 23), input.fluid(), input.amount(), INPUT_CAPACITY);
        }
        if (recipe.input2().isPresent()) {
            MixerRecipe.FluidStackDef input = recipe.input2().get();
            addFluid(builder.addInputSlot(52, 23), input.fluid(), input.amount(), INPUT_CAPACITY);
        }
        if (recipe.solidInput().isPresent()) {
            builder.addSlot(RecipeIngredientRole.INPUT, 43, 77)
                    .addIngredients(recipe.solidInput().get().ingredient());
        }
        addFluid(builder.addOutputSlot(117, 23), recipe.output().fluid(), recipe.output().amount(), OUTPUT_CAPACITY);
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_MIXER.get()));
    }

    @Override
    public void draw(RecipeHolder<MixerRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        MixerRecipe value = recipe.value();
        int inputs = (value.input1().isPresent() ? 1 : 0) + (value.input2().isPresent() ? 1 : 0)
                + (value.solidInput().isPresent() ? 1 : 0);
        LegacyNeiPanel.drawUniversal(guiGraphics, inputs, 1);
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount, int capacity) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16)
                .addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

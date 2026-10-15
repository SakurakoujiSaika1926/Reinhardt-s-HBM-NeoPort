package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.BlueprintItem;
import com.reinhardt.hbm.recipe.ChemicalPlantRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.Arrays;
import java.util.List;

public class ChemicalPlantRecipeCategory implements IRecipeCategory<RecipeHolder<ChemicalPlantRecipe>> {
    private static final int TANK_CAPACITY = 16_000;

    private final IDrawable background;
    private final IDrawable icon;

    public ChemicalPlantRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_CHEMICAL_PLANT.get()));
    }

    @Override
    public RecipeType<RecipeHolder<ChemicalPlantRecipe>> getRecipeType() {
        return HbmJeiPlugin.CHEMICAL_PLANT;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.chemical_plant");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ChemicalPlantRecipe> holder, IFocusGroup focuses) {
        ChemicalPlantRecipe recipe = holder.value();
        List<String> blueprintPools = BlueprintItem.activeRecipePools(recipe.blueprintPools());
        int inputCount = recipe.inputFluids().size() + recipe.inputItems().size();
        int outputCount = recipe.outputFluids().size() + recipe.outputItems().size();
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.generic(builder, inputCount, outputCount);

        for (int index = 0; index < recipe.inputFluids().size(); index++) {
            ChemicalPlantRecipe.ChemicalFluidStack stack = recipe.inputFluids().get(index);
            addFluid(builder.addInputSlot(8 + index * 18, 18), stack);
        }

        for (int index = 0; index < recipe.outputFluids().size(); index++) {
            ChemicalPlantRecipe.ChemicalFluidStack stack = recipe.outputFluids().get(index);
            addFluid(builder.addOutputSlot(80 + index * 18, 18), stack);
        }

        for (int index = 0; index < recipe.inputItems().size(); index++) {
            ChemicalPlantRecipe.CountedIngredient ingredient = recipe.inputItems().get(index);
            List<ItemStack> stacks = Arrays.stream(ingredient.ingredient().getItems())
                    .map(ItemStack::copy)
                    .peek(stack -> stack.setCount(ingredient.count()))
                    .toList();
            builder.addInputSlot(8 + index * 18, 99)
                    .addItemStacks(stacks);
        }

        for (int index = 0; index < recipe.outputItems().size(); index++) {
            builder.addOutputSlot(80 + index * 18, 99)
                    .addItemStack(recipe.outputItems().get(index).copy());
        }

        if (blueprintPools.isEmpty()) {
            LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_CHEMICAL_PLANT.get()));
        } else {
            LegacyNeiPanel.addBlueprintMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_CHEMICAL_PLANT.get()),
                    blueprintPools.stream().map(BlueprintItem::stackFor).toList());
        }
    }

    @Override
    public void draw(RecipeHolder<ChemicalPlantRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        ChemicalPlantRecipe value = recipe.value();
        LegacyNeiPanel.drawGeneric(guiGraphics, value.inputFluids().size() + value.inputItems().size(),
                value.outputFluids().size() + value.outputItems().size(),
                !BlueprintItem.activeRecipePools(value.blueprintPools()).isEmpty());
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, ChemicalPlantRecipe.ChemicalFluidStack stack) {
        Fluid fluid = HbmFluids.toNeoFluid(stack.type());
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, stack.amount()), false, 16, 16)
                .addFluidStack(fluid, stack.amount());
        HbmJeiFluidTooltips.addTo(slot);
    }
}

package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.BlueprintItem;
import com.reinhardt.hbm.recipe.PrecisionAssemblerRecipe;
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

/** JEI view using the original generic NEI recipe sheet. */
public final class PrecisionAssemblerRecipeCategory implements IRecipeCategory<RecipeHolder<PrecisionAssemblerRecipe>> {
    private static final int TANK_CAPACITY = 4_000;

    private final IDrawable background;
    private final IDrawable icon;

    public PrecisionAssemblerRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_PRECASS.get()));
    }

    @Override
    public RecipeType<RecipeHolder<PrecisionAssemblerRecipe>> getRecipeType() {
        return HbmJeiPlugin.PRECISION_ASSEMBLER;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_precass");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<PrecisionAssemblerRecipe> holder, IFocusGroup focuses) {
        PrecisionAssemblerRecipe recipe = holder.value();
        List<String> blueprintPools = BlueprintItem.activeRecipePools(recipe.blueprintPools());
        int inputCount = recipe.ingredients().size() + recipe.inputFluids().size();
        int itemOutputs = recipe.outputMode() == PrecisionAssemblerRecipe.OutputMode.WEIGHTED ? 1 : recipe.outputs().size();
        int outputCount = recipe.outputFluids().size() + itemOutputs;
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.generic(builder, inputCount, outputCount);
        for (int index = 0; index < recipe.ingredients().size(); index++) {
            PrecisionAssemblerRecipe.CountedIngredient ingredient = recipe.ingredients().get(index);
            List<ItemStack> stacks = Arrays.stream(ingredient.ingredient().getItems())
                    .map(ItemStack::copy)
                    .peek(stack -> stack.setCount(ingredient.count()))
                    .toList();
            builder.addInputSlot(8 + index % 3 * 18, 27 + index / 3 * 18).addItemStacks(stacks);
        }

        if (!recipe.inputFluids().isEmpty()) addFluid(builder.addInputSlot(8, 99), recipe.inputFluids().getFirst());
        if (!recipe.outputFluids().isEmpty()) addFluid(builder.addOutputSlot(80, 99), recipe.outputFluids().getFirst());

        if (recipe.outputMode() == PrecisionAssemblerRecipe.OutputMode.WEIGHTED) {
            builder.addOutputSlot(80, 27).addItemStacks(recipe.outputs().stream().map(PrecisionAssemblerRecipe.ChanceOutput::stack).map(ItemStack::copy).toList());
        } else {
            for (int index = 0; index < recipe.outputs().size(); index++) {
                builder.addOutputSlot(80 + index % 3 * 18, 27 + index / 3 * 18).addItemStack(recipe.outputs().get(index).stack().copy());
            }
        }
        if (blueprintPools.isEmpty()) {
            LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_PRECASS.get()));
        } else {
            LegacyNeiPanel.addBlueprintMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_PRECASS.get()),
                    blueprintPools.stream().map(BlueprintItem::stackFor).toList());
        }
    }

    @Override
    public void draw(RecipeHolder<PrecisionAssemblerRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        PrecisionAssemblerRecipe value = recipe.value();
        int itemOutputs = value.outputMode() == PrecisionAssemblerRecipe.OutputMode.WEIGHTED ? 1 : value.outputs().size();
        LegacyNeiPanel.drawGeneric(graphics, value.ingredients().size() + value.inputFluids().size(),
                value.outputFluids().size() + itemOutputs,
                !BlueprintItem.activeRecipePools(value.blueprintPools()).isEmpty());
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, PrecisionAssemblerRecipe.FluidStack stack) {
        Fluid fluid = HbmFluids.toNeoFluid(stack.type());
        if (fluid == Fluids.EMPTY) return;
        slot.setFluidRenderer(Math.max(1, stack.amount()), false, 16, 16).addFluidStack(fluid, stack.amount());
        HbmJeiFluidTooltips.addTo(slot);
    }
}

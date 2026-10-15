package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.PyroOvenRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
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

import java.util.Arrays;
import java.util.List;

/** Uses the 1.7.10 PyroHandler common NEI layout. */
public final class PyroOvenRecipeCategory implements IRecipeCategory<RecipeHolder<PyroOvenRecipe>> {
    private static final int TANK_CAPACITY = 24_000;

    private final IDrawable background;
    private final IDrawable icon;

    public PyroOvenRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_PYROOVEN.get()));
    }

    @Override
    public RecipeType<RecipeHolder<PyroOvenRecipe>> getRecipeType() {
        return HbmJeiPlugin.PYRO_OVEN;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_pyrooven");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<PyroOvenRecipe> holder, IFocusGroup focuses) {
        PyroOvenRecipe recipe = holder.value();
        int inputs = (recipe.itemInput().isEmpty() ? 0 : 1) + (recipe.fluidInput().isEmpty() ? 0 : 1);
        int outputs = (recipe.itemOutput().isEmpty() ? 0 : 1) + (recipe.fluidOutput().isEmpty() ? 0 : 1);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, inputs, outputs);
        if (!recipe.itemInput().isEmpty()) {
            List<ItemStack> inputStacks = Arrays.stream(recipe.itemInput().ingredient().getItems())
                    .map(ItemStack::copy)
                    .peek(stack -> stack.setCount(recipe.itemInput().count()))
                    .toList();
            builder.addInputSlot(35, 45).addItemStacks(inputStacks);
        }
        if (!recipe.fluidInput().isEmpty()) {
            addFluid(builder.addInputSlot(8, 18), recipe.fluidInput().fluid(), recipe.fluidInput().amount());
        }
        if (!recipe.itemOutput().isEmpty()) {
            builder.addOutputSlot(89, 45).addItemStack(recipe.itemOutput().copy());
        }
        if (!recipe.fluidOutput().isEmpty()) {
            addFluid(builder.addOutputSlot(116, 18), recipe.fluidOutput().fluid(), recipe.fluidOutput().amount());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_PYROOVEN.get()));
    }

    @Override
    public void draw(RecipeHolder<PyroOvenRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        PyroOvenRecipe value = recipe.value();
        LegacyNeiPanel.drawUniversal(guiGraphics,
                (value.itemInput().isEmpty() ? 0 : 1) + (value.fluidInput().isEmpty() ? 0 : 1),
                (value.itemOutput().isEmpty() ? 0 : 1) + (value.fluidOutput().isEmpty() ? 0 : 1));
    }

    private static void addFluid(IRecipeSlotBuilder slot, com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY || amount <= 0) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16).addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

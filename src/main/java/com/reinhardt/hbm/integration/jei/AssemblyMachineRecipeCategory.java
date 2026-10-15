package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.BlueprintItem;
import com.reinhardt.hbm.recipe.AssemblyMachineRecipe;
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

public class AssemblyMachineRecipeCategory implements IRecipeCategory<RecipeHolder<AssemblyMachineRecipe>> {
    private static final int TANK_CAPACITY = 4_000;

    private final IDrawable background;
    private final IDrawable icon;
    private final ItemStack machine;
    private final RecipeType<RecipeHolder<AssemblyMachineRecipe>> recipeType;
    private final Component title;

    public AssemblyMachineRecipeCategory(IGuiHelper helper) {
        this(
                helper,
                HbmJeiPlugin.ASSEMBLY_MACHINE,
                Component.translatable("container.reinhardtshbm.assembly_machine"),
                new ItemStack(HbmBlocks.MACHINE_ASSEMBLY_MACHINE.get())
        );
    }

    public AssemblyMachineRecipeCategory(
            IGuiHelper helper,
            RecipeType<RecipeHolder<AssemblyMachineRecipe>> recipeType,
            Component title,
            ItemStack iconStack
    ) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(iconStack);
        this.machine = iconStack.copy();
        this.recipeType = recipeType;
        this.title = title;

    }

    @Override
    public RecipeType<RecipeHolder<AssemblyMachineRecipe>> getRecipeType() {
        return this.recipeType;
    }

    @Override
    public Component getTitle() {
        return this.title;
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<AssemblyMachineRecipe> holder, IFocusGroup focuses) {
        AssemblyMachineRecipe recipe = holder.value();
        List<String> blueprintPools = BlueprintItem.activeRecipePools(recipe.blueprintPools());
        int inputCount = recipe.ingredients().size() + recipe.inputFluids().size();
        int outputCount = recipe.outputFluids().size() + 1;
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.generic(builder, inputCount, outputCount);
        int slot = 0;
        for (AssemblyMachineRecipe.CountedIngredient ingredient : recipe.ingredients()) {
            int x = 8 + slot % 3 * 18;
            int y = 18 + slot / 3 * 18;
            List<ItemStack> stacks = Arrays.stream(ingredient.ingredient().getItems())
                    .map(ItemStack::copy)
                    .peek(stack -> stack.setCount(ingredient.count()))
                    .toList();
            builder.addInputSlot(x, y).addItemStacks(stacks);
            slot++;
        }

        if (!recipe.inputFluids().isEmpty()) {
            addFluid(builder.addInputSlot(8, 99), recipe.inputFluids().getFirst());
        }
        if (!recipe.outputFluids().isEmpty()) {
            addFluid(builder.addOutputSlot(80, 99), recipe.outputFluids().getFirst());
        }

        builder.addOutputSlot(98, 45).addItemStacks(recipe.possibleResults());
        if (blueprintPools.isEmpty()) {
            LegacyNeiPanel.addMachine(rawBuilder, this.machine.copy());
        } else {
            LegacyNeiPanel.addBlueprintMachine(rawBuilder, this.machine.copy(), blueprintPools.stream().map(BlueprintItem::stackFor).toList());
        }
    }

    @Override
    public void draw(RecipeHolder<AssemblyMachineRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        AssemblyMachineRecipe value = recipe.value();
        LegacyNeiPanel.drawGeneric(guiGraphics, value.ingredients().size() + value.inputFluids().size(),
                value.outputFluids().size() + 1, !BlueprintItem.activeRecipePools(value.blueprintPools()).isEmpty());
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, AssemblyMachineRecipe.AssemblyFluidStack stack) {
        Fluid fluid = HbmFluids.toNeoFluid(stack.type());
        if (fluid == Fluids.EMPTY || stack.amount() <= 0) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, stack.amount()), false, 16, 16)
                .addFluidStack(fluid, stack.amount());
        HbmJeiFluidTooltips.addTo(slot);
    }

}

package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.ScrapsItem;
import com.reinhardt.hbm.recipe.ElectrolyzerMetalRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class ElectrolyzerMetalRecipeCategory implements IRecipeCategory<RecipeHolder<ElectrolyzerMetalRecipe>> {
    private final IDrawable background;
    private final IDrawable icon;

    public ElectrolyzerMetalRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_ELECTROLYSER.get()));
    }

    @Override
    public RecipeType<RecipeHolder<ElectrolyzerMetalRecipe>> getRecipeType() {
        return HbmJeiPlugin.ELECTROLYZER_METAL;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.reinhardtshbm.electrolyzer_metal");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ElectrolyzerMetalRecipe> holder, IFocusGroup focuses) {
        ElectrolyzerMetalRecipe recipe = holder.value();
        int outputs = (recipe.output1Stack().isPresent() ? 1 : 0) + (recipe.output2Stack().isPresent() ? 1 : 0)
                + recipe.byproducts().size();
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 2, outputs);
        builder.addSlot(RecipeIngredientRole.INPUT, 10, 22).addIngredients(recipe.ingredient());
        Fluid acid = HbmFluids.toNeoFluid(HbmFluids.byName("nitric_acid").orElse(HbmFluids.none()));
        if (acid != Fluids.EMPTY) {
            var slot = builder.addSlot(RecipeIngredientRole.INPUT, 36, 18).setFluidRenderer(100, false, 16, 16).addFluidStack(acid, 100);
            HbmJeiFluidTooltips.addTo(slot);
        }
        if (recipe.output1Stack().isPresent()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 136, 18).addItemStack(ScrapsItem.create(recipe.output1Stack().get(), true));
        }
        if (recipe.output2Stack().isPresent()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 154, 18).addItemStack(ScrapsItem.create(recipe.output2Stack().get(), true));
        }
        for (int i = 0; i < recipe.byproducts().size(); i++) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 136 + (i % 2) * 18, 36 + (i / 2) * 18).addItemStack(recipe.byproducts().get(i).copy());
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_ELECTROLYSER.get()));
    }

    @Override
    public void draw(RecipeHolder<ElectrolyzerMetalRecipe> holder, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     net.minecraft.client.gui.GuiGraphics graphics, double mouseX, double mouseY) {
        ElectrolyzerMetalRecipe recipe = holder.value();
        LegacyNeiPanel.drawUniversal(graphics, 2,
                (recipe.output1Stack().isPresent() ? 1 : 0) + (recipe.output2Stack().isPresent() ? 1 : 0)
                        + recipe.byproducts().size());
    }
}

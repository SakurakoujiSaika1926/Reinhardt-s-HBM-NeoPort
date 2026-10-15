package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.registry.HbmBlocks;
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

/** JEI category for installing armor modifiers in the Armor Modification Table. */
public final class ArmorTableRecipeCategory implements IRecipeCategory<ArmorTableJeiRecipe> {
    private final IDrawable background;
    private final IDrawable icon;

    public ArmorTableRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_ARMOR_TABLE.get()));
    }

    @Override
    public RecipeType<ArmorTableJeiRecipe> getRecipeType() {
        return HbmJeiPlugin.ARMOR_TABLE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.armor_table");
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
    public void setRecipe(IRecipeLayoutBuilder builder, ArmorTableJeiRecipe recipe, IFocusGroup focuses) {
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, 2, 1);
        builder.addInputSlot(18, 23)
                .addItemStacks(recipe.armorInputs())
                .addRichTooltipCallback((view, tooltip) ->
                        tooltip.add(Component.translatable("jei.reinhardtshbm.armor_table.armor_input")));

        builder.addInputSlot(57, 23)
                .addItemStack(recipe.modifier().copy());

        builder.addOutputSlot(129, 23)
                .addItemStacks(recipe.modifiedArmorOutputs())
                .addRichTooltipCallback((view, tooltip) ->
                        tooltip.add(Component.translatable("jei.reinhardtshbm.armor_table.modified_output")));
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_ARMOR_TABLE.get()));
    }

    @Override
    public void draw(ArmorTableJeiRecipe recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     GuiGraphics guiGraphics, double mouseX, double mouseY) {
        LegacyNeiPanel.drawUniversal(guiGraphics, 2, 1);
    }
}

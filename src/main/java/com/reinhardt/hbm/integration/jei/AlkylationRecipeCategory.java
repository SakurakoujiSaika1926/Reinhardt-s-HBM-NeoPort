package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.recipe.AlkylationRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.ReinhardtsHBM;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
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

public final class AlkylationRecipeCategory implements IRecipeCategory<RecipeHolder<AlkylationRecipe>> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/nei/gui_nei.png");
    private final IDrawable background;
    private final IDrawable icon;

    public AlkylationRecipeCategory(IGuiHelper helper) {
        background = helper.createDrawable(TEXTURE, 5, 11, 166, 65);
        icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_ALKYLATION.get()));
    }

    @Override
    public RecipeType<RecipeHolder<AlkylationRecipe>> getRecipeType() {
        return HbmJeiPlugin.ALKYLATION;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.reinhardtshbm.machine_alkylation");
    }

    @Override public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<AlkylationRecipe> holder, IFocusGroup focuses) {
        AlkylationRecipe recipe = holder.value();
        addFluid(builder.addInputSlot(30, 24), recipe.input().fluid(), recipe.input().amount());
        if (recipe.reagent().amount() > 0) {
            addFluid(builder.addInputSlot(48, 24), recipe.reagent().fluid(), recipe.reagent().amount());
        }
        addFluid(builder.addOutputSlot(102, 24), recipe.output1().fluid(), recipe.output1().amount());
        addFluid(builder.addOutputSlot(120, 24), recipe.output2().fluid(), recipe.output2().amount());
        builder.addSlot(RecipeIngredientRole.CATALYST, 75, 31)
                .addItemStack(new ItemStack(HbmBlocks.MACHINE_ALKYLATION.get()));
    }

    @Override
    public void draw(RecipeHolder<AlkylationRecipe> recipe,
                     mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView,
                     GuiGraphics graphics, double mouseX, double mouseY) {
        drawSlotBackground(graphics, 30, 24);
        drawSlotBackground(graphics, 48, 24);
        drawSlotBackground(graphics, 102, 24);
        drawSlotBackground(graphics, 120, 24);
        graphics.blit(TEXTURE, 74, 14, 59, 87, 18, 36, 256, 256);
        graphics.drawString(net.minecraft.client.Minecraft.getInstance().font,
                Component.translatable("jei.reinhardtshbm.alkylation.power", recipe.value().power()),
                6, 56, 0x404040, false);
    }

    private static void drawSlotBackground(GuiGraphics graphics, int x, int y) {
        graphics.blit(TEXTURE, x - 1, y - 1, 5, 87, 18, 18, 256, 256);
    }

    private static void addFluid(IRecipeSlotBuilder slot,
                                 com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY || amount <= 0) return;
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16).addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

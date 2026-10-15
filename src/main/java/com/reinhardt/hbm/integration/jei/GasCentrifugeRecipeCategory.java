package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.recipe.GasCentrifugeRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Optional;

public class GasCentrifugeRecipeCategory implements IRecipeCategory<RecipeHolder<GasCentrifugeRecipe>> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/jei/gui_nei_centrifuge_gas.png");
    private static final int TANK_CAPACITY = 8_000;

    private final IDrawable background;
    private final IDrawable icon;

    public GasCentrifugeRecipeCategory(IGuiHelper helper) {
        this.background = helper.createDrawable(TEXTURE, 5, 11, 166, 65);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_GASCENT.get()));
    }

    @Override
    public RecipeType<RecipeHolder<GasCentrifugeRecipe>> getRecipeType() {
        return HbmJeiPlugin.GAS_CENTRIFUGE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.gas_centrifuge");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<GasCentrifugeRecipe> holder, IFocusGroup focuses) {
        GasCentrifugeRecipe recipe = holder.value();
        addFluid(builder.addInputSlot(47, 24), recipe.input().fluid(), recipe.input().amount());
        int outputIndex = 0;
        if (recipe.hasFluidOutput()) {
            addFluid(builder.addOutputSlot(outputPosition(outputIndex)[0], outputPosition(outputIndex)[1]), recipe.output().fluid(), recipe.output().amount());
            outputIndex++;
        }

        for (int index = 0; index < recipe.results().size(); index++) {
            int[] position = outputPosition(outputIndex++);
            int x = position[0];
            int y = position[1];
            builder.addOutputSlot(x, y)
                    .addItemStack(recipe.results().get(index).copy());
        }

        if (recipe.highSpeed()) {
            upgradeStack().ifPresent(stack -> builder.addSlot(RecipeIngredientRole.CATALYST, 3, 42).addItemStack(stack));
        }
    }

    @Override
    public void draw(RecipeHolder<GasCentrifugeRecipe> holder, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        GasCentrifugeRecipe recipe = holder.value();
        // The legacy gas-centrifuge sheet contains the fixed processing diagram.
    }

    private static void addFluid(mezz.jei.api.gui.builder.IRecipeSlotBuilder slot, com.reinhardt.hbm.fluid.HbmFluidDefinition definition, int amount) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY) {
            return;
        }
        slot.setFluidRenderer(TANK_CAPACITY, false, 16, 16)
                .addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }

    private static int[] outputPosition(int index) {
        return switch (index) {
            case 0 -> new int[]{129, 15};
            case 1 -> new int[]{147, 15};
            case 2 -> new int[]{129, 33};
            default -> new int[]{147, 33};
        };
    }

    private static Optional<ItemStack> upgradeStack() {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ReinhardtsHBM.id("upgrade_gc_speed"));
        return item.map(ItemStack::new);
    }
}

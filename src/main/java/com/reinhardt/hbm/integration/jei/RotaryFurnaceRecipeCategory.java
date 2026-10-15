package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.RotaryFurnaceBlockEntity;
import com.reinhardt.hbm.item.ScrapsItem;
import com.reinhardt.hbm.recipe.RotaryFurnaceRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class RotaryFurnaceRecipeCategory implements IRecipeCategory<RecipeHolder<RotaryFurnaceRecipe>> {
    private static final int ADDITIVE_TANK_CAPACITY = 16_000;
    private static List<ItemStack> validFuels;

    private final IDrawable background;
    private final IDrawable icon;

    public RotaryFurnaceRecipeCategory(IGuiHelper helper) {
        this.background = LegacyNeiPanel.background(helper);
        this.icon = helper.createDrawableItemStack(new ItemStack(HbmBlocks.MACHINE_ROTARY_FURNACE.get()));
    }

    @Override
    public RecipeType<RecipeHolder<RotaryFurnaceRecipe>> getRecipeType() {
        return HbmJeiPlugin.ROTARY_FURNACE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("container.reinhardtshbm.machine_rotary_furnace");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RotaryFurnaceRecipe> recipe, IFocusGroup focuses) {
        RotaryFurnaceRecipe value = recipe.value();
        boolean hasSteam = HbmFluids.byName("steam").isPresent();
        boolean hasSpentSteam = HbmFluids.byName("spentsteam").isPresent();
        int inputs = Math.min(3, value.inputs().size()) + (value.hasFluid() ? 1 : 0) + 1 + (hasSteam ? 1 : 0);
        int outputs = 1 + (hasSpentSteam ? 1 : 0);
        IRecipeLayoutBuilder rawBuilder = builder;
        builder = LegacyNeiPanel.universal(builder, inputs, outputs);
        for (int index = 0; index < Math.min(3, value.inputs().size()); index++) {
            RotaryFurnaceRecipe.CountedIngredient input = value.inputs().get(index);
            List<ItemStack> stacks = Arrays.stream(input.ingredient().getItems())
                    .map(ItemStack::copy)
                    .peek(stack -> stack.setCount(input.count()))
                    .toList();
            builder.addInputSlot(8 + index * 18, 18)
                    .addItemStacks(stacks);
        }
        if (value.hasFluid()) {
            addFluid(builder.addInputSlot(8, 54), value.fluid().fluid(), value.fluid().amount(),
                    ADDITIVE_TANK_CAPACITY);
        }
        builder.addInputSlot(44, 54)
                .addItemStacks(validFuels());
        builder.addOutputSlot(98, 36)
                .addItemStack(ScrapsItem.create(value.output().stack(), true));

        int steamPerOperation = Math.multiplyExact(value.steam(), value.duration());
        if (hasSteam) {
            var steam = HbmFluids.byName("steam").orElseThrow();
            addFluid(builder.addInputSlot(134, 18), steam, steamPerOperation,
                    Math.max(RotaryFurnaceBlockEntity.STEAM_CAPACITY, steamPerOperation));
        }
        int spentSteamPerOperation = steamPerOperation / 100;
        if (hasSpentSteam) {
            var spentSteam = HbmFluids.byName("spentsteam").orElseThrow();
            addFluid(builder.addOutputSlot(152, 18), spentSteam, spentSteamPerOperation,
                    Math.max(RotaryFurnaceBlockEntity.SPENT_STEAM_CAPACITY, spentSteamPerOperation));
        }
        LegacyNeiPanel.addMachine(rawBuilder, new ItemStack(HbmBlocks.MACHINE_ROTARY_FURNACE.get()));
    }

    @Override
    public void draw(RecipeHolder<RotaryFurnaceRecipe> recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics, double mouseX, double mouseY) {
        RotaryFurnaceRecipe value = recipe.value();
        LegacyNeiPanel.drawUniversal(guiGraphics,
                Math.min(3, value.inputs().size()) + (value.hasFluid() ? 1 : 0) + 1
                        + (HbmFluids.byName("steam").isPresent() ? 1 : 0),
                1 + (HbmFluids.byName("spentsteam").isPresent() ? 1 : 0));
    }

    private static List<ItemStack> validFuels() {
        if (validFuels == null) {
            validFuels = BuiltInRegistries.ITEM.stream()
                    .map(ItemStack::new)
                    .filter(stack -> RotaryFurnaceBlockEntity.fuelDuration(stack) > 0)
                    .toList();
        }
        return validFuels;
    }

    private static void addFluid(
            IRecipeSlotBuilder slot,
            com.reinhardt.hbm.fluid.HbmFluidDefinition definition,
            int amount,
            int capacity
    ) {
        Fluid fluid = HbmFluids.toNeoFluid(definition);
        if (fluid == Fluids.EMPTY || amount <= 0) {
            return;
        }
        slot.setFluidRenderer(Math.max(1, amount), false, 16, 16)
                .addFluidStack(fluid, amount);
        HbmJeiFluidTooltips.addTo(slot);
    }
}

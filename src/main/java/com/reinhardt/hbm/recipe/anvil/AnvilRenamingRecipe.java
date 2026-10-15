package com.reinhardt.hbm.recipe.anvil;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Latest HBM 1.7.10 {@code AnvilSmithingRenameRecipe}: any non-empty left
 * stack can be renamed with a name tag that already carries a custom name.
 */
public final class AnvilRenamingRecipe extends AnvilSmithingRecipe {
    public AnvilRenamingRecipe() {
        super(1, new ItemStack(Items.IRON_SWORD),
                AnvilIngredient.of(Items.IRON_SWORD, 1),
                AnvilIngredient.of(Items.NAME_TAG, 1));
    }

    @Override
    public Match match(ItemStack leftStack, ItemStack rightStack) {
        if (leftStack.isEmpty() || rightStack.getCount() < 1 || !rightStack.is(Items.NAME_TAG)) {
            return null;
        }
        return rightStack.has(DataComponents.CUSTOM_NAME) ? new Match(this, false) : null;
    }

    @Override
    public ItemStack getOutput(ItemStack leftStack, ItemStack rightStack) {
        ItemStack output = leftStack.copyWithCount(1);
        Component customName = rightStack.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            output.set(DataComponents.CUSTOM_NAME,
                    Component.literal("\u00a7r" + customName.getString().replace("\\&", "\u00a7")));
        }
        return output;
    }

    @Override
    public int amountConsumed(int slot, boolean mirrored) {
        return slot == 0 || slot == 1 ? 1 : 0;
    }
}

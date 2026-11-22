package com.reinhardt.hbm.item;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Standalone Lambda rocket with its dedicated launch-pad requirement tooltip. */
public final class LambdaRocketItem extends Item {
    public LambdaRocketItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(RequiredLaunchPadTooltip.of(HbmBlocks.LAUNCHPAD_LAMBDA.get()));
    }
}

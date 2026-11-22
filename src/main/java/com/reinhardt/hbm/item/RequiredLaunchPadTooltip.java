package com.reinhardt.hbm.item;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** Tooltip image carrying launch equipment to show beside localized names. */
public final class RequiredLaunchPadTooltip implements TooltipComponent {
    private final Component label;
    private final List<ItemStack> launchDevices;

    private RequiredLaunchPadTooltip(Component label, List<ItemStack> launchDevices) {
        this.label = label;
        this.launchDevices = launchDevices.stream().map(stack -> stack.copyWithCount(1)).toList();
    }

    public static RequiredLaunchPadTooltip of(Block launchPad) {
        return new RequiredLaunchPadTooltip(
                Component.translatable("tooltip.reinhardtshbm.rocket.required_launchpad"),
                List.of(new ItemStack(launchPad.asItem())));
    }

    public static RequiredLaunchPadTooltip compatible(String labelKey, Block... launchDevices) {
        return new RequiredLaunchPadTooltip(Component.translatable(labelKey),
                java.util.Arrays.stream(launchDevices).map(block -> new ItemStack(block.asItem())).toList());
    }

    public Component label() {
        return this.label;
    }

    public List<ItemStack> launchDevices() {
        return this.launchDevices;
    }
}

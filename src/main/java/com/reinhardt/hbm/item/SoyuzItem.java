package com.reinhardt.hbm.item;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

import java.util.List;
import java.util.Optional;

/** The launchable Soyuz rocket item; the launcher keys off this exact item id. */
public final class SoyuzItem extends Item {
    public SoyuzItem() {
        super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    public static int skin(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getInt("skin"), 0, 2);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(RequiredLaunchPadTooltip.of(HbmBlocks.LAUNCHPAD_SOYUZ.get()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int skin = skin(stack);
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.soyuz.skin").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.soyuz.skin." + skin)
                .withStyle(skin == 0 ? ChatFormatting.GOLD : skin == 1 ? ChatFormatting.BLUE : ChatFormatting.GREEN));
    }
}

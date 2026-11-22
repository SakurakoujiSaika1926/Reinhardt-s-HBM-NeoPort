package com.reinhardt.hbm.item;

import com.reinhardt.hbm.worldgen.dimension.CelestialTime;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Direct port of the intentionally non-persistent creative {@code ItemWandTime}. */
public final class CelestialTimeWandItem extends Item {
    public CelestialTimeWandItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (context.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer().isShiftKeyDown()) {
            CelestialTime.halve();
        } else {
            CelestialTime.doubleTime();
        }
        context.getPlayer().displayClientMessage(Component.literal("Celestial Time Multiplier set to: "
                + CelestialTime.multiplier()), false);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Creative-only item"));
        tooltip.add(Component.literal("\"Wibbly wobbly, timey-wimey... stuff\"").withStyle(ChatFormatting.ITALIC));
        tooltip.add(Component.literal("Probably doesn't work on servers"));
    }
}

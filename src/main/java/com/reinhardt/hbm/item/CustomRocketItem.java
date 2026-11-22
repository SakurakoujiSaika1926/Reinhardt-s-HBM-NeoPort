package com.reinhardt.hbm.item;

import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;
import java.util.Optional;

/** 1.7.10 ItemCustomRocket, kept separate from the ordinary custom missile item. */
public final class CustomRocketItem extends Item {
    public CustomRocketItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ItemStack build(RideableRocketData rocket) {
        ItemStack stack = new ItemStack(HbmItems.ROCKET_CUSTOM.get());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(rocket.save()));
        return stack;
    }

    public static ItemStack build(RideableRocketData rocket, boolean hasFuel) {
        ItemStack stack = build(rocket);
        RideableRocketData.setFuel(stack, hasFuel);
        return stack;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return RideableRocketData.read(stack) == null
                ? Optional.empty()
                : Optional.of(RequiredLaunchPadTooltip.of(HbmBlocks.LAUNCH_PAD_ROCKET.get()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        RideableRocketData rocket = RideableRocketData.read(stack);
        if (rocket == null) {
            tooltip.add(Component.translatable("tooltip.reinhardtshbm.rocket.invalid").withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.rocket.payload", rocket.capsule().getHoverName())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.rocket.stages", rocket.stages().size())
                .withStyle(ChatFormatting.GRAY));
        if (RideableRocketData.hasFuel(stack)) {
            tooltip.add(Component.translatable("tooltip.reinhardtshbm.rocket.fueled").withStyle(ChatFormatting.GRAY));
        }
        int frequency = rocket.satelliteFrequency();
        if (frequency != 0) {
            tooltip.add(Component.translatable("tooltip.reinhardtshbm.rocket.frequency", frequency)
                    .withStyle(ChatFormatting.GRAY));
        }
        if (!rocket.validate()) {
            tooltip.add(Component.translatable("tooltip.reinhardtshbm.rocket.invalid").withStyle(ChatFormatting.RED));
        }
    }
}

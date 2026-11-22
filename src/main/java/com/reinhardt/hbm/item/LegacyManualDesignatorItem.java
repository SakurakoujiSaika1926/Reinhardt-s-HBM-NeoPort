package com.reinhardt.hbm.item;

import com.reinhardt.hbm.network.ManualDesignatorOpenPayload;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Modern equivalent of ItemDesingatorManual's persistent coordinate tool. */
public final class LegacyManualDesignatorItem extends Item {
    public LegacyManualDesignatorItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // The 1.7.10 manual has a single main-hand GUI action; sneak-right-
        // click was never a target-clear operation.
        if (hand == InteractionHand.MAIN_HAND && !level.isClientSide
                && player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new ManualDesignatorOpenPayload());
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains("xCoord") && tag.contains("zCoord")) {
            tooltip.add(Component.literal("Target Coordinates:"));
            tooltip.add(Component.literal("X: " + tag.getInt("xCoord")));
            tooltip.add(Component.literal("Z: " + tag.getInt("zCoord")));
        } else {
            tooltip.add(Component.literal("Please select a target."));
        }
    }
}

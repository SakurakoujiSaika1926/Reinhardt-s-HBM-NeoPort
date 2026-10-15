package com.reinhardt.hbm.item;

import com.reinhardt.hbm.network.SatelliteCoordinateOpenPayload;
import com.reinhardt.hbm.satellite.SatelliteSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Direct port of 1.7.10's {@code ItemSatInterface}, registered as
 * {@code sat_coord}.  This is intentionally a coordinate-entry device, not a
 * raycast designator; {@code sat_designator} owns the latter behavior.
 */
public final class LegacySatelliteCoordinateItem extends SatelliteChipItem {
    public LegacySatelliteCoordinateItem(Properties properties) {
        super(properties.stacksTo(1), "");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel serverLevel
                && player instanceof ServerPlayer serverPlayer) {
            int frequency = frequency(stack);
            boolean connected = SatelliteSavedData.get(serverLevel).satellite(frequency).isPresent();
            PacketDistributor.sendToPlayer(serverPlayer,
                    new SatelliteCoordinateOpenPayload(frequency, connected, hand == InteractionHand.OFF_HAND));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.satellite.tool.coordinate_interface")
                .withStyle(ChatFormatting.GRAY));
    }
}

package com.reinhardt.hbm.item;

import com.reinhardt.hbm.satellite.SatelliteSavedData;
import com.reinhardt.hbm.network.SatellitePanelOpenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Direct-target designator and the port-specific satellite control interface. */
public final class LegacySatelliteToolItem extends SatelliteChipItem {
    public enum Mode { COORDINATE, INTERFACE }

    private final Mode mode;

    public LegacySatelliteToolItem(Properties properties, Mode mode) {
        super(properties.stacksTo(1), "");
        this.mode = mode;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (mode == Mode.INTERFACE) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel
                    && player instanceof ServerPlayer serverPlayer) {
                int frequency = frequency(stack);
                String kind = SatelliteSavedData.get(serverLevel).satellite(frequency)
                        .map(record -> record.kind().id())
                        .orElse("");
                PacketDistributor.sendToPlayer(serverPlayer,
                        new SatellitePanelOpenPayload(
                                frequency,
                                kind,
                                hand == InteractionHand.OFF_HAND));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        HitResult hit = player.pick(300.0D, 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(stack);
        }
        BlockPos target = blockHit.getBlockPos().relative(blockHit.getDirection());
        if (!level.isClientSide && level instanceof ServerLevel serverLevel
                && player instanceof ServerPlayer serverPlayer) {
            SatelliteSavedData data = SatelliteSavedData.get(serverLevel);
            SatelliteSavedData.SatelliteRecord record = data.satellite(frequency(stack)).orElse(null);
            if (record != null && mode == Mode.COORDINATE) {
                // ItemSatDesignator dispatches by satellite interface: laser
                // satellites are SAT_PANEL and receive onClick(X,Z); only
                // coordinate satellites receive onCoordAction(X,Y,Z).
                if (record.kind() == SatelliteSavedData.SatelliteKind.LASER) {
                    data.performPanelAction(serverLevel, record, target);
                } else if (data.supportsCoordinateAction(record)) {
                    data.performCoordinateAction(serverLevel, serverPlayer, record, target);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public boolean isInterface() {
        return this.mode == Mode.INTERFACE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.satellite.tool." + mode.name().toLowerCase())
                .withStyle(ChatFormatting.GRAY));
    }
}

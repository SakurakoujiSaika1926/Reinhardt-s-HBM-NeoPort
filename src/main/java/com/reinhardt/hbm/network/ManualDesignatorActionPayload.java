package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.LegacyManualDesignatorItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative coordinate edit sent by the manual designator GUI. */
public record ManualDesignatorActionPayload(int operator, int value, int reference)
        implements CustomPacketPayload {
    private static final int[] STEPS = {1, 5, 10, 50, 100};

    public static final Type<ManualDesignatorActionPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("manual_designator_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ManualDesignatorActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ManualDesignatorActionPayload::operator,
                    ByteBufCodecs.VAR_INT, ManualDesignatorActionPayload::value,
                    ByteBufCodecs.VAR_INT, ManualDesignatorActionPayload::reference,
                    ManualDesignatorActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ManualDesignatorActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.getMainHandItem().getItem() instanceof LegacyManualDesignatorItem)
                || (payload.reference() != 0 && payload.reference() != 1)) {
            return;
        }

        boolean setToPlayer = payload.operator() == 2 && payload.value() == 0;
        boolean stepChange = (payload.operator() == 0 || payload.operator() == 1)
                && isAllowedStep(payload.value());
        if (!setToPlayer && !stepChange) {
            return;
        }

        ItemStack held = player.getMainHandItem();
        CompoundTag data = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String coordinate = payload.reference() == 0 ? "xCoord" : "zCoord";
        if (setToPlayer) {
            double playerCoordinate = payload.reference() == 0 ? player.getX() : player.getZ();
            data.putInt(coordinate, (int) Math.round(playerCoordinate));
        } else {
            int current = data.getInt(coordinate);
            data.putInt(coordinate, payload.operator() == 0
                    ? current + payload.value() : current - payload.value());
        }
        held.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static boolean isAllowedStep(int value) {
        for (int step : STEPS) {
            if (step == value) return true;
        }
        return false;
    }
}

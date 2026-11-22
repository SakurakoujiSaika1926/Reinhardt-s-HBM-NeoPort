package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.HeaterBlockEntity;
import com.reinhardt.hbm.menu.HeaterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OilburnerRatePayload(BlockPos pos, int burnRate) implements CustomPacketPayload {
    public static final Type<OilburnerRatePayload> TYPE = new Type<>(ReinhardtsHBM.id("oilburner_rate"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OilburnerRatePayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public OilburnerRatePayload decode(RegistryFriendlyByteBuf buffer) {
                    return new OilburnerRatePayload(buffer.readBlockPos(), buffer.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, OilburnerRatePayload payload) {
                    buffer.writeBlockPos(payload.pos());
                    buffer.writeVarInt(payload.burnRate());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OilburnerRatePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof HeaterMenu menu)
                || !menu.isOilburnerLayout()
                || !menu.blockPos().equals(payload.pos())
                || !menu.stillValid(player)) {
            return;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(payload.pos());
        if (blockEntity instanceof HeaterBlockEntity heater
                && heater.kind() == HeaterBlockEntity.Kind.OILBURNER) {
            heater.setOilburnerBurnRate(payload.burnRate());
            menu.broadcastChanges();
        }
    }
}

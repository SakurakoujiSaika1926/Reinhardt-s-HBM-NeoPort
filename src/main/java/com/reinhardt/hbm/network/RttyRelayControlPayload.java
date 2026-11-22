package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.RadioTorchBlock;
import com.reinhardt.hbm.blockentity.RadioTorchBlockEntity;
import com.reinhardt.hbm.menu.RttyRelayMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RttyRelayControlPayload(BlockPos pos, int action, boolean polling,
                                      String channel, String expression) implements CustomPacketPayload {
    public static final int ACTION_POLLING = 0;
    public static final int ACTION_SAVE = 1;
    public static final Type<RttyRelayControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("rtty_relay_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RttyRelayControlPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public RttyRelayControlPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new RttyRelayControlPayload(buffer.readBlockPos(), buffer.readVarInt(),
                            buffer.readBoolean(), buffer.readUtf(RadioTorchBlockEntity.CHANNEL_LIMIT),
                            buffer.readUtf(100));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, RttyRelayControlPayload payload) {
                    buffer.writeBlockPos(payload.pos());
                    buffer.writeVarInt(payload.action());
                    buffer.writeBoolean(payload.polling());
                    buffer.writeUtf(payload.channel(), RadioTorchBlockEntity.CHANNEL_LIMIT);
                    buffer.writeUtf(payload.expression(), 100);
                }
            };

    public RttyRelayControlPayload {
        channel = channel == null ? "" : channel;
        expression = expression == null ? "" : expression;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RttyRelayControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof RttyRelayMenu menu)
                || !menu.blockPos().equals(payload.pos())
                || player.distanceToSqr(payload.pos().getX() + 0.5D, payload.pos().getY() + 0.5D,
                payload.pos().getZ() + 0.5D) >= 256.0D
                || !(player.level().getBlockEntity(payload.pos()) instanceof RadioTorchBlockEntity relay)
                || relay.kind() != RadioTorchBlock.Kind.RELAY) {
            return;
        }

        switch (payload.action()) {
            case ACTION_POLLING -> relay.setRelayPolling(payload.polling());
            case ACTION_SAVE -> relay.setRelayConfiguration(payload.channel(), payload.expression());
            default -> {
            }
        }
    }
}

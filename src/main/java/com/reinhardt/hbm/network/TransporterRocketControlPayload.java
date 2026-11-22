package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import com.reinhardt.hbm.menu.TransporterRocketMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative threshold slider and transporter-name edits. */
public record TransporterRocketControlPayload(BlockPos pos, int threshold, String name) implements CustomPacketPayload {
    public static final Type<TransporterRocketControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("transporter_rocket_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TransporterRocketControlPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TransporterRocketControlPayload decode(RegistryFriendlyByteBuf buffer) {
            return new TransporterRocketControlPayload(buffer.readBlockPos(), buffer.readVarInt(), buffer.readUtf(64));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, TransporterRocketControlPayload payload) {
            buffer.writeBlockPos(payload.pos());
            buffer.writeVarInt(payload.threshold());
            buffer.writeUtf(payload.name(), 64);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TransporterRocketControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof TransporterRocketMenu menu)
                || !menu.blockPos().equals(payload.pos())
                || !(player.level().getBlockEntity(payload.pos()) instanceof TransporterRocketBlockEntity transporter)) {
            return;
        }
        transporter.setThresholdExponent(payload.threshold());
        transporter.setTransporterName(payload.name());
        player.containerMenu.broadcastChanges();
    }
}

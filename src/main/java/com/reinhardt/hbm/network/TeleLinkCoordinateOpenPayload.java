package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.screen.TeleLinkCoordinateScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the unloaded-destination coordinate editor for a held TeleLinker. */
public record TeleLinkCoordinateOpenPayload(
        int x, int y, int z, String dimension, boolean offhand
) implements CustomPacketPayload {
    private static final int DIMENSION_ID_LIMIT = 128;
    public static final Type<TeleLinkCoordinateOpenPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("telelink_coordinate_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeleLinkCoordinateOpenPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TeleLinkCoordinateOpenPayload decode(RegistryFriendlyByteBuf buffer) {
            return new TeleLinkCoordinateOpenPayload(
                    buffer.readInt(), buffer.readInt(), buffer.readInt(),
                    buffer.readUtf(DIMENSION_ID_LIMIT), buffer.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, TeleLinkCoordinateOpenPayload payload) {
            buffer.writeInt(payload.x());
            buffer.writeInt(payload.y());
            buffer.writeInt(payload.z());
            buffer.writeUtf(payload.dimension(), DIMENSION_ID_LIMIT);
            buffer.writeBoolean(payload.offhand());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TeleLinkCoordinateOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TeleLinkCoordinateScreen.open(
                payload.x(), payload.y(), payload.z(), payload.dimension(), payload.offhand()));
    }
}

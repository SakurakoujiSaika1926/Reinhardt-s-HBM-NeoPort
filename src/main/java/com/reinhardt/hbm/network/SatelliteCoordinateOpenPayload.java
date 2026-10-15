package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.screen.SatelliteCoordinateScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative connection state used to open the legacy coordinate panel. */
public record SatelliteCoordinateOpenPayload(
        int frequency,
        boolean connected,
        boolean offhand
) implements CustomPacketPayload {
    public static final Type<SatelliteCoordinateOpenPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("satellite_coordinate_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SatelliteCoordinateOpenPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SatelliteCoordinateOpenPayload decode(RegistryFriendlyByteBuf buffer) {
            return new SatelliteCoordinateOpenPayload(buffer.readInt(), buffer.readBoolean(), buffer.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, SatelliteCoordinateOpenPayload payload) {
            buffer.writeInt(payload.frequency());
            buffer.writeBoolean(payload.connected());
            buffer.writeBoolean(payload.offhand());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SatelliteCoordinateOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SatelliteCoordinateScreen.open(
                payload.frequency(), payload.connected(), payload.offhand()));
    }
}

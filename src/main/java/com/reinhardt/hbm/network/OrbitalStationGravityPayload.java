package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-resolved local artificial-gravity state for an orbital player. */
public record OrbitalStationGravityPayload(int gridX, int gridZ, boolean active, float gravityMultiplier)
        implements CustomPacketPayload {
    public static final Type<OrbitalStationGravityPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("orbital_station_gravity"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OrbitalStationGravityPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public OrbitalStationGravityPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new OrbitalStationGravityPayload(buffer.readVarInt(), buffer.readVarInt(),
                            buffer.readBoolean(), buffer.readFloat());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, OrbitalStationGravityPayload payload) {
                    buffer.writeVarInt(payload.gridX);
                    buffer.writeVarInt(payload.gridZ);
                    buffer.writeBoolean(payload.active);
                    buffer.writeFloat(payload.gravityMultiplier);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OrbitalStationGravityPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> OrbitalStationClientGravity.accept(
                payload.gridX, payload.gridZ, payload.active, payload.gravityMultiplier));
    }
}

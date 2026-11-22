package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.ExplosionClientEffects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SmallExplosionEffectPayload(
        double x,
        double y,
        double z,
        int cloudCount,
        float cloudScale,
        float cloudSpeedMultiplier
) implements CustomPacketPayload {
    public static final Type<SmallExplosionEffectPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("small_explosion_effect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SmallExplosionEffectPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SmallExplosionEffectPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new SmallExplosionEffectPayload(
                            buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                            buffer.readVarInt(), buffer.readFloat(), buffer.readFloat());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, SmallExplosionEffectPayload payload) {
                    buffer.writeDouble(payload.x());
                    buffer.writeDouble(payload.y());
                    buffer.writeDouble(payload.z());
                    buffer.writeVarInt(payload.cloudCount());
                    buffer.writeFloat(payload.cloudScale());
                    buffer.writeFloat(payload.cloudSpeedMultiplier());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SmallExplosionEffectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ExplosionClientEffects.acceptSmall(payload));
    }
}

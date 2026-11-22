package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.screen.ManualDesignatorScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the manual target coordinate editor on the client. */
public record ManualDesignatorOpenPayload() implements CustomPacketPayload {
    public static final Type<ManualDesignatorOpenPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("manual_designator_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ManualDesignatorOpenPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public ManualDesignatorOpenPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new ManualDesignatorOpenPayload();
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, ManualDesignatorOpenPayload payload) {
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ManualDesignatorOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(ManualDesignatorScreen::open);
    }
}

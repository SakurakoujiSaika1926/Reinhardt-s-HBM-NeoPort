package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.SurveyScannerMarkerRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** Per-player survey-scanner markers for bedrock ore and bedrock oil. */
public record SurveyMarkersPayload(List<SurveyMarkersPayload.Marker> markers) implements CustomPacketPayload {
    private static final int MAX_MARKERS = 256;
    public static final Type<SurveyMarkersPayload> TYPE = new Type<>(ReinhardtsHBM.id("survey_markers"));
    public static final net.minecraft.network.codec.StreamCodec<RegistryFriendlyByteBuf, SurveyMarkersPayload> STREAM_CODEC =
            new net.minecraft.network.codec.StreamCodec<>() {
                @Override
                public SurveyMarkersPayload decode(RegistryFriendlyByteBuf buffer) {
                    int count = buffer.readVarInt();
                    if (count < 0 || count > MAX_MARKERS) {
                        throw new IllegalArgumentException("Invalid survey marker count: " + count);
                    }
                    List<Marker> markers = new ArrayList<>(count);
                    for (int index = 0; index < count; index++) {
                        markers.add(new Marker(buffer.readBlockPos(), buffer.readInt(), buffer.readUtf(64)));
                    }
                    return new SurveyMarkersPayload(markers);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, SurveyMarkersPayload payload) {
                    if (payload.markers().size() > MAX_MARKERS) {
                        throw new IllegalArgumentException("Too many survey markers: " + payload.markers().size());
                    }
                    buffer.writeVarInt(payload.markers().size());
                    for (Marker marker : payload.markers()) {
                        buffer.writeBlockPos(marker.pos());
                        buffer.writeInt(marker.color());
                        buffer.writeUtf(marker.label(), 64);
                    }
                }
            };

    public SurveyMarkersPayload {
        markers = List.copyOf(markers);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SurveyMarkersPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> SurveyScannerMarkerRenderer.accept(payload.markers()));
    }

    public record Marker(BlockPos pos, int color, String label) {
    }
}

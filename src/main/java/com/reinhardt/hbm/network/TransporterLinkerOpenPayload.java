package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.screen.TransporterLinkerScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/** Server-built, loaded-only target list for the transporter-linker screen. */
public record TransporterLinkerOpenPayload(int sourceX, int sourceY, int sourceZ, List<Entry> entries)
        implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 4_096;
    private static final int TEXT_LIMIT = 128;
    public static final Type<TransporterLinkerOpenPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("transporter_linker_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TransporterLinkerOpenPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TransporterLinkerOpenPayload decode(RegistryFriendlyByteBuf buffer) {
            int count = buffer.readVarInt();
            if (count < 0 || count > MAX_ENTRIES) throw new IllegalArgumentException("Invalid transporter list size: " + count);
            List<Entry> entries = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                entries.add(new Entry(buffer.readUtf(TEXT_LIMIT), buffer.readInt(), buffer.readInt(), buffer.readInt(),
                        buffer.readUtf(TEXT_LIMIT), buffer.readBoolean()));
            }
            return new TransporterLinkerOpenPayload(buffer.readInt(), buffer.readInt(), buffer.readInt(), entries);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, TransporterLinkerOpenPayload payload) {
            buffer.writeVarInt(payload.entries().size());
            for (Entry entry : payload.entries()) {
                buffer.writeUtf(entry.dimension(), TEXT_LIMIT);
                buffer.writeInt(entry.x());
                buffer.writeInt(entry.y());
                buffer.writeInt(entry.z());
                buffer.writeUtf(entry.name(), TEXT_LIMIT);
                buffer.writeBoolean(entry.linked());
            }
            buffer.writeInt(payload.sourceX());
            buffer.writeInt(payload.sourceY());
            buffer.writeInt(payload.sourceZ());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TransporterLinkerOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> TransporterLinkerScreen.open(payload));
    }

    public record Entry(String dimension, int x, int y, int z, String name, boolean linked) {
    }
}

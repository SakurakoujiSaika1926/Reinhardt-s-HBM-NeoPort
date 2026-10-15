package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.LegacySatelliteCoordinateItem;
import com.reinhardt.hbm.item.SatelliteChipItem;
import com.reinhardt.hbm.satellite.SatelliteSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Coordinate entry submitted by the exact {@code sat_coord} interaction. */
public record SatelliteCoordinateActionPayload(
        int x,
        int y,
        int z,
        boolean hasY,
        int frequency,
        boolean offhand
) implements CustomPacketPayload {
    private static final int LEGACY_COORDINATE_LIMIT = 9_999_999;

    public static final Type<SatelliteCoordinateActionPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("satellite_coordinate_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SatelliteCoordinateActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SatelliteCoordinateActionPayload decode(RegistryFriendlyByteBuf buffer) {
            return new SatelliteCoordinateActionPayload(
                    buffer.readInt(), buffer.readInt(), buffer.readInt(),
                    buffer.readBoolean(), buffer.readInt(), buffer.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, SatelliteCoordinateActionPayload payload) {
            buffer.writeInt(payload.x());
            buffer.writeInt(payload.y());
            buffer.writeInt(payload.z());
            buffer.writeBoolean(payload.hasY());
            buffer.writeInt(payload.frequency());
            buffer.writeBoolean(payload.offhand());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SatelliteCoordinateActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.level() instanceof ServerLevel level)
                || !withinLegacyCoordinateRange(payload)) {
            return;
        }

        InteractionHand hand = payload.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof LegacySatelliteCoordinateItem)
                || SatelliteChipItem.frequency(held) != payload.frequency()) {
            return;
        }

        SatelliteSavedData data = SatelliteSavedData.get(level);
        SatelliteSavedData.SatelliteRecord record = data.satellite(payload.frequency()).orElse(null);
        if (record == null) {
            return;
        }

        // ItemSatInterface sent -1 when Y was deliberately left blank.
        int y = payload.hasY() ? payload.y() : -1;
        data.performCoordinateAction(level, player, record, new BlockPos(payload.x(), y, payload.z()));
    }

    private static boolean withinLegacyCoordinateRange(SatelliteCoordinateActionPayload payload) {
        return Math.abs((long) payload.x()) <= LEGACY_COORDINATE_LIMIT
                && Math.abs((long) payload.z()) <= LEGACY_COORDINATE_LIMIT
                && (!payload.hasY() || Math.abs((long) payload.y()) <= LEGACY_COORDINATE_LIMIT);
    }
}

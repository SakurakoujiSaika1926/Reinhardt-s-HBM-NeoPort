package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.OrbitalStationComputerBlockEntity;
import com.reinhardt.hbm.menu.OrbitalStationComputerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server authority for the old computer's NBTControlPacket name/gravity keys. */
public record OrbitalStationComputerControlPayload(BlockPos pos, int action, String text) implements CustomPacketPayload {
    public static final int SET_NAME = 0;
    public static final int SET_GRAVITY = 1;
    // GuiTextField in the 1.7.10 source keeps its default 32-character limit;
    // its pixel width is 136, but that is not a text-length limit.
    private static final int MAX_NAME_LENGTH = 32;
    public static final Type<OrbitalStationComputerControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("orbital_station_computer_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OrbitalStationComputerControlPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override public OrbitalStationComputerControlPayload decode(RegistryFriendlyByteBuf buffer) {
            return new OrbitalStationComputerControlPayload(buffer.readBlockPos(), buffer.readVarInt(),
                    buffer.readUtf(MAX_NAME_LENGTH));
        }
        @Override public void encode(RegistryFriendlyByteBuf buffer, OrbitalStationComputerControlPayload payload) {
            buffer.writeBlockPos(payload.pos());
            buffer.writeVarInt(payload.action());
            buffer.writeUtf(payload.text(), MAX_NAME_LENGTH);
        }
    };

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OrbitalStationComputerControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof OrbitalStationComputerMenu menu)
                || !menu.blockPos().equals(payload.pos())) return;
        BlockEntity entity = player.level().getBlockEntity(payload.pos());
        if (!(entity instanceof OrbitalStationComputerBlockEntity computer)) return;
        switch (payload.action()) {
            case SET_NAME -> computer.setStationName(payload.text());
            case SET_GRAVITY -> computer.setGravityEnabled(Boolean.parseBoolean(payload.text()));
            default -> { }
        }
    }
}

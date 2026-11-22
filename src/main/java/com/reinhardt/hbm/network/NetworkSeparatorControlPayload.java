package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.NetworkSeparatorBlockEntity;
import com.reinhardt.hbm.menu.NetworkSeparatorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record NetworkSeparatorControlPayload(BlockPos pos, boolean hasLimit, long limit, int priority)
        implements CustomPacketPayload {
    public static final Type<NetworkSeparatorControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("network_separator_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NetworkSeparatorControlPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public NetworkSeparatorControlPayload decode(RegistryFriendlyByteBuf buffer) {
                    BlockPos pos = buffer.readBlockPos();
                    boolean hasLimit = buffer.readBoolean();
                    long limit = hasLimit ? buffer.readLong() : 0L;
                    return new NetworkSeparatorControlPayload(pos, hasLimit, limit, buffer.readVarInt());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, NetworkSeparatorControlPayload payload) {
                    buffer.writeBlockPos(payload.pos());
                    buffer.writeBoolean(payload.hasLimit());
                    if (payload.hasLimit()) buffer.writeLong(payload.limit());
                    buffer.writeVarInt(payload.priority());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(NetworkSeparatorControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof NetworkSeparatorMenu menu)
                || !menu.blockPos().equals(payload.pos())
                || player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > 128.0D) {
            return;
        }
        BlockEntity entity = player.level().getBlockEntity(payload.pos());
        if (!(entity instanceof NetworkSeparatorBlockEntity separator)) return;
        if (payload.hasLimit()) separator.setConfiguredLimit(payload.limit());
        separator.setPriorityOrdinal(payload.priority());
    }
}

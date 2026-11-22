package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Compact visual state for an RBMK column.
 *
 * <p>The legacy {@code TileEntityRBMKBase} used {@code networkPackNT()} for
 * this path.  Its packet contained only the live values a client needed,
 * rather than its complete disk NBT.  Sending a NeoForge block-entity update
 * here serialised every console/display array and every tank for every core
 * component once per tick, which made a large reactor a packet and GC sink.</p>
 */
public record RbmkRenderSyncPayload(
        BlockPos pos,
        double heat,
        double flux,
        double controlLevel,
        int reasimWater,
        int reasimSteam,
        int craneIndicator,
        int fuelChannelColor,
        int colorGroup,
        int lidType,
        boolean hasLid,
        boolean hasFuel
) implements CustomPacketPayload {
    /** The old RBMK base used a 15-block packet tracking range. */
    private static final double TRACKING_RANGE_SQR = 15.0D * 15.0D;

    public static final Type<RbmkRenderSyncPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("rbmk_render_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RbmkRenderSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public RbmkRenderSyncPayload decode(RegistryFriendlyByteBuf buffer) {
            BlockPos pos = buffer.readBlockPos();
            double heat = buffer.readDouble();
            double flux = buffer.readDouble();
            double controlLevel = buffer.readDouble();
            int reasimWater = buffer.readVarInt();
            int reasimSteam = buffer.readVarInt();
            int craneIndicator = buffer.readUnsignedByte();
            int fuelChannelColor = buffer.readInt();
            int colorGroup = buffer.readByte() - 1;
            int lidType = buffer.readUnsignedByte();
            int flags = buffer.readUnsignedByte();
            return new RbmkRenderSyncPayload(pos, heat, flux, controlLevel,
                    reasimWater, reasimSteam, craneIndicator, fuelChannelColor,
                    colorGroup, lidType, (flags & 1) != 0, (flags & 2) != 0);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, RbmkRenderSyncPayload payload) {
            buffer.writeBlockPos(payload.pos());
            buffer.writeDouble(payload.heat());
            buffer.writeDouble(payload.flux());
            buffer.writeDouble(payload.controlLevel());
            buffer.writeVarInt(payload.reasimWater());
            buffer.writeVarInt(payload.reasimSteam());
            buffer.writeByte(Math.max(0, Math.min(255, payload.craneIndicator())));
            buffer.writeInt(payload.fuelChannelColor());
            buffer.writeByte(Math.max(0, Math.min(5, payload.colorGroup() + 1)));
            buffer.writeByte(Math.max(0, Math.min(255, payload.lidType())));
            buffer.writeByte((payload.hasLid() ? 1 : 0) | (payload.hasFuel() ? 2 : 0));
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void sendToTracking(ServerLevel level, RbmkRenderSyncPayload payload) {
        double centerX = payload.pos().getX() + 0.5D;
        double centerY = payload.pos().getY() + 0.5D;
        double centerZ = payload.pos().getZ() + 0.5D;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(centerX, centerY, centerZ) <= TRACKING_RANGE_SQR) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    public static void handle(RbmkRenderSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().level() instanceof ClientLevel level
                    && level.getBlockEntity(payload.pos()) instanceof RbmkComponentBlockEntity rbmk) {
                rbmk.applyClientRenderSync(payload);
            }
        });
    }
}

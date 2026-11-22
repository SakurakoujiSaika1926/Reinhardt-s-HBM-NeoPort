package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.FluidPumpBlockEntity;
import com.reinhardt.hbm.menu.FluidPumpMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies the three settings together when the pump screen closes. */
public record FluidPumpControlPayload(BlockPos pos, boolean hasBufferSize, int bufferSize,
                                      int pressure, int priorityOrdinal) implements CustomPacketPayload {
    public static final Type<FluidPumpControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("fluid_pump_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FluidPumpControlPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public FluidPumpControlPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new FluidPumpControlPayload(buffer.readBlockPos(), buffer.readBoolean(),
                            buffer.readInt(), buffer.readByte(), buffer.readByte());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, FluidPumpControlPayload payload) {
                    buffer.writeBlockPos(payload.pos());
                    buffer.writeBoolean(payload.hasBufferSize());
                    buffer.writeInt(payload.bufferSize());
                    buffer.writeByte(payload.pressure());
                    buffer.writeByte(payload.priorityOrdinal());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FluidPumpControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof FluidPumpMenu menu)
                || !menu.blockPos().equals(payload.pos())
                || !menu.stillValid(player)) {
            return;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(payload.pos());
        if (blockEntity instanceof FluidPumpBlockEntity pump) {
            pump.applyGuiSettings(payload.hasBufferSize(), payload.bufferSize(),
                    payload.pressure(), payload.priorityOrdinal());
            menu.broadcastChanges();
        }
    }
}

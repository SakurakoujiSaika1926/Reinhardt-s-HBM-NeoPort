package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.RocketAssemblyMachineBlockEntity;
import com.reinhardt.hbm.menu.RocketAssemblyMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative construct/deconstruct buttons from GUIMachineRocketAssembly. */
public record RocketAssemblyControlPayload(BlockPos pos, Action action) implements CustomPacketPayload {
    public enum Action { CONSTRUCT, DECONSTRUCT }

    public static final Type<RocketAssemblyControlPayload> TYPE = new Type<>(ReinhardtsHBM.id("rocket_assembly_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RocketAssemblyControlPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public RocketAssemblyControlPayload decode(RegistryFriendlyByteBuf buffer) {
            return new RocketAssemblyControlPayload(buffer.readBlockPos(), buffer.readEnum(Action.class));
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, RocketAssemblyControlPayload payload) {
            buffer.writeBlockPos(payload.pos());
            buffer.writeEnum(payload.action());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RocketAssemblyControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof RocketAssemblyMenu menu)
                || !menu.blockPos().equals(payload.pos())) {
            return;
        }
        BlockEntity entity = player.level().getBlockEntity(payload.pos());
        if (!(entity instanceof RocketAssemblyMachineBlockEntity machine)
                || !true) {
            return;
        }
        if (payload.action() == Action.CONSTRUCT) {
            machine.constructRocket();
        } else {
            machine.deconstructRocket();
        }
        player.containerMenu.broadcastChanges();
    }
}

package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.RocketLaunchPadBlockEntity;
import com.reinhardt.hbm.menu.RocketLaunchPadMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative equivalent of the old launch-pad NBT "launch" button. */
public record RocketLaunchPadControlPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<RocketLaunchPadControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("rocket_launch_pad_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RocketLaunchPadControlPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public RocketLaunchPadControlPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new RocketLaunchPadControlPayload(buffer.readBlockPos());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, RocketLaunchPadControlPayload payload) {
                    buffer.writeBlockPos(payload.pos());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RocketLaunchPadControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof RocketLaunchPadMenu menu)
                || !menu.blockPos().equals(payload.pos()) || !menu.stillValid(player)) {
            return;
        }
        BlockEntity entity = player.level().getBlockEntity(payload.pos());
        if (entity instanceof RocketLaunchPadBlockEntity launchpad) {
            launchpad.launch(player);
            player.containerMenu.broadcastChanges();
        }
    }
}

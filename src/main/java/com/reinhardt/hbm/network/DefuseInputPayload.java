package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.menu.DefuseMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 拆弹终端的方向输入。 */
public record DefuseInputPayload(BlockPos pos, int direction) implements CustomPacketPayload {
    public static final Type<DefuseInputPayload> TYPE = new Type<>(ReinhardtsHBM.id("defuse_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DefuseInputPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            DefuseInputPayload::pos,
            ByteBufCodecs.VAR_INT,
            DefuseInputPayload::direction,
            DefuseInputPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DefuseInputPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.containerMenu instanceof DefuseMenu menu) || !menu.getPos().equals(payload.pos())) {
                return;
            }
            menu.input(player, payload.direction());
        });
    }
}

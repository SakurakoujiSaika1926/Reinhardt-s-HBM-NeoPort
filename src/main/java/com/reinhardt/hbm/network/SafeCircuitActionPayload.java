package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.SafeBlockEntity;
import com.reinhardt.hbm.menu.SafeCircuitMenu;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 保险箱电路解谜动作：放置、移动、旋转、返还元件。
 */
public record SafeCircuitActionPayload(BlockPos pos, int action, int a, int b, int rotation, int shape)
        implements CustomPacketPayload {
    public static final Type<SafeCircuitActionPayload> TYPE = new Type<>(ReinhardtsHBM.id("safe_circuit_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SafeCircuitActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            SafeCircuitActionPayload::pos,
            ByteBufCodecs.VAR_INT,
            SafeCircuitActionPayload::action,
            ByteBufCodecs.VAR_INT,
            SafeCircuitActionPayload::a,
            ByteBufCodecs.VAR_INT,
            SafeCircuitActionPayload::b,
            ByteBufCodecs.VAR_INT,
            SafeCircuitActionPayload::rotation,
            ByteBufCodecs.VAR_INT,
            SafeCircuitActionPayload::shape,
            SafeCircuitActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SafeCircuitActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.containerMenu instanceof SafeCircuitMenu menu) || !menu.getPos().equals(payload.pos())) {
                return;
            }
            if (!(player.level().getBlockEntity(payload.pos()) instanceof SafeBlockEntity safe) || !safe.isLocked()) {
                return;
            }
            if (safe.applyCircuitAction(payload.action(), payload.a(), payload.b(), payload.rotation(), payload.shape())) {
                safe.unlock();
                player.level().playSound(null, payload.pos(), HbmSoundEvents.LOCK_OPEN.get(),
                        SoundSource.BLOCKS, 1.0F, 1.0F);
                // 解谜完成后直接打开保险箱容器，无需再次交互。
                safe.releaseSpiders(player);
                player.openMenu(safe, buffer -> buffer.writeBlockPos(payload.pos()));
            }
        });
    }
}

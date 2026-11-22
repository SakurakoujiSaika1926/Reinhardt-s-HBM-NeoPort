package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.OrbitalStationLauncherBlockEntity;
import com.reinhardt.hbm.menu.OrbitalStationLauncherMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative replacement for the old station-launcher NBT launch control. */
public record OrbitalStationLauncherControlPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<OrbitalStationLauncherControlPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("orbital_station_launcher_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OrbitalStationLauncherControlPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override public OrbitalStationLauncherControlPayload decode(RegistryFriendlyByteBuf buffer) {
                    return new OrbitalStationLauncherControlPayload(buffer.readBlockPos());
                }
                @Override public void encode(RegistryFriendlyByteBuf buffer, OrbitalStationLauncherControlPayload payload) {
                    buffer.writeBlockPos(payload.pos());
                }
            };

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OrbitalStationLauncherControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof OrbitalStationLauncherMenu menu)
                || !menu.blockPos().equals(payload.pos()) || !menu.stillValid(player)) return;
        BlockEntity entity = player.level().getBlockEntity(payload.pos());
        if (entity instanceof OrbitalStationLauncherBlockEntity launcher) {
            launcher.launch(player);
            player.containerMenu.broadcastChanges();
        }
    }
}

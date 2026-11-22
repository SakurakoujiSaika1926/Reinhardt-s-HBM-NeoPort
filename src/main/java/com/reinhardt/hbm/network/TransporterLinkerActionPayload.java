package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import com.reinhardt.hbm.item.TransporterLinkerItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Validates link/unlink selection for {@link TransporterLinkerItem}. */
public record TransporterLinkerActionPayload(
        int sourceX, int sourceY, int sourceZ, String targetDimension, int targetX, int targetY, int targetZ, boolean unlink
) implements CustomPacketPayload {
    private static final int DIMENSION_LIMIT = 128;
    public static final Type<TransporterLinkerActionPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("transporter_linker_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TransporterLinkerActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TransporterLinkerActionPayload decode(RegistryFriendlyByteBuf buffer) {
            return new TransporterLinkerActionPayload(buffer.readInt(), buffer.readInt(), buffer.readInt(),
                    buffer.readUtf(DIMENSION_LIMIT), buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, TransporterLinkerActionPayload payload) {
            buffer.writeInt(payload.sourceX());
            buffer.writeInt(payload.sourceY());
            buffer.writeInt(payload.sourceZ());
            buffer.writeUtf(payload.targetDimension(), DIMENSION_LIMIT);
            buffer.writeInt(payload.targetX());
            buffer.writeInt(payload.targetY());
            buffer.writeInt(payload.targetZ());
            buffer.writeBoolean(payload.unlink());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TransporterLinkerActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || Math.abs((long) payload.targetX()) > 29_999_984L
                || Math.abs((long) payload.targetZ()) > 29_999_984L) return;
        ResourceLocation id = ResourceLocation.tryParse(payload.targetDimension());
        if (id == null) return;
        ServerLevel sourceLevel = player.serverLevel();
        if (!(sourceLevel.getBlockEntity(new BlockPos(payload.sourceX(), payload.sourceY(), payload.sourceZ()))
                instanceof TransporterRocketBlockEntity source)) return;
        ItemStack held = player.getMainHandItem().getItem() instanceof TransporterLinkerItem
                ? player.getMainHandItem() : player.getOffhandItem();
        if (!(held.getItem() instanceof TransporterLinkerItem)) return;
        TransporterRocketBlockEntity.TransporterLocation target = new TransporterRocketBlockEntity.TransporterLocation(
                ResourceKey.create(Registries.DIMENSION, id), new BlockPos(payload.targetX(), payload.targetY(), payload.targetZ()));
        if (!TransporterLinkerItem.containsLocation(held, target)) return;
        if (payload.unlink()) {
            if (source.isLinkedTo(target)) source.unlinkTransporter();
        } else if (source.canLink(sourceLevel, target)) {
            source.linkTo(sourceLevel, target);
        }
    }
}

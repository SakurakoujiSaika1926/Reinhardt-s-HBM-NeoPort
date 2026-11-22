package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.TeleLinkItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-side validation and storage for an unloaded TeleLink destination. */
public record TeleLinkCoordinateActionPayload(
        int x, int y, int z, String dimension, boolean offhand
) implements CustomPacketPayload {
    private static final int DIMENSION_ID_LIMIT = 128;
    private static final int WORLD_COORDINATE_LIMIT = 29_999_984;
    public static final Type<TeleLinkCoordinateActionPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("telelink_coordinate_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeleLinkCoordinateActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TeleLinkCoordinateActionPayload decode(RegistryFriendlyByteBuf buffer) {
            return new TeleLinkCoordinateActionPayload(
                    buffer.readInt(), buffer.readInt(), buffer.readInt(),
                    buffer.readUtf(DIMENSION_ID_LIMIT), buffer.readBoolean());
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buffer, TeleLinkCoordinateActionPayload payload) {
            buffer.writeInt(payload.x());
            buffer.writeInt(payload.y());
            buffer.writeInt(payload.z());
            buffer.writeUtf(payload.dimension(), DIMENSION_ID_LIMIT);
            buffer.writeBoolean(payload.offhand());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TeleLinkCoordinateActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
                || Math.abs((long) payload.x()) > WORLD_COORDINATE_LIMIT
                || Math.abs((long) payload.z()) > WORLD_COORDINATE_LIMIT) {
            return;
        }
        InteractionHand hand = payload.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof TeleLinkItem)) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(payload.dimension());
        if (id == null) {
            invalid(player);
            return;
        }
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
        ServerLevel targetLevel = player.server.getLevel(dimension);
        if (targetLevel == null || payload.y() < targetLevel.getMinBuildHeight()
                || payload.y() >= targetLevel.getMaxBuildHeight()) {
            invalid(player);
            return;
        }
        TeleLinkItem.setTarget(held, new BlockPos(payload.x(), payload.y(), payload.z()), dimension);
        player.displayClientMessage(Component.translatable(
                "item.reinhardtshbm.linker.coordinate_saved", payload.x(), payload.y(), payload.z(), id), false);
    }

    private static void invalid(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("item.reinhardtshbm.linker.invalid_coordinate"), false);
    }
}

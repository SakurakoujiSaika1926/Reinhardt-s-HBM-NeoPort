package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public record SetFluidIdentifierBookmarksPayload(List<String> bookmarkNames)
        implements CustomPacketPayload {
    public static final Type<SetFluidIdentifierBookmarksPayload> TYPE =
            new Type<>(ReinhardtsHBM.id("set_fluid_identifier_bookmarks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetFluidIdentifierBookmarksPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SetFluidIdentifierBookmarksPayload decode(RegistryFriendlyByteBuf buffer) {
                    int count = buffer.readVarInt();
                    if (count < 0 || count > FluidIdentifierItem.BOOKMARK_CAPACITY) {
                        throw new IllegalArgumentException("Invalid fluid identifier bookmark count: " + count);
                    }
                    ArrayList<String> names = new ArrayList<>(count);
                    for (int index = 0; index < count; index++) {
                        names.add(buffer.readUtf(128));
                    }
                    return new SetFluidIdentifierBookmarksPayload(List.copyOf(names));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buffer, SetFluidIdentifierBookmarksPayload payload) {
                    if (payload.bookmarkNames().size() > FluidIdentifierItem.BOOKMARK_CAPACITY) {
                        throw new IllegalArgumentException(
                                "Too many fluid identifier bookmarks: " + payload.bookmarkNames().size());
                    }
                    buffer.writeVarInt(payload.bookmarkNames().size());
                    for (String name : payload.bookmarkNames()) {
                        buffer.writeUtf(name, 128);
                    }
                }
            };

    public SetFluidIdentifierBookmarksPayload {
        bookmarkNames = List.copyOf(bookmarkNames);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetFluidIdentifierBookmarksPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof FluidIdentifierItem)) {
            stack = player.getOffhandItem();
        }
        if (!(stack.getItem() instanceof FluidIdentifierItem)) {
            return;
        }

        LinkedHashSet<HbmFluidDefinition> validated = new LinkedHashSet<>();
        for (String name : payload.bookmarkNames()) {
            HbmFluids.byName(name)
                    .filter(fluid -> !fluid.isNone() && fluid.allowsFluidIdentifier())
                    .ifPresent(validated::add);
            if (validated.size() >= FluidIdentifierItem.BOOKMARK_CAPACITY) {
                break;
            }
        }
        FluidIdentifierItem.setBookmarks(stack, List.copyOf(validated));
        player.containerMenu.broadcastChanges();
    }
}

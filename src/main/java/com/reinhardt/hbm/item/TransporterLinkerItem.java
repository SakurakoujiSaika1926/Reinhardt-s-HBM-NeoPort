package com.reinhardt.hbm.item;

import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import com.reinhardt.hbm.network.TransporterLinkerOpenPayload;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Literal functional port of {@code ItemTransporterLinker}.
 *
 * <p>Crouch-use records a loaded cargo platform.  Normal use opens the
 * original selection workflow; all stored locations are revalidated on the
 * server before they are presented or linked.  That keeps the old "loaded
 * targets only" rule instead of turning the linker into a coordinate
 * teleporter.</p>
 */
public final class TransporterLinkerItem extends Item {
    private static final String LOCATIONS = "transporters";
    private static final String DIMENSION = "dimension";
    private static final String POSITION = "position";

    public TransporterLinkerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockEntity entity = context.getLevel().getBlockEntity(context.getClickedPos());
        if (entity instanceof MachineDummyBlockEntity dummy) entity = dummy.core();
        if (!(entity instanceof TransporterRocketBlockEntity source)) return InteractionResult.PASS;

        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getLevel() instanceof ServerLevel level) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.CONSUME;
        }

        ItemStack stack = context.getItemInHand();
        TransporterRocketBlockEntity.TransporterLocation location =
                TransporterRocketBlockEntity.TransporterLocation.of(level, source.getBlockPos());
        if (player.isShiftKeyDown()) {
            addLocation(stack, location);
            level.playSound(null, source.getBlockPos(), HbmSoundEvents.TECH_BLEEP.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("item.reinhardtshbm.transporter_linker.saved",
                    source.getBlockPos().getX(), source.getBlockPos().getY(), source.getBlockPos().getZ())
                    .withStyle(ChatFormatting.AQUA), false);
            return InteractionResult.CONSUME;
        }

        List<TransporterLinkerOpenPayload.Entry> entries = new ArrayList<>();
        for (TransporterRocketBlockEntity.TransporterLocation target : validLocations(level, stack)) {
            if (target.matches(level, source.getBlockPos())) continue;
            ServerLevel targetLevel = level.getServer().getLevel(target.dimension());
            if (targetLevel == null || !(targetLevel.getBlockEntity(target.pos()) instanceof TransporterRocketBlockEntity destination)) {
                continue;
            }
            boolean selected = source.isLinkedTo(target);
            // The old GUI hid destinations already linked to a different
            // transporter; it retained the current own selection so it could
            // be clicked to unlink.
            if (!selected && destination.linkedLocation() != null) continue;
            entries.add(new TransporterLinkerOpenPayload.Entry(
                    target.dimension().location().toString(), target.pos().getX(), target.pos().getY(), target.pos().getZ(),
                    destination.transporterName(), selected));
        }
        PacketDistributor.sendToPlayer(serverPlayer, new TransporterLinkerOpenPayload(
                source.getBlockPos().getX(), source.getBlockPos().getY(), source.getBlockPos().getZ(), entries));
        return InteractionResult.CONSUME;
    }

    public static boolean containsLocation(ItemStack stack, TransporterRocketBlockEntity.TransporterLocation wanted) {
        return storedLocations(stack).contains(wanted);
    }

    public static List<TransporterRocketBlockEntity.TransporterLocation> validLocations(ServerLevel sourceLevel, ItemStack stack) {
        List<TransporterRocketBlockEntity.TransporterLocation> valid = new ArrayList<>();
        for (TransporterRocketBlockEntity.TransporterLocation location : storedLocations(stack)) {
            ServerLevel level = sourceLevel.getServer().getLevel(location.dimension());
            if (level != null && level.getBlockEntity(location.pos()) instanceof TransporterRocketBlockEntity) {
                valid.add(location);
            }
        }
        return List.copyOf(valid);
    }

    private static void addLocation(ItemStack stack, TransporterRocketBlockEntity.TransporterLocation location) {
        Set<TransporterRocketBlockEntity.TransporterLocation> locations = new LinkedHashSet<>(storedLocations(stack));
        locations.add(location);
        CompoundTag root = tag(stack);
        ListTag serialized = new ListTag();
        for (TransporterRocketBlockEntity.TransporterLocation value : locations) {
            CompoundTag entry = new CompoundTag();
            entry.putString(DIMENSION, value.dimension().location().toString());
            entry.putLong(POSITION, value.pos().asLong());
            serialized.add(entry);
        }
        root.put(LOCATIONS, serialized);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }

    private static List<TransporterRocketBlockEntity.TransporterLocation> storedLocations(ItemStack stack) {
        CompoundTag root = tag(stack);
        List<TransporterRocketBlockEntity.TransporterLocation> locations = new ArrayList<>();
        for (Tag raw : root.getList(LOCATIONS, Tag.TAG_COMPOUND)) {
            if (!(raw instanceof CompoundTag entry)) continue;
            ResourceLocation id = ResourceLocation.tryParse(entry.getString(DIMENSION));
            if (id == null || !entry.contains(POSITION, Tag.TAG_LONG)) continue;
            locations.add(new TransporterRocketBlockEntity.TransporterLocation(
                    ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id),
                    BlockPos.of(entry.getLong(POSITION))));
        }
        return List.copyOf(locations);
    }

    private static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int count = storedLocations(stack).size();
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.transporter_linker.locations", count)
                .withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.transporter_linker.instructions")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}

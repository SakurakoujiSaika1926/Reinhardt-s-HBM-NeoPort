package com.reinhardt.hbm.item;

import com.reinhardt.hbm.blockentity.TeleporterMachineBlockEntity;
import com.reinhardt.hbm.network.TeleLinkCoordinateOpenPayload;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/** Exact 1.7.10 Telelinker workflow: bind a normal block, then apply it to a teleporter. */
public final class TeleLinkItem extends Item {
    private static final String TARGET_X = "x";
    private static final String TARGET_Y = "y";
    private static final String TARGET_Z = "z";
    private static final String TARGET_DIMENSION = "dim";

    public TeleLinkItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return useOnTarget(stack, context);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return useOnTarget(context.getItemInHand(), context);
    }

    /** Shift-right-click air to record an exit by coordinate without loading it. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            Target target = target(stack).orElseGet(() -> new Target(player.blockPosition(), level.dimension()));
            PacketDistributor.sendToPlayer(serverPlayer, new TeleLinkCoordinateOpenPayload(
                    target.pos().getX(), target.pos().getY(), target.pos().getZ(),
                    target.dimension().location().toString(), hand == InteractionHand.OFF_HAND));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Optional<Target> target = target(stack);
        if (target.isEmpty()) {
            tooltip.add(Component.translatable("item.reinhardtshbm.linker.no_target").withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(Component.literal("X: " + target.get().pos().getX()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("Y: " + target.get().pos().getY()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("Z: " + target.get().pos().getZ()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("D: " + target.get().dimension().location()).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.linker.coordinate_entry").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static InteractionResult useOnTarget(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockEntity target = level.getBlockEntity(pos);
        if (!level.isClientSide && target instanceof TeleporterMachineBlockEntity machine) {
            Optional<Target> targetData = target(stack);
            if (targetData.isEmpty()) {
                level.playSound(null, pos, HbmSoundEvents.TECH_BOOP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable("item.reinhardtshbm.linker.missing_target").withStyle(ChatFormatting.RED), false);
                return InteractionResult.FAIL;
            }
            machine.setTeleporterTarget(targetData.get().pos(), targetData.get().dimension());
            level.playSound(null, pos, HbmSoundEvents.TECH_BLEEP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("item.reinhardtshbm.linker.applied").withStyle(ChatFormatting.AQUA), false);
        } else if (!level.isClientSide) {
            setTarget(stack, pos, level.dimension());
            level.playSound(null, pos, HbmSoundEvents.TECH_BLEEP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("item.reinhardtshbm.linker.saved", pos.getX(), pos.getY(), pos.getZ()).withStyle(ChatFormatting.AQUA), false);
        }
        player.swing(context.getHand());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void setTarget(ItemStack stack, BlockPos pos, ResourceKey<Level> dimension) {
        CompoundTag tag = tag(stack);
        tag.putInt(TARGET_X, pos.getX());
        tag.putInt(TARGET_Y, pos.getY());
        tag.putInt(TARGET_Z, pos.getZ());
        tag.putString(TARGET_DIMENSION, dimension.location().toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static Optional<Target> target(ItemStack stack) {
        CompoundTag tag = tag(stack);
        if (!tag.contains(TARGET_Y)) {
            return Optional.empty();
        }
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString(TARGET_DIMENSION));
        if (dimension == null) {
            return Optional.empty();
        }
        return Optional.of(new Target(
                new BlockPos(tag.getInt(TARGET_X), tag.getInt(TARGET_Y), tag.getInt(TARGET_Z)),
                ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimension)
        ));
    }

    private static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public record Target(BlockPos pos, ResourceKey<Level> dimension) {
    }
}

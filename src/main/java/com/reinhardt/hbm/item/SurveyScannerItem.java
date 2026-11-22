package com.reinhardt.hbm.item;

import com.reinhardt.hbm.block.DepthOreBlock;
import com.reinhardt.hbm.blockentity.BedrockOreBlockEntity;
import com.reinhardt.hbm.network.SurveyMarkersPayload;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Spatial survey scan for oil, coltan, deep deposits, Australium and bedrock resources. */
public final class SurveyScannerItem extends Item {
    public SurveyScannerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            List<SurveyMarkersPayload.Marker> markers = scan(level, player);
            if (player instanceof ServerPlayer serverPlayer && !markers.isEmpty()) {
                PacketDistributor.sendToPlayer(serverPlayer, new SurveyMarkersPayload(markers));
            }
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static List<SurveyMarkersPayload.Marker> scan(Level level, Player player) {
        BlockPos base = player.blockPosition();
        List<SurveyMarkersPayload.Marker> markers = new ArrayList<>();
        boolean oil = false;
        boolean coltan = false;
        boolean bedrockOil = false;
        boolean schist = false;
        boolean depthRock = false;
        boolean australium = false;
        BedrockOreBlockEntity bedrockOre = null;

        int topY = Math.min(level.getMaxBuildHeight() - 1, base.getY() + 15);
        int bottomY = level.getMinBuildHeight();
        for (int offsetX = -5; offsetX <= 5; offsetX++) {
            for (int offsetZ = -5; offsetZ <= 5; offsetZ++) {
                int x = base.getX() + offsetX * 5;
                int z = base.getZ() + offsetZ * 5;
                for (int y = topY; y > bottomY; y -= 2) {
                    Block block = level.getBlockState(new BlockPos(x, y, z)).getBlock();
                    oil |= block == HbmBlocks.ORE_OIL.get();
                    coltan |= block == HbmBlocks.ORE_COLTAN.get();
                    bedrockOil |= block == HbmBlocks.ORE_BEDROCK_OIL.get();
                    schist |= block == HbmBlocks.STONE_GNEISS.get();
                    depthRock |= block instanceof DepthOreBlock || block == HbmBlocks.STONE_DEPTH_NETHER.get();
                    australium |= block == HbmBlocks.ORE_AUSTRALIUM.get();
                    if (block == HbmBlocks.ORE_BEDROCK_OIL.get()) {
                        markers.add(new SurveyMarkersPayload.Marker(new BlockPos(x, y, z), 0x000000, "Bedrock Oil"));
                        break;
                    }
                }
            }
        }

        // The 1.7.10 scanner checked the five-by-five area around the
        // current chunk center, independently of the player's exact position.
        int chunkCenterX = ((base.getX() >> 4) << 4) + 8;
        int chunkCenterZ = ((base.getZ() >> 4) << 4) + 8;
        for (int offsetX = -2; offsetX <= 2; offsetX++) {
            for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
                BlockPos orePos = new BlockPos(chunkCenterX + offsetX, bottomY, chunkCenterZ + offsetZ);
                if (level.getBlockEntity(orePos) instanceof BedrockOreBlockEntity ore) {
                    bedrockOre = ore;
                    markers.add(new SurveyMarkersPayload.Marker(orePos, 0xFF0000, "Bedrock Ore"));
                }
            }
        }

        if (oil) inform(player, "message.reinhardtshbm.survey_scanner.oil", ChatFormatting.BLACK);
        if (bedrockOil) inform(player, "message.reinhardtshbm.survey_scanner.bedrock_oil", ChatFormatting.BLACK);
        if (coltan) inform(player, "message.reinhardtshbm.survey_scanner.coltan", ChatFormatting.GOLD);
        if (schist) inform(player, "message.reinhardtshbm.survey_scanner.schist", ChatFormatting.DARK_AQUA);
        if (depthRock) inform(player, "message.reinhardtshbm.survey_scanner.depth_rock", ChatFormatting.GRAY);
        if (australium) inform(player, "message.reinhardtshbm.survey_scanner.australium", ChatFormatting.YELLOW);
        if (bedrockOre != null) {
            player.displayClientMessage(Component.translatable("message.reinhardtshbm.survey_scanner.bedrock_ore", bedrockOre.resource().getHoverName())
                    .withStyle(ChatFormatting.RED), false);
        }
        return markers;
    }

    private static void inform(Player player, String key, ChatFormatting color) {
        player.displayClientMessage(Component.translatable(key).withStyle(color), false);
    }
}

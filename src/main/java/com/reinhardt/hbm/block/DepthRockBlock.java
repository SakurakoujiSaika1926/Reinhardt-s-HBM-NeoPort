package com.reinhardt.hbm.block;

import com.reinhardt.hbm.item.HbmPickaxeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Literal modern equivalent of the old {@code BlockDepth}.  It is unbreakable
 * to ordinary tools, while the four old {@code setDepthRockBreaker} pickaxes
 * take exactly fifty progress ticks per block.
 */
public class DepthRockBlock extends Block {
    public DepthRockBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return isDepthRockBreaker(player.getMainHandItem()) ? 1.0F / 50.0F : 0.0F;
    }

    public static boolean isDepthRockBreaker(ItemStack stack) {
        if (!(stack.getItem() instanceof HbmPickaxeItem pickaxe)) {
            return false;
        }
        return switch (pickaxe.hbmTier()) {
            case BISMUTH, VOLCANIC, CHLOROPHYTE, MESE -> true;
            default -> false;
        };
    }
}

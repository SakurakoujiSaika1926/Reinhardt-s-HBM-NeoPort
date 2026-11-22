package com.reinhardt.hbm.item;

import com.reinhardt.hbm.entity.LegacyQuackosEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Peas despawn nearby duck entities, matching ItemPeas. */
public final class LegacyPeasItem extends Item {
    public LegacyPeasItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            // ItemPeas expanded the player's bounding box by 50 blocks on
            // each axis, then called EntityQuackos#despawn on every match.
            for (LegacyQuackosEntity quackos : level.getEntitiesOfClass(
                    LegacyQuackosEntity.class, player.getBoundingBox().inflate(50.0D))) {
                quackos.despawnByPeas();
            }
            if (!player.isCreative()) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}

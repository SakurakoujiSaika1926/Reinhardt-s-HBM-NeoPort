package com.reinhardt.hbm.item;

import com.reinhardt.hbm.registry.HbmMobEffects;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Space-fork's always-edible ItemPill variant, including its vomit and sprint effects. */
public final class LegacyAnimanItem extends Item {
    public LegacyAnimanItem(Properties properties) {
        super(properties.food(new net.minecraft.world.food.FoodProperties.Builder()
                .nutrition(0).saturationModifier(0.0F).alwaysEdible().build()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.hasEffect(HbmMobEffects.POTION_SICKNESS)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
        ItemStack result = super.finishUsingItem(stack, level, living);
        if (living instanceof Player player && !level.isClientSide) {
            player.addEffect(new MobEffectInstance(HbmMobEffects.POTION_SICKNESS, 5 * 20));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 10 * 20));
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 60, 19));

            ServerLevel serverLevel = (ServerLevel) level;
            var look = player.getLookAngle();
            double y = player.getY() + player.getEyeHeight() - 0.5D;
            serverLevel.sendParticles(HbmParticleTypes.VOMIT.get(), player.getX(), y, player.getZ(), 25,
                    look.x * 0.2D, look.y * 0.2D, look.z * 0.2D, 1.0D);
            level.playSound(null, player.blockPosition(), HbmSoundEvents.PLAYER_OIL.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.playSound(null, player.blockPosition(), HbmSoundEvents.VOMIT.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
        return result;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 10;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.reinhardtshbm.animan.desc"));
    }
}

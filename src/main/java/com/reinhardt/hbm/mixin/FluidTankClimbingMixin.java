package com.reinhardt.hbm.mixin;

import com.reinhardt.hbm.util.FluidTankClimbing;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class FluidTankClimbingMixin {
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void reinhardtshbm$climbStandardFluidTank(CallbackInfoReturnable<Boolean> callback) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity instanceof Player && FluidTankClimbing.isOnLadderArea(entity)) {
            callback.setReturnValue(true);
        }
    }
}

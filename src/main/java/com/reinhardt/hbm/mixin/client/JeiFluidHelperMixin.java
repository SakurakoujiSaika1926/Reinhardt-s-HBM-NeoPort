package com.reinhardt.hbm.mixin.client;

import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.util.HbmFluidTooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI's native fluid ingredient type only exposes a fluid name and, in
 * advanced mode, its registry id. HBM's fuels and hazardous fluids carry
 * meaningful traits, so expose the same canonical information used by HBM
 * containers for every HBM FluidStack shown by JEI.
 */
@Pseudo
@Mixin(targets = "mezz.jei.neoforge.platform.FluidHelper", remap = false)
public abstract class JeiFluidHelperMixin {
    @Inject(
            method = "getTooltip(Ljava/util/List;Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/world/item/TooltipFlag;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private void reinhardtshbm$appendHbmFluidTraits(
            List<Component> tooltip,
            FluidStack stack,
            TooltipFlag flag,
            CallbackInfo callback
    ) {
        if (stack.isEmpty()) {
            return;
        }
        HbmFluids.fromNeoFluid(stack.getFluid()).ifPresent(fluid -> {
            List<Component> traits = new ArrayList<>();
            HbmFluidTooltip.appendTraitInfo(traits, fluid, flag.isAdvanced());
            if (!traits.isEmpty()) {
                // Keep the registry id (when advanced tooltips are enabled)
                // beneath the gameplay properties, matching filled containers.
                tooltip.addAll(Math.min(1, tooltip.size()), traits);
            }
        });
    }
}

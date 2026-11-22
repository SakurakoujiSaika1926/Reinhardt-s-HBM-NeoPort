package com.reinhardt.hbm.client;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Client equivalent of the 1.7.10 WorldProviderCelestial fog calculation.
 *
 * <p>This deliberately runs before impact and pollution overlays: those
 * systems were applied after the provider returned its celestial fog colour
 * in the legacy render path.</p>
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class CelestialDimensionClientEffects {
    private CelestialDimensionClientEffects() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tintFog(ViewportEvent.ComputeFogColor event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        CelestialDimensionEnvironment.forLevel(level).ifPresent(environment -> {
            float partialTick = (float) event.getPartialTick();
            FogColor color = legacyFogColor(environment.atmosphere(), level.getTimeOfDay(partialTick), event.getCamera().getPosition().y);
            event.setRed(color.red);
            event.setGreen(color.green);
            event.setBlue(color.blue);
        });
    }

    private static FogColor legacyFogColor(CelestialDimensionEnvironment.Atmosphere atmosphere,
                                           float solarAngle, double cameraY) {
        // WorldProviderCelestial returns pure black before doing any of its
        // day/night, height or fallout math when the body has no atmosphere.
        if (atmosphere.isVacuum()) {
            return FogColor.BLACK;
        }

        float sun = Mth.clamp(Mth.cos(solarAngle * Mth.TWO_PI) * 2.0F + 0.5F, 0.0F, 1.0F);
        // GeneralConfig.enableHardcoreDarkness defaults to false in the old branch.
        float sunRed = sun * 0.94F;
        float sunGreen = sun * 0.94F;
        float sunBlue = sun * 0.91F;
        float totalPressure = atmosphere.pressure();

        float red = 0.0F;
        float green = 0.0F;
        float blue = 0.0F;
        for (CelestialDimensionEnvironment.Gas gas : atmosphere.gases()) {
            CelestialDimensionEnvironment.GasColor gasColor = gas.color();
            float multiplier = gasColor.specialLegacyBranch() ? 1.0F : 1.4F;
            float portion = gas.pressure() / totalPressure;
            red += gasColor.red() * sunRed * multiplier * portion;
            green += gasColor.green() * sunGreen * multiplier * portion;
            blue += gasColor.blue() * sunBlue * multiplier * portion;
        }

        // The old provider adds its normal-mode night floor before applying
        // thin-atmosphere opacity.  Do not fold this into the gas blend: the
        // order is observable on Duna and Thatmo.
        float nightDensity = Mth.clamp(totalPressure, 0.0F, 1.0F);
        red += 0.06F * nightDensity;
        green += 0.06F * nightDensity;
        blue += 0.09F * nightDensity;

        float pressureFactor = Mth.clamp(totalPressure * 10.0F, 0.0F, 1.0F);
        red *= pressureFactor;
        green *= pressureFactor;
        blue *= pressureFactor;

        if (cameraY > 600.0D) {
            float curvature = Mth.clamp((1000.0F - (float) cameraY) / 400.0F, 0.0F, 1.0F);
            red *= curvature;
            green *= curvature;
            blue *= curvature;
        }

        return new FogColor(red, green, blue);
    }

    private record FogColor(float red, float green, float blue) {
        private static final FogColor BLACK = new FogColor(0.0F, 0.0F, 0.0F);
    }
}

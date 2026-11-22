package com.reinhardt.hbm.client;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

/**
 * Dimension-type counterpart of the old celestial WorldProvider.  Every
 * space-travel dimension used a celestial sky renderer; in particular, Eve
 * and Moho were not Nether cave dimensions and Orbit was not an End island.
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CelestialDimensionSpecialEffects {
    private CelestialDimensionSpecialEffects() {
    }

    @SubscribeEvent
    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        for (CelestialDimensionEnvironment environment : CelestialDimensionEnvironment.values()) {
            event.register(environment.dimension(), new CelestialEffects(environment));
        }
    }

    private static final class CelestialEffects extends DimensionSpecialEffects {
        private final CelestialDimensionEnvironment environment;

        private CelestialEffects(CelestialDimensionEnvironment environment) {
            super(cloudHeight(environment.atmosphere()),
                    environment != CelestialDimensionEnvironment.ORBIT,
                    SkyType.NORMAL,
                    false,
                    false);
            this.environment = environment;
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 baseColor, float brightness) {
            // ComputeFogColor supplies WorldProviderCelestial's exact
            // pressure-weighted colour afterwards.  Keeping this base
            // neutral prevents the former Nether/End effect from tinting it.
            return baseColor;
        }

        @Override
        public boolean isFoggyAt(int x, int z) {
            // The legacy provider's fog-density hook only added distance fog
            // above 2 bar; no current body crosses that threshold except Eve,
            // whose colour handling is performed by the viewport event.
            return false;
        }

        @Override
        public float[] getSunriseColor(float solarAngle, float partialTick) {
            CelestialDimensionEnvironment.Atmosphere atmosphere = this.environment.atmosphere();
            if (atmosphere.isVacuum() || atmosphere.pressure() < 0.05F) {
                return null;
            }

            float[] colors = super.getSunriseColor(solarAngle, partialTick);
            if (colors == null) {
                return null;
            }

            if (hasGas(atmosphere, CelestialDimensionEnvironment.GasColor.DUNA_OR_CARBON_DIOXIDE)) {
                // WorldProviderCelestial: CO2-rich worlds have inverted blue sunsets.
                float red = colors[0];
                colors[0] = colors[2];
                colors[2] = red;
            } else if (hasGas(atmosphere, CelestialDimensionEnvironment.GasColor.EVE_AIR)) {
                // Literal Eve branch from WorldProviderCelestial#calcSunriseSunsetColors.
                float f2 = 0.4F;
                float f3 = (float) Math.cos(solarAngle * Math.PI * 2.0D);
                if (f3 >= -f2 && f3 <= f2) {
                    float f5 = f3 / f2 * 0.5F + 0.5F;
                    float f6 = 1.0F - (1.0F - (float) Math.sin(f5 * Math.PI)) * 0.99F;
                    f6 *= f6;
                    colors[0] = f5 * 0.01F;
                    colors[1] = f5 * f5 * 0.9F + 0.3F;
                    colors[2] = f5 * f5;
                    colors[3] = f6;
                }
            } else if (hasGas(atmosphere, CelestialDimensionEnvironment.GasColor.TEKTO_AIR)) {
                float green = colors[1];
                colors[1] = colors[2];
                colors[2] = green;
            }
            return colors;
        }

        private static boolean hasGas(CelestialDimensionEnvironment.Atmosphere atmosphere,
                                      CelestialDimensionEnvironment.GasColor expected) {
            for (CelestialDimensionEnvironment.Gas gas : atmosphere.gases()) {
                if (gas.color() == expected) {
                    return true;
                }
            }
            return false;
        }

        private static float cloudHeight(CelestialDimensionEnvironment.Atmosphere atmosphere) {
            // The old provider returned -99999 for pressure below 0.5 bar.
            return atmosphere.pressure() >= 0.5F ? 192.0F : -99_999.0F;
        }
    }
}

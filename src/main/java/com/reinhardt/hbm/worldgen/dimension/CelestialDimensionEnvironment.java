package com.reinhardt.hbm.worldgen.dimension;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable environmental data from the 1.7.10 space-travel branch's
 * {@code SolarSystem}.  Keeping it separate from terrain profiles is
 * deliberate: Orbit has no terrain, but it still has the same vacuum rules
 * as Mun, and the orbital-station port needs the body data as well.
 */
public enum CelestialDimensionEnvironment {
    MUN("mun", Atmosphere.VACUUM),
    MINMUS("minmus", Atmosphere.VACUUM),
    DUNA("duna", Atmosphere.DUNA),
    IKE("ike", Atmosphere.VACUUM),
    MOHO("moho", Atmosphere.VACUUM),
    DRES("dres", Atmosphere.VACUUM),
    EVE("eve", Atmosphere.EVE),
    LAYTHE("laythe", Atmosphere.LAYTHE),
    TEKTO("tekto", Atmosphere.TEKTO),
    THATMO("thatmo", Atmosphere.THATMO),
    ORBIT("orbit", Atmosphere.VACUUM);

    private static final Map<ResourceLocation, CelestialDimensionEnvironment> BY_DIMENSION = buildIndex();

    private final ResourceLocation dimension;
    private final LegacySolarSystem.BodyProfile body;
    private final Atmosphere atmosphere;

    CelestialDimensionEnvironment(String dimension, Atmosphere atmosphere) {
        this.dimension = ResourceLocation.fromNamespaceAndPath("reinhardtshbm", dimension);
        this.body = "orbit".equals(dimension)
                ? LegacySolarSystem.require("kerbin")
                : LegacySolarSystem.require(dimension);
        this.atmosphere = atmosphere;
    }

    public ResourceLocation dimension() {
        return this.dimension;
    }

    /** Exact old {@code CelestialBody#getRotationalPeriod()} result in game ticks. */
    public double rotationalPeriod() {
        return this.body.rotationalPeriodTicks();
    }

    public LegacySolarSystem.BodyProfile body() {
        return this.body;
    }

    /** Exact pressure-weighted atmospheric composition used by WorldProviderCelestial. */
    public Atmosphere atmosphere() {
        return this.atmosphere;
    }

    public static Optional<CelestialDimensionEnvironment> forLevel(Level level) {
        return Optional.ofNullable(BY_DIMENSION.get(level.dimension().location()));
    }

    public static Optional<CelestialDimensionEnvironment> forDimension(ResourceLocation dimension) {
        return Optional.ofNullable(BY_DIMENSION.get(dimension));
    }

    private static Map<ResourceLocation, CelestialDimensionEnvironment> buildIndex() {
        Map<ResourceLocation, CelestialDimensionEnvironment> result = new HashMap<>();
        for (CelestialDimensionEnvironment environment : values()) {
            result.put(environment.dimension, environment);
        }
        return Map.copyOf(result);
    }

    public enum Atmosphere {
        /** No CBT_Atmosphere trait in the old provider. */
        VACUUM(),
        DUNA(new Gas(GasColor.DUNA_OR_CARBON_DIOXIDE, 0.10F)),
        EVE(new Gas(GasColor.EVE_AIR, 5.0F)),
        LAYTHE(new Gas(GasColor.EARTH_AIR, 0.45F), new Gas(GasColor.XENON, 0.15F)),
        TEKTO(new Gas(GasColor.TEKTO_AIR, 1.5F)),
        THATMO(new Gas(GasColor.NITROGEN, 0.005F));

        private final Gas[] gases;
        private final float pressure;

        Atmosphere(Gas... gases) {
            this.gases = gases;
            float sum = 0.0F;
            for (Gas gas : gases) {
                sum += gas.pressure;
            }
            this.pressure = sum;
        }

        public boolean isVacuum() {
            return this.gases.length == 0;
        }

        public Gas[] gases() {
            return this.gases.clone();
        }

        public float pressure() {
            return this.pressure;
        }
    }

    public record Gas(GasColor color, float pressure) {
    }

    /**
     * WorldProviderCelestial#getFogColor's colour branches.  The RGB values
     * are the original fluid colours for its generic branch.
     */
    public enum GasColor {
        EVE_AIR("eveair", 53.0F / 255.0F, 32.0F / 255.0F, 74.0F / 255.0F, true),
        DUNA_OR_CARBON_DIOXIDE("dunaair", 212.0F / 255.0F, 112.0F / 255.0F, 78.0F / 255.0F, true),
        EARTH_AIR("earthair", 0.7529412F, 0.84705883F, 1.0F, true),
        NITROGEN("nitrogen", 0.7529412F, 0.84705883F, 1.0F, true),
        XENON("xenon", 0xBA / 255.0F, 0x45 / 255.0F, 0xE8 / 255.0F, false),
        TEKTO_AIR("tektoair", 0x24 / 255.0F, 0x5F / 255.0F, 0x46 / 255.0F, false);

        private final String fluidName;
        private final float red;
        private final float green;
        private final float blue;
        private final boolean specialLegacyBranch;

        GasColor(String fluidName, float red, float green, float blue, boolean specialLegacyBranch) {
            this.fluidName = fluidName;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.specialLegacyBranch = specialLegacyBranch;
        }

        public float red() {
            return this.red;
        }

        public String fluidName() {
            return this.fluidName;
        }

        public float green() {
            return this.green;
        }

        public float blue() {
            return this.blue;
        }

        /** Generic fluids received a 1.4 multiplier in the old fog provider. */
        public boolean specialLegacyBranch() {
            return this.specialLegacyBranch;
        }
    }
}

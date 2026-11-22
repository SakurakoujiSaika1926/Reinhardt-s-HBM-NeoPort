package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable transcription of {@code SolarSystem.init()} from the 1.7.10
 * space-travel branch.
 *
 * <p>This deliberately contains bodies without a landable dimension too.
 * They are parents in the legacy orbital tree and are therefore required for
 * the sky renderer, local solar day calculation and transfer calculations.
 * Keeping a separate, reduced list for the playable dimensions caused those
 * systems to disagree in earlier ports.</p>
 */
public final class LegacySolarSystem {
    public static final float GRAVITATIONAL_CONSTANT = 6.6743015e-11F;
    public static final float STANDARD_GRAVITY = 1.6F;
    public static final double DAY_FACTOR = 1_200.0D / 21_600.0D;

    private static final Map<String, BodyProfile> BODIES = buildBodies();
    private static final Map<ResourceLocation, BodyProfile> DIMENSION_BODIES = buildDimensionIndex();

    private LegacySolarSystem() {
    }

    public static Optional<BodyProfile> byName(String name) {
        return Optional.ofNullable(BODIES.get(name));
    }

    public static BodyProfile require(String name) {
        BodyProfile profile = BODIES.get(name);
        if (profile == null) {
            throw new IllegalArgumentException("Unknown legacy celestial body: " + name);
        }
        return profile;
    }

    public static Optional<BodyProfile> forLevel(Level level) {
        return Optional.ofNullable(DIMENSION_BODIES.get(level.dimension().location()));
    }

    public static Optional<BodyProfile> forDimension(ResourceLocation dimension) {
        return Optional.ofNullable(DIMENSION_BODIES.get(dimension));
    }

    public static Map<String, BodyProfile> bodies() {
        return BODIES;
    }

    /**
     * Literal server-side counterpart of 1.7.10
     * {@code SolarSystem#calculateDistanceBetweenTwoBodies}.  The orbital
     * station controller deliberately uses the changing, instantaneous body
     * positions instead of a made-up fixed interplanetary distance: that
     * value is part of the old transfer-time calculation.
     */
    public static double distanceBetween(OrbitalStationSavedData.CelestialBodyId from,
                                         OrbitalStationSavedData.CelestialBodyId to,
                                         long gameTime) {
        BodyProfile fromBody = profileForStationBody(from);
        BodyProfile toBody = profileForStationBody(to);
        if (fromBody == toBody) return 0.0D;

        Map<String, OrbitPosition> positions = new LinkedHashMap<>();
        calculatePositionsRecursive(positions, null, require("kerbol"), CelestialTime.scale(gameTime));
        OrbitPosition fromPosition = positions.get(fromBody.name());
        OrbitPosition toPosition = positions.get(toBody.name());
        if (fromPosition == null || toPosition == null) {
            throw new IllegalStateException("Could not resolve old orbital positions for "
                    + fromBody.name() + " and " + toBody.name());
        }
        return fromPosition.distanceTo(toPosition);
    }

    private static BodyProfile profileForStationBody(OrbitalStationSavedData.CelestialBodyId body) {
        // ORBIT is a navigation token, never a physical destination accepted
        // by the station computer.  Keeping the old fallback nevertheless
        // makes malformed historic drive data deterministic.
        return require(body == OrbitalStationSavedData.CelestialBodyId.ORBIT
                ? "kerbin" : body.serializedName());
    }

    /** Exact recursion/coordinate math from old SolarSystem#calculatePositionsRecursive. */
    private static void calculatePositionsRecursive(Map<String, OrbitPosition> positions,
                                                    OrbitPosition parentPosition,
                                                    BodyProfile body,
                                                    double ticks) {
        OrbitPosition rootPosition = parentPosition == null ? OrbitPosition.ZERO : parentPosition;
        for (BodyProfile satellite : BODIES.values()) {
            if (!body.name().equals(satellite.parentName())) continue;
            OrbitPosition position = calculatePositionFromTime(satellite, ticks).add(rootPosition);
            positions.put(satellite.name(), position);
            calculatePositionsRecursive(positions, position, satellite, ticks);
        }
    }

    private static OrbitPosition calculatePositionFromTime(BodyProfile body, double ticks) {
        double semiMajorAxisMetres = body.semiMajorAxisKm() * 1_000.0D;
        BodyProfile parent = require(body.parentName());
        double orbitalPeriodSeconds = 2.0D * Math.PI * Math.sqrt(
                (semiMajorAxisMetres * semiMajorAxisMetres * semiMajorAxisMetres)
                        / (GRAVITATIONAL_CONSTANT * parent.massKg()));
        double orbitalPeriodDays = orbitalPeriodSeconds / 21_600.0D;
        double yearTicks = orbitalPeriodDays * 24_000.0D;
        double meanAnomaly = 2.0D * Math.PI * (ticks / yearTicks);
        return calculatePosition(body, meanAnomaly);
    }

    /** Exact four-pass eccentric-anomaly approximation and rotation order. */
    private static OrbitPosition calculatePosition(BodyProfile body, double meanAnomaly) {
        return calculatePosition(body, meanAnomaly, body.semiMajorAxisKm());
    }

    /**
     * The original orrery uses the real anomaly of each body, but substitutes
     * a deliberately compressed semi-major axis for display.  Keeping this
     * overload separate means transfer calculations retain their physical
     * axis while the visualiser retains its old layout.
     */
    private static OrbitPosition calculatePosition(BodyProfile body, double meanAnomaly, double semiMajorAxis) {
        double eccentricAnomaly = meanAnomaly;
        for (int iteration = 0; iteration < 4; iteration++) {
            eccentricAnomaly = meanAnomaly + body.eccentricity() * Math.sin(eccentricAnomaly);
        }

        double x = semiMajorAxis * (Math.cos(eccentricAnomaly) - body.eccentricity());
        double y = semiMajorAxis * Math.sqrt(1.0D - body.eccentricity() * body.eccentricity())
                * Math.sin(eccentricAnomaly);
        double z = 0.0D;

        double periapsis = Math.toRadians(body.argumentPeriapsisDegrees());
        double previousX = x;
        x = Math.cos(periapsis) * previousX - Math.sin(periapsis) * y;
        y = Math.sin(periapsis) * previousX + Math.cos(periapsis) * y;

        double inclination = Math.toRadians(body.inclinationDegrees());
        z = Math.sin(inclination) * y;
        y = Math.cos(inclination) * y;

        double ascendingNode = Math.toRadians(body.ascendingNodeDegrees());
        previousX = x;
        x = Math.cos(ascendingNode) * previousX - Math.sin(ascendingNode) * y;
        y = Math.sin(ascendingNode) * previousX + Math.cos(ascendingNode) * y;
        return new OrbitPosition(x, y, z);
    }

    /** Exact {@code SolarSystem#calculatePositionsOrrery} output. */
    public static java.util.List<OrreryMetric> orreryMetrics(long gameTime, float partialTick) {
        java.util.List<OrreryMetric> metrics = new java.util.ArrayList<>();
        calculateOrreryMetrics(metrics, null, require("kerbol"),
                CelestialTime.scale((double) gameTime + partialTick));
        return java.util.List.copyOf(metrics);
    }

    private static void calculateOrreryMetrics(java.util.List<OrreryMetric> metrics,
                                               OrreryMetric parentMetric, BodyProfile body, double ticks) {
        OrbitPosition parent = parentMetric == null
                ? OrbitPosition.ZERO
                : new OrbitPosition(parentMetric.x(), parentMetric.y(), parentMetric.z());
        double distance = Math.min(body.radiusKm(), 20_000.0D) * 1.42D;
        for (BodyProfile satellite : satellitesOf(body)) {
            double extraDistance = clamp(satellite.radiusKm(), 2_000.0D, 20_000.0D)
                    * ((1.0D + satellite.eccentricity()) * 2.0D) * 1.42D;
            for (BodyProfile inner : satellitesOf(satellite)) {
                extraDistance += clamp(inner.radiusKm(), 2_000.0D, 20_000.0D)
                        * ((1.0D + inner.eccentricity()) * 2.0D) * 2.0D;
            }
            distance += extraDistance;
            OrbitPosition position = calculatePositionFromTime(satellite, ticks, distance).add(parent);
            java.util.List<OrreryVector> path = new java.util.ArrayList<>(32);
            for (int index = 0; index < 32; index++) {
                OrbitPosition point = calculatePositionFromAngle(satellite, index / 32.0D * 360.0D, distance).add(parent);
                path.add(new OrreryVector(point.x(), point.y(), point.z()));
            }
            OrreryMetric metric = new OrreryMetric(satellite, position.x(), position.y(), position.z(), path);
            metrics.add(metric);
            distance += extraDistance;
            calculateOrreryMetrics(metrics, metric, satellite, ticks);
        }
    }

    private static java.util.List<BodyProfile> satellitesOf(BodyProfile parent) {
        return BODIES.values().stream()
                .filter(body -> parent.name().equals(body.parentName()))
                .toList();
    }

    private static OrbitPosition calculatePositionFromTime(BodyProfile body, double ticks, double semiMajorAxis) {
        double yearTicks = orbitalYearTicks(body);
        return calculatePosition(body, 2.0D * Math.PI * (ticks / yearTicks), semiMajorAxis);
    }

    private static OrbitPosition calculatePositionFromAngle(BodyProfile body, double angleDegrees, double semiMajorAxis) {
        return calculatePosition(body, Math.toRadians(angleDegrees), semiMajorAxis);
    }

    private static double orbitalYearTicks(BodyProfile body) {
        double semiMajorAxisMetres = body.semiMajorAxisKm() * 1_000.0D;
        BodyProfile parent = require(body.parentName());
        double orbitalPeriodSeconds = 2.0D * Math.PI * Math.sqrt(
                (semiMajorAxisMetres * semiMajorAxisMetres * semiMajorAxisMetres)
                        / (GRAVITATIONAL_CONSTANT * parent.massKg()));
        return orbitalPeriodSeconds / 21_600.0D * 24_000.0D;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    /** Coordinates and 32-segment orbital path used by the old orrery renderer. */
    public record OrreryMetric(BodyProfile body, double x, double y, double z,
                               java.util.List<OrreryVector> orbitalPath) {
        public OrreryMetric {
            orbitalPath = java.util.List.copyOf(orbitalPath);
        }
    }

    public record OrreryVector(double x, double y, double z) {
    }

    private record OrbitPosition(double x, double y, double z) {
        private static final OrbitPosition ZERO = new OrbitPosition(0.0D, 0.0D, 0.0D);

        private OrbitPosition add(OrbitPosition other) {
            return new OrbitPosition(x + other.x, y + other.y, z + other.z);
        }

        private double distanceTo(OrbitPosition other) {
            double deltaX = x - other.x;
            double deltaY = y - other.y;
            double deltaZ = z - other.z;
            return Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        }
    }

    private static Map<ResourceLocation, BodyProfile> buildDimensionIndex() {
        Map<ResourceLocation, BodyProfile> bodies = new LinkedHashMap<>();
        bodies.put(Level.OVERWORLD.location(), require("kerbin"));
        for (BodyProfile profile : BODIES.values()) {
            if (profile.dimension() != null) {
                bodies.put(profile.dimension(), profile);
            }
        }
        // SolarSystem#init builds this in authored orbital order.  The
        // orrery walks that order recursively, so do not discard it through
        // Map.copyOf (whose iteration order is intentionally unspecified).
        return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(bodies));
    }

    private static Map<String, BodyProfile> buildBodies() {
        Map<String, BodyProfile> bodies = new LinkedHashMap<>();

        // name, parent, mass kg, radius km, semi-major axis km, eccentricity,
        // argument of periapsis, inclination, ascending node, rotational
        // period seconds, RGB.  Every literal below is copied from old
        // SolarSystem#init; degrees are intentionally retained as authored.
        add(bodies, body("kerbol", null, 1.757e28F, 261_600F, 0F, 0F, 0F, 0F, 0F, 432_000, rgb(1.0F, 0.8667F, 0.0F)));

        add(bodies, body("moho", "kerbol", 2.526e21F, 250F, 5_263_138F, 0.2F, 15F, 7F, 70F, 210_000, rgb(0.4863F, 0.4F, 0.3456F))
                .landable("moho").axialTilt(30F));
        add(bodies, body("eve", "kerbol", 1.224e23F, 700F, 9_832_684F, 0.01F, 0F, 2.1F, 15F, 80_500, rgb(0.408F, 0.298F, 0.553F))
                .landable("eve"));
        add(bodies, body("gilly", "eve", 1.242e17F, 13F, 31_500F, 0.55F, 10F, 12F, 80F, 28_255, rgb(0.612F, 0.494F, 0.439F)));

        add(bodies, body("kerbin", "kerbol", 5.292e22F, 600F, 13_599_840F, 0F, 0F, 0F, 0F, 21_549, rgb(0.608F, 0.914F, 1.0F)));
        add(bodies, body("mun", "kerbin", 9.76e20F, 200F, 12_000F, 0.054F, 0F, 5.15F, 17F, 138_984, rgb(0.51F, 0.51F, 0.51F))
                .landable("mun").tidallyLockedTo("kerbin"));
        add(bodies, body("minmus", "kerbin", 2.646e19F, 60F, 47_000F, 0F, 38F, 6F, 78F, 40_400, rgb(0.6F, 0.882F, 0.764F))
                .landable("minmus"));

        add(bodies, body("duna", "kerbol", 4.515e21F, 320F, 20_726_155F, 0.05F, 0F, 0.06F, 135.5F, 65_518, rgb(0.6471F, 0.2824F, 0.1608F))
                .landable("duna").tidallyLockedTo("ike"));
        add(bodies, body("ike", "duna", 2.782e20F, 130F, 3_200F, 0.03F, 0F, 0.2F, 0F, 65_518, rgb(0.533F, 0.502F, 0.526F))
                .landable("ike").tidallyLockedTo("duna"));
        add(bodies, body("dres", "kerbol", 3.219e20F, 138F, 40_839_348F, 0.145F, 90F, 5F, 280F, 34_800, rgb(0.318F, 0.306F, 0.318F))
                .landable("dres").rings(10F, 3F, rgb(0.4F, 0.4F, 0.4F)));

        add(bodies, body("jool", "kerbol", 4.233e24F, 6_000F, 68_773_560F, 0.05F, 0F, 1.304F, 52F, 36_000, rgb(0.4588F, 0.6784F, 0.3059F)));
        add(bodies, body("laythe", "jool", 2.94e22F, 500F, 27_184F, 0.0288F, 0F, 0.348F, 0F, 52_981, rgb(0.388F, 0.384F, 0.851F))
                .landable("laythe").tidallyLockedTo("jool"));
        add(bodies, body("vall", "jool", 3.109e21F, 300F, 43_152F, 0.111F, 342.9F, 7.48F, 128F, 105_962, rgb(0.773F, 0.843F, 0.855F)));
        add(bodies, body("tylo", "jool", 4.233e22F, 600F, 68_500F, 0.002F, 0F, 0.3F, 0F, 211_926, rgb(0.875F, 0.863F, 0.851F)));
        add(bodies, body("bop", "jool", 3.726e19F, 65F, 128_500F, 0.235F, 25F, 15F, 10F, 544_507, rgb(0.329F, 0.302F, 0.263F)));
        add(bodies, body("pol", "jool", 1.081e19F, 44F, 179_890F, 0.171F, 15F, 4.25F, 2F, 901_902, rgb(0.541F, 0.478F, 0.373F)));

        add(bodies, body("sarnus", "kerbol", 1.223e24F, 5_300F, 125_798_522F, 0.0534F, 0F, 2.02F, 184F, 28_500, rgb(1F, 0.6862F, 0.5882F))
                .rings(10F, 3F, rgb(0.6F, 0.4F, 0.3F)));
        add(bodies, body("hale", "sarnus", 1.2166e16F, 6F, 10_488F, 0F, 0F, 1F, 55F, 23_555, rgb(0.306F, 0.259F, 0.235F)));
        add(bodies, body("ovok", "sarnus", 4.233e17F, 26F, 12_169F, 0.01F, 0F, 1.5F, 55F, 29_440, rgb(0.361F, 0.361F, 0.361F)));
        add(bodies, body("eeloo", "sarnus", 1.115e21F, 210F, 19_106F, 0.0034F, 0F, 2.3F, 55F, 57_915, rgb(0.62F, 0.647F, 0.655F)));
        add(bodies, body("slate", "sarnus", 2.965e22F, 540F, 42_593F, 0.04F, 0F, 2.3F, 55F, 192_771, rgb(0.81F, 0.62F, 0.483F)));
        add(bodies, body("tekto", "sarnus", 2.883e21F, 480F, 67_355F, 0.028F, 0F, 9.4F, 55F, 57_915, rgb(0.357F, 0.47F, 0.313F))
                .landable("tekto").axialTilt(25F));

        add(bodies, body("urlum", "kerbol", 1.7896e23F, 2_177F, 254_317_012F, 0.045F, 0F, 0.64F, 61F, 41_000, rgb(0.67F, 0.86F, 0.922F))
                .rings(6F, 3F, rgb(0.6F, 0.8F, 0.9F)));
        add(bodies, body("polta", "urlum", 1.3512e21F, 220F, 11_728F, 0.002F, 0.60F, 2.45F, 40F, 73_017, rgb(0.31F, 0.377F, 0.33F)));
        add(bodies, body("priax", "urlum", 5.0691e19F, 74F, 11_728F, 0.002F, 0F, 15.5F, 40F, 73_017, rgb(0.251F, 0.24F, 0.212F)));
        add(bodies, body("wal", "urlum", 7.4427e21F, 370F, 67_553F, 0.023F, 0F, 1.9F, 40F, 1_009_410, rgb(0.502F, 0.42F, 0.224F)));
        add(bodies, body("tal", "wal", 3.2e18F, 22F, 3_109F, 0F, 0F, 1.9F, 40F, 48_874, rgb(0.596F, 0.51F, 0.416F)));

        add(bodies, body("neidon", "kerbol", 2.1228e23F, 2_145F, 409_355_192F, 0.0534F, 0F, 2.02F, 184F, 40_250, rgb(0.424F, 0.298F, 0.659F)));
        add(bodies, body("thatmo", "neidon", 2.788e21F, 286F, 32_301F, 0.0534F, 0F, 4.02F, 284F, 306_443, rgb(0.757F, 0.765F, 0.773F))
                .landable("thatmo"));
        add(bodies, body("nissee", "neidon", 5.951e18F, 30F, 487_744F, 0.0534F, 0F, 45.02F, 84F, 27_924, rgb(0.173F, 0.149F, 0.118F)));

        add(bodies, body("plock", "kerbol", 7.768e20F, 189F, 535_833_706F, 0.26F, 0.50F, 6.15F, 260F, 106_309, rgb(0.737F, 0.592F, 0.443F)));
        add(bodies, body("karen", "plock", 7.014e19F, 85F, 2_458F, 0F, 50F, 0F, 260F, 106_327, rgb(0.483F, 0.392F, 0.341F)));

        return Map.copyOf(bodies);
    }

    private static BodyBuilder body(String name, String parent, float massKg, float radiusKm,
                                    float semiMajorAxisKm, float eccentricity,
                                    float argumentPeriapsisDegrees, float inclinationDegrees,
                                    float ascendingNodeDegrees, int rotationalSeconds, float[] color) {
        return new BodyBuilder(name, parent, massKg, radiusKm, semiMajorAxisKm, eccentricity,
                argumentPeriapsisDegrees, inclinationDegrees, ascendingNodeDegrees, rotationalSeconds, color);
    }

    private static float[] rgb(float red, float green, float blue) {
        return new float[] {red, green, blue};
    }

    private static void add(Map<String, BodyProfile> bodies, BodyBuilder builder) {
        BodyProfile profile = builder.build();
        if (bodies.put(profile.name(), profile) != null) {
            throw new IllegalStateException("Duplicate legacy celestial body: " + profile.name());
        }
    }

    /** Exact, immutable values consumed by environmental and orbital systems. */
    public record BodyProfile(String name, String parentName, ResourceLocation dimension,
                              float massKg, float radiusKm, float semiMajorAxisKm,
                              float eccentricity, float argumentPeriapsisDegrees,
                              float inclinationDegrees, float ascendingNodeDegrees,
                              int rotationalSeconds, float[] color, float axialTiltDegrees,
                              String tidallyLockedTo, RingProfile rings) {
        public BodyProfile {
            Objects.requireNonNull(name, "name");
            color = color.clone();
        }

        @Override
        public float[] color() {
            return color.clone();
        }

        /** Exact old {@code CelestialBody#getRotationalPeriod()} default result. */
        public double rotationalPeriodTicks() {
            return rotationalSeconds * DAY_FACTOR * 20.0D;
        }

        /** Exact old {@code CelestialBody#getSurfaceGravity()} float arithmetic. */
        public float surfaceGravity() {
            float radiusMetres = radiusKm * 1_000.0F;
            return GRAVITATIONAL_CONSTANT * massKg / (radiusMetres * radiusMetres);
        }

        /** Exact old surface gravity conversion used by living entities. */
        public float entityGravity() {
            return surfaceGravity() * (STANDARD_GRAVITY / 9.81F);
        }

        public boolean isLandable() {
            return dimension != null;
        }
    }

    public record RingProfile(float tiltDegrees, float size, float[] color) {
        public RingProfile {
            color = color.clone();
        }

        @Override
        public float[] color() {
            return color.clone();
        }
    }

    private static final class BodyBuilder {
        private final String name;
        private final String parent;
        private final float massKg;
        private final float radiusKm;
        private final float semiMajorAxisKm;
        private final float eccentricity;
        private final float argumentPeriapsisDegrees;
        private final float inclinationDegrees;
        private final float ascendingNodeDegrees;
        private final int rotationalSeconds;
        private final float[] color;
        private ResourceLocation dimension;
        private float axialTiltDegrees;
        private String tidallyLockedTo;
        private RingProfile rings;

        private BodyBuilder(String name, String parent, float massKg, float radiusKm,
                            float semiMajorAxisKm, float eccentricity,
                            float argumentPeriapsisDegrees, float inclinationDegrees,
                            float ascendingNodeDegrees, int rotationalSeconds, float[] color) {
            this.name = name;
            this.parent = parent;
            this.massKg = massKg;
            this.radiusKm = radiusKm;
            this.semiMajorAxisKm = semiMajorAxisKm;
            this.eccentricity = eccentricity;
            this.argumentPeriapsisDegrees = argumentPeriapsisDegrees;
            this.inclinationDegrees = inclinationDegrees;
            this.ascendingNodeDegrees = ascendingNodeDegrees;
            this.rotationalSeconds = rotationalSeconds;
            this.color = color;
        }

        private BodyBuilder landable(String dimensionPath) {
            this.dimension = ReinhardtsHBM.id(dimensionPath);
            return this;
        }

        private BodyBuilder axialTilt(float degrees) {
            this.axialTiltDegrees = degrees;
            return this;
        }

        private BodyBuilder tidallyLockedTo(String bodyName) {
            this.tidallyLockedTo = bodyName;
            return this;
        }

        private BodyBuilder rings(float tiltDegrees, float size, float[] color) {
            this.rings = new RingProfile(tiltDegrees, size, color);
            return this;
        }

        private BodyProfile build() {
            return new BodyProfile(name, parent, dimension, massKg, radiusKm, semiMajorAxisKm,
                    eccentricity, argumentPeriapsisDegrees, inclinationDegrees, ascendingNodeDegrees,
                    rotationalSeconds, color, axialTiltDegrees, tidallyLockedTo, rings);
        }
    }
}

package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData.CelestialBodyId;

/**
 * Literal 1.7.10 {@code SolarSystem} delta-v and propellant calculations.
 *
 * <p>This is deliberately kept outside any particular launch-pad block.  The
 * old rocket pad, the rideable rocket and navigation-drive UIs all asked the
 * same solar-system utility for these values; duplicating a simplified version
 * in each caller was the source of several incompatible space chains during
 * the early port.</p>
 */
public final class LegacyRocketFlightMath {
    public static final float DEFAULT_ALTITUDE_KM = 100.0F;
    private static final double G0 = 9.81D;

    private LegacyRocketFlightMath() {
    }

    /** Exact old {@code SolarSystem#getCostBetween}.  The return unit is mB per propellant tank. */
    public static int fuelCost(CelestialBodyId from, CelestialBodyId to, int dryMassKilograms,
                               int thrustNewtons, int specificImpulseSeconds,
                               boolean fromOrbit, boolean toOrbit) {
        LegacySolarSystem.BodyProfile source = body(from);
        LegacySolarSystem.BodyProfile destination = body(to);
        double sourceDrag = atmosphericDrag(pressure(from));
        double destinationDrag = atmosphericDrag(pressure(to));
        double launchDeltaV = fromOrbit ? 0.0D
                : liftoffDeltaV(source, dryMassKilograms, thrustNewtons, sourceDrag);
        double transferDeltaV = deltaVBetween(source, destination);
        double landingDeltaV = toOrbit ? 0.0D
                : landingDeltaV(destination, dryMassKilograms, thrustNewtons, destinationDrag);
        return fuelCost(launchDeltaV + transferDeltaV + landingDeltaV,
                dryMassKilograms, specificImpulseSeconds);
    }

    /** Exact old {@code SolarSystem#getFuelCost}. */
    public static int fuelCost(double deltaV, int dryMassKilograms, int specificImpulseSeconds) {
        double exhaustVelocity = specificImpulseSeconds * G0;
        double massFraction = 1.0D - Math.exp(-(deltaV / exhaustVelocity));
        double totalMass = dryMassKilograms / (1.0D - massFraction);
        double propellantVolume = (totalMass - dryMassKilograms) / 2.0D;
        return propellantVolume + 100.0D > Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : (int) Math.ceil(propellantVolume * 0.01D) * 100;
    }

    public static double liftoffDeltaV(LegacySolarSystem.BodyProfile body, float craftMassKilograms,
                                        float craftThrustNewtons, double atmosphericDrag) {
        return surfaceToOrbitDeltaV(body, craftMassKilograms, craftThrustNewtons, atmosphericDrag, false);
    }

    public static double landingDeltaV(LegacySolarSystem.BodyProfile body, float craftMassKilograms,
                                        float craftThrustNewtons, double atmosphericDrag) {
        return surfaceToOrbitDeltaV(body, craftMassKilograms, craftThrustNewtons, atmosphericDrag,
                atmosphericDrag > 0.006D);
    }

    /** Exact old {@code SolarSystem#getDeltaVBetween}. */
    public static double deltaVBetween(LegacySolarSystem.BodyProfile from,
                                       LegacySolarSystem.BodyProfile to) {
        if (from.name().equals(to.name())) {
            return 0.0D;
        }
        if (from.parentName() == null || to.parentName() == null) {
            throw new IllegalArgumentException("Transfers to and from solar bodies are unsupported in the legacy flight model");
        }
        if (from.parentName().equals(to.parentName())) {
            LegacySolarSystem.BodyProfile parent = LegacySolarSystem.require(from.parentName());
            return singleHohmann(parent.massKg(), from.semiMajorAxisKm(), to.semiMajorAxisKm(),
                    from.massKg(), from.radiusKm() + DEFAULT_ALTITUDE_KM)
                    + singleHohmann(parent.massKg(), to.semiMajorAxisKm(), from.semiMajorAxisKm(),
                    to.massKg(), to.radiusKm() + DEFAULT_ALTITUDE_KM);
        }
        if (from.name().equals(to.parentName())) {
            return singleHohmann(from.massKg(), from.radiusKm() + DEFAULT_ALTITUDE_KM, to.semiMajorAxisKm())
                    + singleHohmann(from.massKg(), to.semiMajorAxisKm(), from.radiusKm() + DEFAULT_ALTITUDE_KM,
                    to.massKg(), to.radiusKm() + DEFAULT_ALTITUDE_KM);
        }
        if (from.parentName().equals(to.name())) {
            return singleHohmann(to.massKg(), from.semiMajorAxisKm(), to.radiusKm() + DEFAULT_ALTITUDE_KM,
                    from.massKg(), from.radiusKm() + DEFAULT_ALTITUDE_KM)
                    + singleHohmann(to.massKg(), to.radiusKm() + DEFAULT_ALTITUDE_KM, from.semiMajorAxisKm());
        }

        LegacySolarSystem.BodyProfile commonParent = commonParent(from, to);
        LegacySolarSystem.BodyProfile fromBody = from;
        LegacySolarSystem.BodyProfile toBody = to;
        float currentFromOrbitRadius = fromBody.semiMajorAxisKm();
        float currentToOrbitRadius = toBody.semiMajorAxisKm();
        double burnCost = 0.0D;

        while (!fromBody.parentName().equals(commonParent.name())) {
            LegacySolarSystem.BodyProfile parent = LegacySolarSystem.require(fromBody.parentName());
            burnCost += singleHohmann(parent.massKg(), fromBody.semiMajorAxisKm(), fromBody.semiMajorAxisKm(),
                    fromBody.massKg(), fromBody.semiMajorAxisKm());
            currentFromOrbitRadius = fromBody.semiMajorAxisKm();
            fromBody = parent;
        }
        while (!toBody.parentName().equals(commonParent.name())) {
            LegacySolarSystem.BodyProfile parent = LegacySolarSystem.require(toBody.parentName());
            burnCost += singleHohmann(parent.massKg(), toBody.semiMajorAxisKm(), toBody.semiMajorAxisKm(),
                    toBody.massKg(), toBody.semiMajorAxisKm());
            currentToOrbitRadius = toBody.semiMajorAxisKm();
            toBody = parent;
        }
        burnCost += singleHohmann(commonParent.massKg(), fromBody.semiMajorAxisKm(), toBody.semiMajorAxisKm(),
                fromBody.massKg(), currentFromOrbitRadius);
        burnCost += singleHohmann(commonParent.massKg(), toBody.semiMajorAxisKm(), fromBody.semiMajorAxisKm(),
                toBody.massKg(), currentToOrbitRadius);
        return burnCost;
    }

    private static LegacySolarSystem.BodyProfile body(CelestialBodyId body) {
        if (body == CelestialBodyId.ORBIT) {
            return LegacySolarSystem.require("kerbin");
        }
        return LegacySolarSystem.require(body.serializedName());
    }

    private static double pressure(CelestialBodyId body) {
        // Kerbin is Level.OVERWORLD rather than a CelestialDimensionEnvironment
        // entry, but old SolarSystem gives it CBT_Atmosphere(EARTHAIR, 1D).
        if (body == CelestialBodyId.KERBIN) {
            return 1.0D;
        }
        return CelestialDimensionEnvironment.forDimension(
                        com.reinhardt.hbm.ReinhardtsHBM.id(body.serializedName()))
                .map(environment -> (double) environment.atmosphere().pressure())
                .orElse(0.0D);
    }

    private static double atmosphericDrag(double pressure) {
        return Math.log(pressure + 1.0D) / 10.0D;
    }

    private static double surfaceToOrbitDeltaV(LegacySolarSystem.BodyProfile body, float craftMassKilograms,
                                                 float craftThrustNewtons, double atmosphericDrag,
                                                 boolean lossesOnly) {
        float gravity = body.surfaceGravity();
        double orbitalDeltaV = Math.sqrt((LegacySolarSystem.GRAVITATIONAL_CONSTANT * body.massKg())
                / (body.radiusKm() * 1_000.0D));
        double thrustToWeightRatio = craftThrustNewtons / (craftMassKilograms * gravity);
        if (thrustToWeightRatio < 1.0D) {
            return Double.MAX_VALUE;
        }
        double acceleration = (thrustToWeightRatio - 1.0D) * gravity;
        double timeToOrbit = orbitalDeltaV / acceleration;
        double gravityLosses = gravity * timeToOrbit * 2.0D;
        return lossesOnly ? gravityLosses * (1.0D - atmosphericDrag)
                : orbitalDeltaV + gravityLosses * (1.0D + atmosphericDrag);
    }

    private static LegacySolarSystem.BodyProfile commonParent(LegacySolarSystem.BodyProfile start,
                                                               LegacySolarSystem.BodyProfile end) {
        for (String startParent = start.parentName(); startParent != null;
             startParent = LegacySolarSystem.require(startParent).parentName()) {
            for (String endParent = end.parentName(); endParent != null;
                 endParent = LegacySolarSystem.require(endParent).parentName()) {
                if (startParent.equals(endParent)) {
                    return LegacySolarSystem.require(startParent);
                }
            }
        }
        throw new IllegalArgumentException("Bodies are not in the same legacy solar system");
    }

    private static double singleHohmann(float parentMassKilograms, float fromRadiusKilometres,
                                        float toRadiusKilometres) {
        double parentMu = parentMassKilograms * LegacySolarSystem.GRAVITATIONAL_CONSTANT;
        double startRadius = fromRadiusKilometres * 1_000.0D;
        double endRadius = toRadiusKilometres * 1_000.0D;
        double transferSemimajorAxis = (startRadius + endRadius) / 2.0D;
        double currentVelocity = Math.sqrt(parentMu / startRadius);
        double requiredVelocity = Math.sqrt(parentMu * ((2.0D / startRadius) - (1.0D / transferSemimajorAxis)));
        return Math.abs(requiredVelocity - currentVelocity);
    }

    private static double singleHohmann(float parentMassKilograms, float fromRadiusKilometres,
                                        float toRadiusKilometres, float fromMassKilograms,
                                        float parkingOrbitRadiusKilometres) {
        double hyperbolicVelocity = singleHohmann(parentMassKilograms, fromRadiusKilometres, toRadiusKilometres);
        double fromMu = fromMassKilograms * LegacySolarSystem.GRAVITATIONAL_CONSTANT;
        double parkingRadius = parkingOrbitRadiusKilometres * 1_000.0D;
        double parkingVelocity = Math.sqrt(fromMu / parkingRadius);
        double escapeVelocity = Math.sqrt((2.0D * fromMu) / parkingRadius);
        double escapeHyperVelocity = Math.sqrt(hyperbolicVelocity * hyperbolicVelocity + escapeVelocity * escapeVelocity);
        return escapeHyperVelocity - parkingVelocity;
    }
}

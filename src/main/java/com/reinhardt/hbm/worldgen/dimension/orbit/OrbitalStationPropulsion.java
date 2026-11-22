package com.reinhardt.hbm.worldgen.dimension.orbit;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/**
 * Modern, typed form of the old {@code IPropulsion} contract.  It intentionally
 * carries no generic power-system abstraction: each old engine validates and
 * consumes its own source resources during {@link #canPerformBurn} and the
 * two burn callbacks.
 */
public interface OrbitalStationPropulsion {
    BlockPos propulsionPosition();

    float thrustNewtons();

    boolean canPerformBurn(int assignedShipMassKg, double deltaV);

    void addErrors(List<String> errors);

    int startBurn();

    int endBurn();

    /** Reject stale runtime registrations after a chunk unload or block replacement. */
    boolean isStillPresent(ServerLevel level);
}

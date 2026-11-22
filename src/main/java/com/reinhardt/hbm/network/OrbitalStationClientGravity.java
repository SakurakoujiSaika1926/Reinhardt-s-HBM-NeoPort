package com.reinhardt.hbm.network;

import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import net.minecraft.core.BlockPos;

/**
 * Client mirror of the local orbital-station gravity decision.
 *
 * <p>The old station packet carried the station's gravity multiplier to the
 * client.  A modern client does not own {@link OrbitalStationSavedData}, so it
 * receives only the resolved state for its current station cell.  Keeping the
 * value in this small common class lets the gravity event remain side-neutral
 * without ever letting a client authoritatively select station gravity.</p>
 */
public final class OrbitalStationClientGravity {
    private static volatile Snapshot snapshot = Snapshot.NONE;

    private OrbitalStationClientGravity() {
    }

    public static void accept(int gridX, int gridZ, boolean active, float gravityMultiplier) {
        snapshot = new Snapshot(gridX, gridZ, active, gravityMultiplier);
    }

    /** Returns true zero-G until the server has supplied a matching cell. */
    public static float gravityAt(BlockPos pos) {
        Snapshot current = snapshot;
        OrbitalStationSavedData.StationKey key = OrbitalStationSavedData.StationKey
                .fromBlockPosition(pos.getX(), pos.getZ());
        return current.active && current.gridX == key.gridX() && current.gridZ == key.gridZ()
                ? LegacySolarSystem.STANDARD_GRAVITY * current.gravityMultiplier
                : 0.0F;
    }

    private record Snapshot(int gridX, int gridZ, boolean active, float gravityMultiplier) {
        private static final Snapshot NONE = new Snapshot(0, 0, false, 0.0F);
    }
}

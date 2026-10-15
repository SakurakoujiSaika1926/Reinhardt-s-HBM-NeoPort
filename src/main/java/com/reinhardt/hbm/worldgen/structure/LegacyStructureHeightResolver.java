package com.reinhardt.hbm.worldgen.structure;

import java.util.OptionalInt;

/** Pure height-policy helper kept independent from Minecraft runtime classes. */
final class LegacyStructureHeightResolver {
    private LegacyStructureHeightResolver() {
    }

    /**
     * Resolves the old structure anchor without treating the old world's
     * default {@code 1..128} placement envelope as a modern hard cap.
     *
     * <p>In 1.7.10 those values are merely the defaults on every
     * {@code SpawnCondition}. The few structures that deliberately override
     * either bound still retain their exact clamping behavior. Applying the
     * default ceiling unchanged in a 1.21 world moves an otherwise surface
     * structure down to Y=128 whenever terrain is higher, burying it inside the
     * terrain.</p>
     */
    static OptionalInt resolve(
            int averageSurfaceY,
            int heightOffset,
            int legacyMinHeight,
            int legacyMaxHeight,
            int minBuildHeight,
            int maxBuildHeight,
            int structureHeight
    ) {
        long requestedLong = (long) averageSurfaceY + heightOffset;
        int requested = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, requestedLong));
        int resolved = legacyMinHeight == 1 && legacyMaxHeight == 128
                ? requested
                : Math.max(legacyMinHeight, Math.min(legacyMaxHeight, requested));
        int highestOrigin = maxBuildHeight - structureHeight;
        if (structureHeight <= 0 || highestOrigin < minBuildHeight
                || resolved < minBuildHeight || resolved > highestOrigin) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(resolved);
    }
}

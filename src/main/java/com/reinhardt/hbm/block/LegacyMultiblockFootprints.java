package com.reinhardt.hbm.block;

import net.minecraft.core.BlockPos;

import java.util.LinkedHashSet;

/** South-authored {@code MultiblockHandlerXR.fillSpace} primitive. */
final class LegacyMultiblockFootprints {
    private LegacyMultiblockFootprints() {
    }

    /**
     * Adds the exact cells written by old {@code fillSpace}. The centre is
     * skipped by that method, since it was already a controller block.
     */
    static void addBox(LinkedHashSet<BlockPos> offsets, int x, int y, int z, int... dimensions) {
        if (dimensions.length != 6) throw new IllegalArgumentException("Expected U,D,N,S,W,E dimensions");
        for (int dx = -dimensions[4]; dx <= dimensions[5]; dx++) {
            for (int dy = -dimensions[1]; dy <= dimensions[0]; dy++) {
                for (int dz = -dimensions[2]; dz <= dimensions[3]; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    offsets.add(new BlockPos(x + dx, y + dy, z + dz));
                }
            }
        }
    }

    static LargeMachineBlock.Footprint footprint(LinkedHashSet<BlockPos> offsets) {
        offsets.add(BlockPos.ZERO);
        return LargeMachineBlock.Footprint.fromOffsets(offsets.toArray(BlockPos[]::new));
    }
}

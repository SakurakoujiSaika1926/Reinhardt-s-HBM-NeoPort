package com.reinhardt.hbm.atmosphere;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.MachineDummyBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** One sealed gas volume owned by a single {@link AtmosphereProvider}. */
public final class AtmosphereBlob {
    private final AtmosphereProvider provider;
    private Set<BlockPos> locations = Set.of();

    AtmosphereBlob(AtmosphereProvider provider) {
        this.provider = provider;
    }

    public AtmosphereProvider provider() {
        return provider;
    }

    public BlockPos rootPosition() {
        return provider.rootPosition();
    }

    public int maxRadius() {
        return provider.maxBlobRadius();
    }

    public boolean contains(BlockPos pos) {
        return locations.contains(pos);
    }

    public Set<BlockPos> locations() {
        return locations;
    }

    public int size() {
        return locations.size();
    }

    void replaceLocations(Set<BlockPos> next) {
        this.locations = Collections.unmodifiableSet(new LinkedHashSet<>(next));
    }

    /**
     * 1.7.10's {@code AtmosphereBlob#isBlockSealed}, adapted to state-based
     * collision shapes.  It never forces a chunk load: unknown chunks form a
     * hard boundary, exactly as the old server-side chunk-exists guard did.
     */
    public static boolean isBlockSealed(Level level, BlockPos pos) {
        // The legacy system intentionally used the old 0..256 vertical range,
        // and all ported celestial dimensions retain that height.
        if (pos.getY() < 0 || pos.getY() > 256) {
            return false;
        }
        if (!level.hasChunkAt(pos)) {
            return true;
        }

        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }

        // BlockDoorGeneric implemented IBlockSealable in the source branch:
        // an open door was a leak and a closed door was a full atmospheric
        // boundary, regardless of its thin collision shape.
        if (state.getBlock() instanceof DoorBlock && state.hasProperty(DoorBlock.OPEN)) {
            return !state.getValue(DoorBlock.OPEN);
        }

        // Legacy BlockDummyable cells and the non-solid cores that create
        // them never formed an airtight wall.  The modern equivalents keep
        // that deliberate gap behaviour even if their selection box is large.
        if (state.getBlock() instanceof MachineDummyBlock
                || state.getBlock() instanceof LargeMachineBlock) {
            return false;
        }

        return state.isCollisionShapeFullBlock(level, pos);
    }
}

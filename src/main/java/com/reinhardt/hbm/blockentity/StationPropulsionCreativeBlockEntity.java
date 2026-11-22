package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationPropulsion;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationTravelController;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Literal {@code TileEntityStationPropulsionCreative} port. */
public final class StationPropulsionCreativeBlockEntity extends BlockEntity implements OrbitalStationPropulsion {
    private boolean registered;

    public StationPropulsionCreativeBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.STATION_PROPULSION_CREATIVE.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, StationPropulsionCreativeBlockEntity propulsion) {
        if (!(level instanceof ServerLevel serverLevel)
                || !com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity.isInOrbit(level)) return;
        // The source performed this registration only once after being loaded.
        // The controller set makes the operation idempotent, and repeating it
        // repairs the transient map after a dimension unload without creating
        // duplicate engines.
        OrbitalStationTravelController.register(serverLevel, propulsion);
        propulsion.registered = true;
    }

    @Override
    public void setRemoved() {
        if (registered && getLevel() instanceof ServerLevel serverLevel) {
            OrbitalStationTravelController.unregister(serverLevel, this);
        }
        registered = false;
        super.setRemoved();
    }

    @Override public BlockPos propulsionPosition() { return getBlockPos(); }
    @Override public float thrustNewtons() { return 10_000_000.0F; }
    @Override public boolean canPerformBurn(int assignedShipMassKg, double deltaV) { return true; }
    @Override public void addErrors(List<String> errors) { }
    @Override public int startBurn() { return 20; }
    @Override public int endBurn() { return 20; }
    @Override public boolean isStillPresent(ServerLevel level) {
        return !isRemoved() && getLevel() == level
                && level.getBlockEntity(getBlockPos()) == this
                && level.getBlockState(getBlockPos()).is(HbmBlocks.PROPULSION_CREATIVE.get());
    }
}

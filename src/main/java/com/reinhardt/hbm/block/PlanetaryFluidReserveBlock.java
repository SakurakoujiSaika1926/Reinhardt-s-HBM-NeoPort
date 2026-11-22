package com.reinhardt.hbm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Flattened form of the space branch's {@code BlockOreFluid}.
 *
 * <p>The old block was both a celestial ore (its metadata selected the host
 * body) and a finite fluid reserve.  The host is now retained through
 * {@link CelestialOreBlock#HOST_ROCK}; the reserve kind tells extractors which
 * primary/secondary HBM fluids to expose.  Its gravity-like swap with the
 * empty variant is intentionally preserved: an empty pocket below a full one
 * causes the full pocket to settle down one block.</p>
 */
public final class PlanetaryFluidReserveBlock extends CelestialOreBlock {
    private final Supplier<? extends Block> emptyReserve;
    private final ReserveKind reserveKind;

    public PlanetaryFluidReserveBlock(Properties properties, Supplier<? extends Block> emptyReserve,
                                     ReserveKind reserveKind) {
        super(properties);
        this.emptyReserve = Objects.requireNonNull(emptyReserve, "emptyReserve");
        this.reserveKind = Objects.requireNonNull(reserveKind, "reserveKind");
    }

    public ReserveKind reserveKind() {
        return reserveKind;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        settleIntoEmptyReserve(level, pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!state.is(oldState.getBlock())) {
            settleIntoEmptyReserve(level, pos, state);
        }
    }

    private void settleIntoEmptyReserve(Level level, BlockPos pos, BlockState source) {
        if (level.isClientSide) {
            return;
        }
        Block empty = emptyReserve.get();
        BlockPos below = pos.below();
        if (!level.getBlockState(below).is(empty)) {
            return;
        }
        level.setBlock(pos, withSameHost(empty.defaultBlockState(), source), Block.UPDATE_ALL);
        level.setBlock(below, source, Block.UPDATE_ALL);
    }

    private static BlockState withSameHost(BlockState destination, BlockState source) {
        if (destination.getBlock() instanceof CelestialOreBlock
                && source.hasProperty(CelestialOreBlock.HOST_ROCK)) {
            return CelestialOreBlock.withHostRock(destination, source.getValue(CelestialOreBlock.HOST_ROCK));
        }
        return destination;
    }

    /** Exact 1.7.10 reserve-fluid mapping, expressed by registered fluid name. */
    public enum ReserveKind {
        GAS("gas", "petroleum"),
        BRINE("brine", null),
        TEKTO_CRUDE("tcrude", "hgas");

        private final String primaryFluid;
        private final String secondaryFluid;

        ReserveKind(String primaryFluid, String secondaryFluid) {
            this.primaryFluid = primaryFluid;
            this.secondaryFluid = secondaryFluid;
        }

        public String primaryFluid() {
            return primaryFluid;
        }

        public String secondaryFluid() {
            return secondaryFluid;
        }
    }
}

package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.NeutronFluxProvider;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.item.RbmkFuelRodItem;
import com.reinhardt.hbm.radiation.ChunkRadiationData;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkFuelRodBlockEntity extends RbmkComponentBlockEntity {
    public RbmkFuelRodBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_FUEL_ROD.get(), pos, blockState);
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickFuel(level, pos);
    }

    @Override
    protected boolean afterHeatDiffusion(Level level, BlockPos pos) {
        return finishFuelTick(level, pos);
    }

    private void tickFuel(Level level, BlockPos pos) {
        ItemStack fuel = inventoryItems().get(SLOT_FUEL);
        if (fuel.isEmpty()) {
            // The 1.7.10 rod has no special empty-channel cooling.  It calls
            // the common base ticker, whose passive-cooling step runs after
            // this method.
            lastFlux = 0.0D;
            lastFluxFastRatio = 0.0D;
            emittedFlux = 0.0D;
            emittedFastRatio = 0.0D;
            reasimRayOffset = 0;
            return;
        }
        NeutronFluxProvider.NeutronFlux flux = rbmkIncomingSpectrum(level, pos);
        lastFlux = flux.total();
        lastFluxFastRatio = flux.fastRatio();
        if (lastFlux > 0.0D && level instanceof ServerLevel serverLevel && level.getGameTime() % 200L == 0L) {
            com.reinhardt.hbm.satellite.SatelliteEventTracker.reportRay(
                    serverLevel, pos,
                    com.reinhardt.hbm.satellite.SatelliteEventTracker.RayEvent.INFO_NUCLEAR, 300);
        }
        if (!(fuel.getItem() instanceof RbmkFuelRodItem rod)) {
            emittedFlux = 0.0D;
            emittedFastRatio = 0.0D;
            reasimRayOffset = 0;
            return;
        }
        RbmkFuelRodItem.FuelTickResult result = rod.burnAndProvideHeat(
                fuel,
                rod.inputFlux(fuel, flux),
                heat,
                reactivityMod(),
                fuelDiffusionMod(),
                fuelHeatProvision(),
                depletionEnabled(),
                xenonEnabled()
        );
        emittedFlux = result.outputFlux();
        emittedFastRatio = rod.outputFastRatio(fuel);
        // TileEntityRBMKRodReaSim chose one random 0/9/18/27 degree starting
        // angle every time it emitted a non-zero fan of eight streams.
        if (isReasimFuelKind(kind()) && emittedFlux > 0.0D) {
            reasimRayOffset = level.random.nextInt(4);
        } else {
            reasimRayOffset = 0;
        }
        // All legacy rod variants add provideHeat() directly; moderator and
        // ReaSim variants do not receive an extra multiplier here.
        heat += result.providedHeat();
        if (!hasLid() && flux.total() > 0.0D && level instanceof ServerLevel serverLevel) {
            ChunkRadiationData.get(serverLevel).incrementRadiation(pos, flux.total() * 0.05D);
        }
        // The common ticker performs the rod's maxHeat/cap handling after
        // this method, matching the old specialised-update -> base-update ->
        // failure-check order.
    }

    /**
     * Finish a fuel-rod tick after the merged implementation has run the
     * legacy TileEntityRBMKBase heat movement and ReaSim boiler pass.
     *
     * @return true when the column entered the old overheat return path
     */
    private boolean finishFuelTick(Level level, BlockPos pos) {
        // Column failure is governed by TileEntityRBMKBase.maxHeat() (1500°C)
        // in 1.7.10; the fuel rod's own melting point only governs its hull
        // state and is not the channel meltdown threshold.
        if (heat > 1500.0D) {
            if (meltdownsDisabled()) {
                if (level instanceof ServerLevel serverLevel) {
                    // 1.7.10 used ParticleUtil.spawnGasFlame here (not the
                    // RBMK fire-sheet particle), with a straight upward
                    // velocity of 0.2.
                    serverLevel.sendParticles(HbmParticleTypes.GAS_FLARE_FLAME.get(), pos.getX() + 0.5D, pos.getY() + RbmkComponentBlock.columnHeight(level) - 0.5D, pos.getZ() + 0.5D, 1, 0.0D, 0.2D, 0.0D, 0.0D);
                }
            } else {
                meltdown(level, pos);
            }
            lastFlux = 0.0D;
            lastFluxFastRatio = 0.0D;
            emittedFlux = 0.0D;
            emittedFastRatio = 0.0D;
            reasimRayOffset = 0;
            setChangedAndSync();
            return true;
        }
        // TileEntityRBMKRod caps an overheated channel at 10,000°C after the
        // 1,500°C meltdown check (the cap is reachable when meltdown rules
        // are disabled). Keep the ordering identical to 1.7.10.
        if (heat > 10_000.0D) {
            heat = 10_000.0D;
        }
        return false;
    }
}

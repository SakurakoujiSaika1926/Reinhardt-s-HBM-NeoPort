package com.reinhardt.hbm.atmosphere;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Modern counterpart of the 1.7.10 {@code IAtmosphereProvider} contract.
 *
 * <p>Atmosphere volumes are deliberately not saved.  The original mod rebuilt
 * them from active providers after a level load; providers retain only their
 * own gas and fill state.</p>
 */
public interface AtmosphereProvider {
    Level level();

    int maxBlobRadius();

    BlockPos rootPosition();

    HbmFluidDefinition atmosphereFluid();

    double atmospherePressure();

    void consumeAtmosphere(int amount);

    void produceAtmosphere(int amount);

    void onAtmosphereBlobCreated(AtmosphereBlob blob);
}

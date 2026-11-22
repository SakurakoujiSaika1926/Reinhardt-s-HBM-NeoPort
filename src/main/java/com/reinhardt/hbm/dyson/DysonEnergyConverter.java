package com.reinhardt.hbm.dyson;

/**
 * Exact modern equivalent of 1.7.10 {@code IDysonConverter}.  A receiver
 * presents the beam hit coordinate verbatim; converters must reject every
 * other coordinate rather than accepting energy through their shell.
 */
public interface DysonEnergyConverter {
    boolean provideDysonEnergy(int x, int y, int z, long energy);

    long maximumDysonEnergy();
}

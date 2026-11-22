package com.reinhardt.hbm.blockentity;

/**
 * Machines that drive a looping client working sound. Implemented by the legacy
 * dispatcher and by the dedicated machines so the sound helpers stay
 * machine-id agnostic.
 */
public interface MachineAudioState {
    /** True while the machine is actually doing work (not merely powered). */
    boolean audioWorking();

    /** True while the player suspended the machine with a screwdriver. */
    boolean audioSuspended();
}

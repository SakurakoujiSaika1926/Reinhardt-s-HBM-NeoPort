package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.7.10 {@code MachineLPW2}: the space-station thruster prop. It has no
 * inventory, no tanks, no energy buffer and no server tick — the block entity
 * exists only so the dedicated renderer can animate the exported mesh.
 */
public final class Lpw2MachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_lpw2";

    public Lpw2MachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.LPW2_MACHINE.get(), pos, state, 0);
    }

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public boolean hasMenu() {
        // TileEntityMachineLPW2 had no container and no empty-hand action.
        return false;
    }
}

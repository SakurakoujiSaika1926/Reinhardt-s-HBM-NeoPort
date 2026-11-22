package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.7.10 TileEntityAtmoTower.  The atmospheric tower is the large variant of
 * the deuterium extractor: earth air in, nitrogen out, and a 1 MH buffer.
 */
public final class AtmoTowerBlockEntity extends DeuteriumExtractorBlockEntity {
    public AtmoTowerBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.ATMO_TOWER.get(), pos, blockState);
    }

    @Override
    protected Kind kind() {
        return Kind.ATMO_TOWER;
    }

    @Override
    protected HbmFluidDefinition inputFluid() {
        return HbmFluids.byName("earthair").orElse(HbmFluids.none());
    }

    @Override
    protected HbmFluidDefinition outputFluid() {
        return HbmFluids.byName("nitrogen").orElse(HbmFluids.none());
    }
}

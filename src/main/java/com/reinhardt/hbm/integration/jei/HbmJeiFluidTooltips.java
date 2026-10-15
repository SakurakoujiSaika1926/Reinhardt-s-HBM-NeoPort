package com.reinhardt.hbm.integration.jei;

import mezz.jei.api.gui.builder.IRecipeSlotBuilder;

final class HbmJeiFluidTooltips {
    private HbmJeiFluidTooltips() {
    }

    /**
     * Kept as the common category hook so existing recipe categories remain
     * source-compatible. Fluid tooltips are appended globally by
     * {@code JeiFluidHelperMixin}, which also covers JEI's direct fluid list.
     */
    static void addTo(IRecipeSlotBuilder slot) {
        // JEI's shared FluidHelper now supplies the HBM trait lines exactly once.
    }
}

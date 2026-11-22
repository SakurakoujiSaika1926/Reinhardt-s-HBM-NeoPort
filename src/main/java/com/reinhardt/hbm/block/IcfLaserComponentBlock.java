package com.reinhardt.hbm.block;

/** Legacy ICF laser-part ordinals, retained only for structure logic and old save migration. */
public final class IcfLaserComponentBlock {
    private IcfLaserComponentBlock() {
    }

    public enum Part {
        CASING,
        PORT,
        CELL,
        EMITTER,
        CAPACITOR,
        TURBO;

        public static Part byVariant(int variant) {
            Part[] values = values();
            return variant >= 0 && variant < values.length ? values[variant] : CASING;
        }
    }
}

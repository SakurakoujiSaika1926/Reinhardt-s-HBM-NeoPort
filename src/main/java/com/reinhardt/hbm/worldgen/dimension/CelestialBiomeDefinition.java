package com.reinhardt.hbm.worldgen.dimension;

/**
 * Literal height parameters declared by the old celestial biome classes.
 *
 * <p>The values here are deliberately not folded into the planet profile:
 * {@code ChunkProviderCelestial} blends the 5x5 neighbouring biome values at
 * every density-grid point before it decides whether a block is solid.</p>
 */
public record CelestialBiomeDefinition(float rootHeight, float heightVariation, Surface surface) {
    public enum Surface {
        MUN,
        IKE,
        DUNA_PLAINS,
        DUNA_LOWER,
        DUNA_POLAR,
        DUNA_HILLS,
        DUNA_POLAR_HILLS,
        DRES_PLAINS,
        DRES_CANYON,
        EVE_PLAINS,
        EVE_MOUNTAINS,
        /** The 1.7 biome checks Duna rock, so its surface pass intentionally does nothing. */
        EVE_OCEAN_BUG,
        EVE_SEISMIC,
        /** Same legacy Duna-rock comparison as Eve Ocean. */
        EVE_RIVER_BUG,
        MINMUS_HILLS,
        MINMUS_BASIN,
        MOHO_REGOLITH,
        MOHO_BASALT,
        LAYTHE_SILT,
        LAYTHE_POLAR,
        TEKTO_GRASS,
        TEKTO_SILT,
        /** The source Tetrachloric River also checks Duna rock and does nothing. */
        TEKTO_RIVER_BUG,
        TEKTO_VINYL_SANDS,
        THATMO,
        BASE
    }

    public static CelestialBiomeDefinition[] forProfile(CelestialTerrainProfile profile) {
        return switch (profile) {
            case MUN -> single(.125F, .05F, Surface.MUN);
            case IKE -> single(.325F, .05F, Surface.IKE);
            case THATMO -> single(.125F, .05F, Surface.THATMO);
            case ORBIT -> single(0.0F, 0.0F, Surface.BASE);
            case DUNA -> new CelestialBiomeDefinition[] {
                    entry(.125F, .05F, Surface.DUNA_PLAINS),
                    entry(-.6F, .01F, Surface.DUNA_LOWER),
                    entry(.425F, .05F, Surface.DUNA_POLAR),
                    entry(.525F, .51F, Surface.DUNA_HILLS),
                    entry(.725F, .8F, Surface.DUNA_POLAR_HILLS),
                    // GenLayerRiverMix supplies vanilla river here.  The old
                    // provider then applied vanilla river terrain replacement.
                    entry(-.5F, 0.0F, Surface.BASE)
            };
            case DRES -> new CelestialBiomeDefinition[] {
                    entry(-1F, .34F, Surface.DRES_CANYON),
                    entry(.625F, .04F, Surface.DRES_PLAINS)
            };
            case EVE -> new CelestialBiomeDefinition[] {
                    entry(.125F, .05F, Surface.EVE_PLAINS),
                    entry(-.6F, .01F, Surface.EVE_OCEAN_BUG),
                    entry(.525F, .4F, Surface.EVE_MOUNTAINS),
                    entry(.270F, .3F, Surface.EVE_SEISMIC),
                    entry(-.7F, 0F, Surface.EVE_RIVER_BUG)
            };
            case MINMUS -> new CelestialBiomeDefinition[] {
                    entry(.325F, .08F, Surface.MINMUS_HILLS),
                    entry(-1F, .02F, Surface.MINMUS_BASIN)
            };
            case MOHO -> new CelestialBiomeDefinition[] {
                    entry(.275F, .666F, Surface.MOHO_REGOLITH),
                    entry(0F, .224F, Surface.MOHO_BASALT),
                    entry(-.8F, .01F, Surface.MOHO_REGOLITH),
                    entry(.255F, .432F, Surface.MOHO_REGOLITH),
                    entry(-.5F, 0F, Surface.BASE)
            };
            case LAYTHE -> new CelestialBiomeDefinition[] {
                    entry(.256F, .05F, Surface.LAYTHE_SILT),
                    entry(-1.8F, .24F, Surface.LAYTHE_SILT),
                    entry(-.1F, .05F, Surface.LAYTHE_POLAR),
                    entry(-.4F, .01F, Surface.LAYTHE_SILT)
            };
            case TEKTO -> new CelestialBiomeDefinition[] {
                    entry(.125F, .05F, Surface.TEKTO_GRASS),
                    entry(.525F, .4F, Surface.TEKTO_SILT),
                    entry(-.7F, 0F, Surface.TEKTO_RIVER_BUG),
                    entry(.425F, .3F, Surface.TEKTO_GRASS),
                    entry(.425F, .3F, Surface.TEKTO_VINYL_SANDS)
            };
        };
    }

    private static CelestialBiomeDefinition[] single(float root, float variation, Surface surface) {
        return new CelestialBiomeDefinition[] {entry(root, variation, surface)};
    }

    private static CelestialBiomeDefinition entry(float root, float variation, Surface surface) {
        return new CelestialBiomeDefinition(root, variation, surface);
    }
}

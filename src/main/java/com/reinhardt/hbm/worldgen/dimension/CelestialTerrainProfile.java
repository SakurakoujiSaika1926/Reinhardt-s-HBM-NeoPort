package com.reinhardt.hbm.worldgen.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

/**
 * Exact block and noise switches selected by the old celestial chunk providers.
 *
 * <p>This is deliberately separate from modern biome decoration.  The 1.7.10
 * providers chose their base stone/sea here, then each body's biome and map-gen
 * classes changed the surface, caves, craters and deposits afterwards.  Keeping
 * that boundary prevents a planet's base terrain from leaking into another one.</p>
 */
public enum CelestialTerrainProfile {
    MUN("mun", 0.125F, 0.05F, 64, true),
    DUNA("duna", 0.125F, 0.05F, 63, true),
    IKE("ike", 0.325F, 0.05F, 63, true),
    EVE("eve", 0.125F, 0.05F, 63, false),
    DRES("dres", 0.625F, 0.04F, 63, true),
    MOHO("moho", 0.0F, 0.224F, 63, true),
    MINMUS("minmus", 0.125F, 0.05F, 63, true),
    LAYTHE("laythe", -0.1F, 0.05F, 63, true),
    TEKTO("tekto", 0.125F, 0.05F, 63, false),
    THATMO("thatmo", 0.125F, 0.05F, 64, true),
    ORBIT("orbit", 0.0F, 0.0F, 0, true);

    public static final Codec<CelestialTerrainProfile> CODEC = Codec.STRING.comapFlatMap(
            CelestialTerrainProfile::parse,
            CelestialTerrainProfile::serializedName
    );

    private final String serializedName;
    private final float rootHeight;
    private final float heightVariation;
    private final int seaLevel;
    private final boolean reclamp;

    CelestialTerrainProfile(String serializedName, float rootHeight, float heightVariation, int seaLevel, boolean reclamp) {
        this.serializedName = serializedName;
        this.rootHeight = rootHeight;
        this.heightVariation = heightVariation;
        this.seaLevel = seaLevel;
        this.reclamp = reclamp;
    }

    private static DataResult<CelestialTerrainProfile> parse(String raw) {
        try {
            return DataResult.success(valueOf(raw.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return DataResult.error(() -> "Unknown HBM celestial terrain profile: " + raw);
        }
    }

    public String serializedName() {
        return serializedName;
    }

    public float rootHeight() {
        return rootHeight;
    }

    public float heightVariation() {
        return heightVariation;
    }

    public int seaLevel() {
        return seaLevel;
    }

    public boolean reclamp() {
        return reclamp;
    }

    public boolean isOrbit() {
        return this == ORBIT;
    }

    public BlockState stone() {
        return switch (this) {
            case MUN -> HbmBlocks.MOON_ROCK.get().defaultBlockState();
            case DUNA -> HbmBlocks.DUNA_ROCK.get().defaultBlockState();
            case IKE -> HbmBlocks.IKE_STONE.get().defaultBlockState();
            case EVE -> HbmBlocks.EVE_ROCK.get().defaultBlockState();
            case DRES -> HbmBlocks.DRES_ROCK.get().defaultBlockState();
            case MOHO -> HbmBlocks.MOHO_STONE.get().defaultBlockState();
            case MINMUS -> HbmBlocks.MINMUS_STONE.get().defaultBlockState();
            // ChunkProviderLaythe intentionally retained vanilla stone as its base.
            case LAYTHE -> Blocks.STONE.defaultBlockState();
            case TEKTO, THATMO -> HbmBlocks.BASALT.get().defaultBlockState();
            case ORBIT -> Blocks.AIR.defaultBlockState();
        };
    }

    public BlockState sea() {
        return switch (this) {
            case MUN, THATMO -> HbmBlocks.BASALT.get().defaultBlockState();
            case MINMUS -> HbmBlocks.MINMUS_SMOOTH.get().defaultBlockState();
            case EVE -> fluidBlock("mercury");
            case MOHO -> Blocks.LAVA.defaultBlockState();
            case LAYTHE -> Blocks.WATER.defaultBlockState();
            case TEKTO -> fluidBlock("ccl");
            // The remaining providers inherit air from ChunkProviderCelestial.
            case DUNA, IKE, DRES, ORBIT -> Blocks.AIR.defaultBlockState();
        };
    }

    private static BlockState fluidBlock(String fluid) {
        return HbmFluids.entry(fluid)
                .flatMap(HbmFluids.HbmFluidEntry::blockEntry)
                .map(entry -> entry.get().defaultBlockState())
                .orElseThrow(() -> new IllegalStateException("Missing celestial fluid block: " + fluid));
    }
}

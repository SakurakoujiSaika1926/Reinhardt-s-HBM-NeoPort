package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.blockentity.BedrockOreBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.item.CelestialBedrockOres;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Random;

/** Exact {@code WorldGeneratorCelestial.generateBedrockOres} port. */
final class CelestialBedrockOreDeposits {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private CelestialBedrockOreDeposits() {
    }

    static void generate(WorldGenLevel level, Random random, int chunkX, int chunkZ,
                         CelestialTerrainProfile profile, BlockState planetStone) {
        CelestialBedrockOres.Body body = body(profile);
        // THATMO is deliberately absent from SolarSystem.Body in the source
        // branch ("sit this one out buddy"), so its source generator could
        // not construct a celestial composition. Do not invent one here.
        if (body == null) {
            return;
        }

        if (random.nextInt(10) == 0) {
            int x = chunkX + random.nextInt(2) + 8;
            int z = chunkZ + random.nextInt(2) + 8;
            double density = CelestialBedrockOres.averageOreLevel(level.getSeed(), body, x, z);
            generateDeposit(level, random, x, z, new ItemStack(HbmItems.BEDROCK_ORE_BASE.get()),
                    drillAcid(profile, density), 0xD78A16, tier(density),
                    Blocks.DEEPSLATE, planetStone.getBlock());
        } else if (body.iceFallback() && random.nextInt(3) == 0) {
            int x = chunkX + random.nextInt(2) + 8;
            int z = chunkZ + random.nextInt(2) + 8;
            // Source overload uses STONE, not the planet stone, as its host
            // replacement test. Preserve that seemingly odd ice behaviour;
            // the surrounding shell follows the 1.21 deepslate layer.
            generateDeposit(level, random, x, z, new ItemStack(Blocks.PACKED_ICE.asItem(), 32),
                    HbmFluidStack.EMPTY, 0xAAFFFF, 1, Blocks.DEEPSLATE, Blocks.STONE);
        }
    }

    /** Literal {@code BedrockOre.generate(...)} geometry at the old y=0 floor. */
    private static void generateDeposit(WorldGenLevel level, Random random, int centerX, int centerZ,
                                        ItemStack resource, HbmFluidStack acid, int color, int tier,
                                        Block depthRock, Block targetBlock) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = centerX - 1; x <= centerX + 1; x++) {
            for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                pos.set(x, 0, z);
                if (!level.getBlockState(pos).is(Blocks.BEDROCK)) {
                    continue;
                }
                if ((x == centerX && z == centerZ) || random.nextBoolean()) {
                    level.setBlock(pos, HbmBlocks.ORE_BEDROCK_BLOCK.get().defaultBlockState(), SET_FLAGS);
                    BlockEntity entity = level.getBlockEntity(pos);
                    if (entity instanceof BedrockOreBlockEntity ore) {
                        ore.configure(resource, acid, color, tier, random.nextInt(10));
                    }
                }
            }
        }

        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                for (int y = 1; y < 7; y++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if ((y < 3 || state.is(Blocks.BEDROCK))
                            && (state.is(targetBlock) || state.is(Blocks.BEDROCK))) {
                        level.setBlock(pos, depthRock.defaultBlockState(), SET_FLAGS);
                    }
                }
            }
        }
    }

    private static HbmFluidStack drillAcid(CelestialTerrainProfile profile, double density) {
        if (profile == CelestialTerrainProfile.EVE) {
            return fluid("kmno4", 500);
        }
        if (profile == CelestialTerrainProfile.DRES) {
            return fluid("nitric_acid", 500);
        }
        if (density > 1.5D) return fluid("solvent", 2_000);
        if (density > 1.0D) return fluid("sulfuric_acid", 1_000);
        if (density > 0.75D) return fluid("water", 1_000);
        return HbmFluidStack.EMPTY;
    }

    private static HbmFluidStack fluid(String id, int amount) {
        return new HbmFluidStack(HbmFluids.byName(id).orElse(HbmFluids.none()), amount);
    }

    private static int tier(double density) {
        if (density > 1.5D) return 4;
        if (density > 1.0D) return 3;
        if (density > 0.75D) return 2;
        return 1;
    }

    private static CelestialBedrockOres.Body body(CelestialTerrainProfile profile) {
        return switch (profile) {
            case MUN -> CelestialBedrockOres.Body.MUN;
            case MINMUS -> CelestialBedrockOres.Body.MINMUS;
            case DUNA -> CelestialBedrockOres.Body.DUNA;
            case MOHO -> CelestialBedrockOres.Body.MOHO;
            case DRES -> CelestialBedrockOres.Body.DRES;
            case EVE -> CelestialBedrockOres.Body.EVE;
            case IKE -> CelestialBedrockOres.Body.IKE;
            case LAYTHE -> CelestialBedrockOres.Body.LAYTHE;
            case TEKTO -> CelestialBedrockOres.Body.TEKTO;
            case THATMO, ORBIT -> null;
        };
    }
}

package com.reinhardt.hbm.worldgen;

import com.mojang.serialization.Codec;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.item.BedrockOreBaseItem;
import com.reinhardt.hbm.item.CelestialBedrockOres;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.item.LegacyBedrockOreStageItem;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.List;

public class BedrockOreDepositFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    public BedrockOreDepositFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    public BedrockOreDepositFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!HbmConfig.GENERATE_BEDROCK_ORES.get()) {
            return false;
        }
        WorldGenLevel level = context.level();
        boolean nether = WorldgenDimensionClassifier.isNetherLike(level, context.origin());
        if (nether && !HbmConfig.ENABLE_NETHER_ORES.get()) {
            return false;
        }
        RandomSource random = context.random();
        int spawnRate = Math.max(1, HbmConfig.BEDROCK_ORE_SPAWN_RATE.get());
        BlockPos origin = context.origin();
        CelestialBedrockOres.Body body = level.getLevel() == null
                ? CelestialBedrockOres.Body.KERBIN
                : CelestialBedrockOres.bodyFor(level.getLevel());

        if (nether) {
            if (random.nextInt(spawnRate) != 0) {
                return false;
            }
            ItemStack resource = weightedNetherResource(random);
            BlockPos center = randomCenter(origin, random);
            return generateBedrockOre(level, center.getX(), center.getZ(), random, true, resource,
                    HbmFluidStack.EMPTY, 1, netherResourceColor(resource));
        }

        if (body == CelestialBedrockOres.Body.KERBIN) {
            if (HbmConfig.NEW_BEDROCK_ORES.get()) {
                if (random.nextInt(spawnRate) != 0) {
                    return false;
                }
                BlockPos center = randomCenter(origin, random);
                double density = BedrockOreBaseItem.getAverageOreLevel(center.getX(), center.getZ());
                return generateBedrockOre(level, center.getX(), center.getZ(), random, false,
                        new ItemStack(HbmItems.BEDROCK_ORE_BASE.get()), boreFluid(density), boreTier(density), 0xD78A16);
            }

            // Legacy 1.7.10 classic mode selected the weighted resource before selecting x/z.
            if (random.nextInt(3) != 0) {
                return false;
            }
            ClassicOre resource = weightedClassicResource(random);
            if (resource == null) {
                return false;
            }
            BlockPos center = randomCenter(origin, random);
            return generateBedrockOre(level, center.getX(), center.getZ(), random, false, resource.stack(),
                    resource.fluid(), resource.tier(), resource.color());
        }

        // Keep the space-travel branch's per-body composition separate from the non-space 1.7.10 system.
        if (random.nextInt(spawnRate) != 0) {
            return false;
        }
        BlockPos center = randomCenter(origin, random);
        double density = CelestialBedrockOres.averageOreLevel(level.getSeed(), body, center.getX(), center.getZ());
        return generateBedrockOre(level, center.getX(), center.getZ(), random, false,
                new ItemStack(HbmItems.BEDROCK_ORE_BASE.get()), boreFluid(density), boreTier(density), 0xD78A16);
    }

    private static BlockPos randomCenter(BlockPos origin, RandomSource random) {
        // 1.7.10 places deposits in the central two-by-two area of each generated chunk.
        return new BlockPos(origin.getX() + random.nextInt(2) + 8, origin.getY(),
                origin.getZ() + random.nextInt(2) + 8);
    }

    private static boolean generateBedrockOre(WorldGenLevel level, int centerX, int centerZ, RandomSource random,
                                               boolean nether, ItemStack resource, HbmFluidStack acid, int tier, int color) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                int y = level.getMinBuildHeight();
                pos.set(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (!state.is(Blocks.BEDROCK)) {
                    continue;
                }
                if (dx == 0 && dz == 0 || random.nextBoolean()) {
                    level.setBlock(pos, HbmBlocks.ORE_BEDROCK_BLOCK.get().defaultBlockState(), SET_FLAGS);
                    if (level.getBlockEntity(pos) instanceof com.reinhardt.hbm.blockentity.BedrockOreBlockEntity ore) {
                        ore.configure(
                                resource.copy(),
                                acid,
                                color,
                                tier,
                                random.nextInt(10)
                        );
                    }
                    placed = true;
                }
            }
        }
        generateHostRock(level, centerX, centerZ, nether);
        return placed;
    }

    private static void generateHostRock(WorldGenLevel level, int centerX, int centerZ, boolean nether) {
        Block hostRock = nether ? HbmBlocks.STONE_DEPTH_NETHER.get() : Blocks.DEEPSLATE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = level.getMinBuildHeight();
        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                for (int dy = 1; dy < 7; dy++) {
                    int y = minY + dy;
                    if (y >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    boolean legacyStone = state.is(Blocks.STONE)
                            || (!nether && state.is(Blocks.DEEPSLATE));
                    if ((dy < 3 && legacyStone) || state.is(Blocks.BEDROCK)) {
                        level.setBlock(pos, hostRock.defaultBlockState(), SET_FLAGS);
                    }
                }
            }
        }
    }

    private static ItemStack weightedNetherResource(RandomSource random) {
        int glowstoneWeight = Math.max(0, HbmConfig.BEDROCK_ORE_NETHER_GLOWSTONE_WEIGHT.get());
        int phosphorusWeight = Math.max(0, HbmConfig.BEDROCK_ORE_NETHER_PHOSPHORUS_WEIGHT.get());
        int quartzWeight = Math.max(0, HbmConfig.BEDROCK_ORE_NETHER_QUARTZ_WEIGHT.get());
        int totalWeight = glowstoneWeight + phosphorusWeight + quartzWeight;
        if (totalWeight <= 0) {
            return new ItemStack(Items.GLOWSTONE_DUST, 4);
        }
        int roll = random.nextInt(totalWeight);
        if (roll < glowstoneWeight) {
            return new ItemStack(Items.GLOWSTONE_DUST, 4);
        }
        if (roll < glowstoneWeight + phosphorusWeight) {
            return new ItemStack(item("powder_fire"), 4);
        }
        return new ItemStack(Items.QUARTZ, 4);
    }

    private static ClassicOre weightedClassicResource(RandomSource random) {
        List<ClassicOre> ores = classicResources();
        int totalWeight = ores.stream().mapToInt(ore -> HbmConfig.bedrockOreClassicWeight(ore.weightId())).sum();
        if (totalWeight <= 0) {
            return null;
        }
        int roll = random.nextInt(totalWeight);
        for (ClassicOre ore : ores) {
            roll -= HbmConfig.bedrockOreClassicWeight(ore.weightId());
            if (roll < 0) {
                return ore;
            }
        }
        return null;
    }

    private static List<ClassicOre> classicResources() {
        HbmFluidStack sulfuric = new HbmFluidStack(HbmFluids.byName("sulfuric_acid").orElse(HbmFluids.none()), 500);
        HbmFluidStack peroxide = new HbmFluidStack(HbmFluids.byName("peroxide").orElse(HbmFluids.none()), 500);
        return List.of(
                classicOre("iron", LegacyBedrockOreStageItem.Type.IRON, 1, HbmFluidStack.EMPTY),
                classicOre("copper", LegacyBedrockOreStageItem.Type.COPPER, 1, HbmFluidStack.EMPTY),
                classicOre("borax", LegacyBedrockOreStageItem.Type.BORAX, 3, sulfuric),
                classicOre("chlorocalcite", LegacyBedrockOreStageItem.Type.CHLOROCALCITE, 3, sulfuric),
                classicOre("asbestos", LegacyBedrockOreStageItem.Type.ASBESTOS, 2, HbmFluidStack.EMPTY),
                classicOre("niobium", LegacyBedrockOreStageItem.Type.NIOBIUM, 2, peroxide),
                classicOre("neodymium", LegacyBedrockOreStageItem.Type.NEODYMIUM, 3, peroxide),
                classicOre("titanium", LegacyBedrockOreStageItem.Type.TITANIUM, 2, sulfuric),
                classicOre("tungsten", LegacyBedrockOreStageItem.Type.TUNGSTEN, 2, peroxide),
                classicOre("gold", LegacyBedrockOreStageItem.Type.GOLD, 1, HbmFluidStack.EMPTY),
                classicOre("uranium", LegacyBedrockOreStageItem.Type.URANIUM, 4, sulfuric),
                classicOre("thorium", LegacyBedrockOreStageItem.Type.THORIUM232, 4, sulfuric),
                classicOre("fluorite", LegacyBedrockOreStageItem.Type.FLUORITE, 1, HbmFluidStack.EMPTY),
                new ClassicOre("coal", new ItemStack(Items.COAL, 8), HbmFluidStack.EMPTY, 0x202020, 1),
                new ClassicOre("niter", new ItemStack(HbmItems.NITER.get(), 4), peroxide, 0x808080, 2),
                new ClassicOre("redstone", new ItemStack(Items.REDSTONE, 4), HbmFluidStack.EMPTY, 0xD01010, 1),
                new ClassicOre("emerald", new ItemStack(Items.EMERALD, 4), HbmFluidStack.EMPTY, 0x3FDD85, 1),
                new ClassicOre("rare_earth", HbmItems.variantStack(HbmItems.CHUNK_ORE_ITEMS, "rare"), peroxide, 0x8F9999, 2),
                new ClassicOre("bauxite", new ItemStack(HbmBlocks.STONE_RESOURCE_BAUXITE.get(), 2), HbmFluidStack.EMPTY, 0xEF7213, 1)
        );
    }

    private static ClassicOre classicOre(String weightId, LegacyBedrockOreStageItem.Type type, int tier, HbmFluidStack fluid) {
        return new ClassicOre(weightId,
                LegacyBedrockOreStageItem.stackFor(HbmItems.ORE_BEDROCK.get(), type), fluid, type.color(), tier);
    }

    private static int netherResourceColor(ItemStack resource) {
        if (resource.is(HbmItems.BEDROCK_ORE_BASE.get())) {
            return 0xD78A16;
        }
        if (resource.is(Items.GLOWSTONE_DUST)) {
            return 0xF9FF4D;
        }
        if (resource.is(Items.QUARTZ)) {
            return 0xF0EFDD;
        }
        return 0xD7341F;
    }

    private static HbmFluidStack boreFluid(double density) {
        if (density > 1.5D) {
            return new HbmFluidStack(HbmFluids.byName("solvent").orElse(HbmFluids.none()), 2_000);
        }
        if (density > 1.0D) {
            return new HbmFluidStack(HbmFluids.byName("sulfuric_acid").orElse(HbmFluids.none()), 1_000);
        }
        if (density > 0.75D) {
            return new HbmFluidStack(HbmFluids.byName("water").orElse(HbmFluids.none()), 1_000);
        }
        return HbmFluidStack.EMPTY;
    }

    private static int boreTier(double density) {
        if (density > 1.5D) {
            return 4;
        }
        if (density > 1.0D) {
            return 3;
        }
        if (density > 0.75D) {
            return 2;
        }
        return 1;
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("reinhardtshbm", path));
    }

    private record ClassicOre(String weightId, ItemStack stack, HbmFluidStack fluid, int color, int tier) {
    }
}

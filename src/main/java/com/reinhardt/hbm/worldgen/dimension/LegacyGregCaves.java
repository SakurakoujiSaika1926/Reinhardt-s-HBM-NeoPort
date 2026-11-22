package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/**
 * Exact two-stage port of the space branch's {@code MapGenGreg}.
 *
 * <p>Stage one is its inherited 1.7 {@code MapGenCaves}; stage two is the
 * 5x33x5 density field and {@link LegacyNoiseCaveGenerator}.  The source
 * created stage-two noise from MapGenBase's unseeded construction-time
 * Random.  That is inherently unstable in 1.21's parallel, stateless chunk
 * generation, so the only intentional modernisation is deriving that stream
 * from the world seed and profile.  All samplers, dimensions, constants and
 * carve predicates remain the source implementation.</p>
 */
final class LegacyGregCaves {
    private LegacyGregCaves() {
    }

    static void carve(ChunkAccess target, long worldSeed, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource) {
        BlockState stone = stone(profile);
        // MapGenGreg extends MapGenCaves.  Its overridden digBlock uses lava
        // only below source Y=2 (rather than MapGenVanillaCaves' Y=10).
        LegacyVanillaCaves.carve(target, worldSeed, profile, biomeSource, stone,
                Blocks.LAVA.defaultBlockState(), 2);

        // The 1.7 instance random was not seeded before constructing these
        // samplers. Modern terrain generation must be reproducible per seed;
        // retain a separate deterministic stream for every source provider.
        Random random = new Random(worldSeed ^ 0x6A09E667F3BCC909L ^ (long) profile.ordinal() * 0x9E3779B97F4A7C15L);
        LegacyNoiseGeneratorOctaves lower = new LegacyNoiseGeneratorOctaves(random, 16);
        LegacyNoiseGeneratorOctaves upper = new LegacyNoiseGeneratorOctaves(random, 16);
        LegacyNoiseGeneratorOctaves interpolation = new LegacyNoiseGeneratorOctaves(random, 8);
        LegacyNoiseGeneratorOctaves depth = new LegacyNoiseGeneratorOctaves(random, 16);
        LegacyNoiseCaveGenerator caves = new LegacyNoiseCaveGenerator(random);
        carveDensityField(target, profile, biomeSource, lower, upper, interpolation, depth, caves);
    }

    private static void carveDensityField(ChunkAccess target, CelestialTerrainProfile profile, CelestialBiomeSource biomeSource,
                                          LegacyNoiseGeneratorOctaves lower, LegacyNoiseGeneratorOctaves upper,
                                          LegacyNoiseGeneratorOctaves interpolation, LegacyNoiseGeneratorOctaves depth,
                                          LegacyNoiseCaveGenerator caves) {
        ChunkPos pos = target.getPos();
        int chunkX = pos.x;
        int chunkZ = pos.z;
        int cx = chunkX * 4;
        int cz = chunkZ * 4;
        double[] depthNoises = depth.generate(null, cx, 10, cz, 5, 1, 5, 200.0D, 1.0D, 200.0D);
        double[] interpolationNoises = interpolation.generate(null, cx, 0, cz, 5, 33, 5,
                8.555150000000001D, 4.277575000000001D, 8.555150000000001D);
        double[] lowerNoises = lower.generate(null, cx, 0, cz, 5, 33, 5, 684.412D, 684.412D, 684.412D);
        double[] upperNoises = upper.generate(null, cx, 0, cz, 5, 33, 5, 684.412D, 684.412D, 684.412D);
        double[] caveNoise = new double[825];
        float[] weights = new float[25];
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                weights[x + 2 + (z + 2) * 5] = 10.0F / (float) Math.sqrt((float) (x * x + z * z) + 0.2F);
            }
        }

        int noiseIndex = 0;
        int depthIndex = 0;
        for (int gridX = 0; gridX < 5; gridX++) {
            for (int gridZ = 0; gridZ < 5; gridZ++) {
                float scale = 0.0F;
                float terrainDepth = 0.0F;
                float weight = 0.0F;
                double lowestScaledDepth = 0.0D;
                // getBiomesForGeneration(cx - 2, cz - 2, 10, 10) in the
                // source uses noise-grid coordinates directly, not final
                // block coordinates (the latter are multiplied by four only
                // when sampling the density field).
                CelestialBiomeDefinition biome0 = biome(profile, biomeSource, cx + gridX, cz + gridZ);
                for (int neighbourX = -2; neighbourX <= 2; neighbourX++) {
                    for (int neighbourZ = -2; neighbourZ <= 2; neighbourZ++) {
                        CelestialBiomeDefinition biome = biome(profile, biomeSource,
                                cx + gridX + neighbourX, cz + gridZ + neighbourZ);
                        float depthHere = biome.rootHeight();
                        float scaleHere = biome.heightVariation();
                        float currentWeight = weights[neighbourX + 2 + (neighbourZ + 2) * 5] / (depthHere + 2.0F);
                        if (biome.rootHeight() > biome0.rootHeight()) {
                            currentWeight /= 2.0F;
                        }
                        scale += scaleHere * currentWeight;
                        terrainDepth += depthHere * currentWeight;
                        weight += currentWeight;
                        lowestScaledDepth = Math.min(lowestScaledDepth, biome.rootHeight());
                    }
                }
                scale /= weight;
                terrainDepth /= weight;
                scale = scale * 0.9F + 0.1F;
                terrainDepth = (terrainDepth * 4.0F - 1.0F) / 8.0F;
                double depthNoise = depthNoises[depthIndex++] / 8000.0D;
                if (depthNoise < 0.0D) {
                    depthNoise = -depthNoise * 0.3D;
                }
                depthNoise = depthNoise * 3.0D - 2.0D;
                if (depthNoise < 0.0D) {
                    depthNoise /= 2.0D;
                    if (depthNoise < -1.0D) depthNoise = -1.0D;
                    depthNoise /= 1.4D;
                    depthNoise /= 2.0D;
                } else {
                    if (depthNoise > 1.0D) depthNoise = 1.0D;
                    depthNoise /= 8.0D;
                }
                double scaledDepth = terrainDepth + depthNoise * 0.2D;
                scaledDepth = scaledDepth * 8.5D / 8.0D;
                double terrainHeight = 8.5D + scaledDepth * 4.0D;
                int sub = (int) ((56.0D + lowestScaledDepth * 20.0D) / 8.0D);
                for (int gridY = 0; gridY < 33; gridY++) {
                    double falloff = ((double) gridY - terrainHeight) * 12.0D * 128.0D / 256.0D / scale;
                    if (falloff < 0.0D) falloff *= 4.0D;
                    double lowerNoise = lowerNoises[noiseIndex] / 512.0D;
                    double upperNoise = upperNoises[noiseIndex] / 512.0D;
                    double progress = (interpolationNoises[noiseIndex] / 10.0D + 1.0D) / 2.0D;
                    double density = clampLerp(lowerNoise, upperNoise, progress) - falloff;
                    if (gridY > 29) {
                        double fade = (float) (gridY - 29) / 3.0F;
                        density = density * (1.0D - fade) + -10.0D * fade;
                    }
                    double sampled = caves.sample(density, gridY * 8, chunkZ * 16 + gridZ * 4, chunkX * 16 + gridX * 4);
                    caveNoise[noiseIndex++] = clampedLerp(sampled, lowestScaledDepth * -30.0D + 20.0D, (gridY - sub + 2) / 2.0D);
                }
            }
        }

        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        for (int noiseX = 0; noiseX < 4; noiseX++) {
            int x0 = noiseX * 5;
            int x1 = (noiseX + 1) * 5;
            for (int noiseZ = 0; noiseZ < 4; noiseZ++) {
                int x0z0 = (x0 + noiseZ) * 33;
                int x0z1 = (x0 + noiseZ + 1) * 33;
                int x1z0 = (x1 + noiseZ) * 33;
                int x1z1 = (x1 + noiseZ + 1) * 33;
                for (int noiseY = 0; noiseY < 32; noiseY++) {
                    double a = caveNoise[x0z0 + noiseY];
                    double b = caveNoise[x0z1 + noiseY];
                    double c = caveNoise[x1z0 + noiseY];
                    double d = caveNoise[x1z1 + noiseY];
                    double aStep = (caveNoise[x0z0 + noiseY + 1] - a) * 0.125D;
                    double bStep = (caveNoise[x0z1 + noiseY + 1] - b) * 0.125D;
                    double cStep = (caveNoise[x1z0 + noiseY + 1] - c) * 0.125D;
                    double dStep = (caveNoise[x1z1 + noiseY + 1] - d) * 0.125D;
                    for (int pieceY = 0; pieceY < 8; pieceY++) {
                        double z0 = a;
                        double z1 = b;
                        double z0Step = (c - a) * 0.25D;
                        double z1Step = (d - b) * 0.25D;
                        for (int pieceX = 0; pieceX < 4; pieceX++) {
                            double densityStep = (z1 - z0) * 0.25D;
                            double density = z0 - densityStep;
                            int worldX = pos.getMinBlockX() + noiseX * 4 + pieceX;
                            for (int pieceZ = 0; pieceZ < 4; pieceZ++) {
                                density += densityStep;
                                int y = noiseY * 8 + pieceY;
                                if (density < 0.0D && y > 0) {
                                    int worldZ = pos.getMinBlockZ() + noiseZ * 4 + pieceZ;
                                    BlockState state = target.getBlockState(blockPos.set(worldX, y, worldZ));
                                    if (!state.is(Blocks.BEDROCK)) {
                                        target.setBlockState(blockPos.set(worldX, y, worldZ), Blocks.AIR.defaultBlockState(), false);
                                    }
                                }
                            }
                            z0 += z0Step;
                            z1 += z1Step;
                        }
                        a += aStep;
                        b += bStep;
                        c += cStep;
                        d += dStep;
                    }
                }
            }
        }
    }

    private static CelestialBiomeDefinition biome(CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        int index = source == null ? 0 : source.legacyBiomeIndex(x, z);
        CelestialBiomeDefinition[] definitions = CelestialBiomeDefinition.forProfile(profile);
        return definitions[Math.floorMod(index, definitions.length)];
    }

    private static BlockState stone(CelestialTerrainProfile profile) {
        return switch (profile) {
            // MapGenGreg leaves its field at vanilla stone for Mun and Laythe.
            case MUN, LAYTHE -> Blocks.STONE.defaultBlockState();
            case TEKTO -> HbmBlocks.BASALT.get().defaultBlockState();
            case THATMO -> HbmBlocks.SELLAFIELD_SLAKED.get().defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private static double clampLerp(double first, double second, double amount) {
        if (amount < 0.0D) return first;
        if (amount > 1.0D) return second;
        return first + (second - first) * amount;
    }

    private static double clampedLerp(double first, double second, double amount) {
        return clampLerp(first, second, amount);
    }
}

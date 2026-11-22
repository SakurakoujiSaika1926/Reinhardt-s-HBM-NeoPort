package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/**
 * Direct state-buffer port of the space branch's {@code ExperimentalCaveGenerator}.
 *
 * <p>The two Duna generators are intentionally separate.  In the source the
 * large generator only digs the lowlands, while the smaller generator skips
 * them; combining their parameters would materially change both cave density
 * and the lowland/plateau boundary.</p>
 */
final class LegacyExperimentalCaves {
    private static final int RANGE = 8;

    private LegacyExperimentalCaves() {
    }

    static void carveDuna(ChunkAccess chunk, long worldSeed, CelestialBiomeSource biomeSource) {
        if (biomeSource == null) {
            return;
        }
        ChunkPos pos = chunk.getPos();
        boolean lowlands = false;
        boolean other = false;
        // ChunkProviderDuna tests its 16x16 generation-biome array before it
        // invokes either MapGenBase instance.  That array is the coarse layer,
        // not the Voronoi surface layer used by each individual dig call.
        for (int x = 0; x < 16 && !(lowlands && other); x++) {
            for (int z = 0; z < 16; z++) {
                if (biomeSource.legacyBiomeIndex(pos.getMinBlockX() + x, pos.getMinBlockZ() + z) == 1) {
                    lowlands = true;
                } else {
                    other = true;
                }
            }
        }
        if (lowlands) {
            carve(chunk, worldSeed, CelestialTerrainProfile.DUNA, biomeSource,
                    2.0F, 40, 3.0F, 1.0F, 1, false,
                    HbmBlocks.DUNA_COBBLE.get().defaultBlockState(), HbmBlocks.BASALT.get().defaultBlockState());
        }
        if (other) {
            carve(chunk, worldSeed, CelestialTerrainProfile.DUNA, biomeSource,
                    2.0F, 12, 0.12F, 0.1F, 1, true,
                    HbmBlocks.DUNA_ROCK.get().defaultBlockState(), HbmBlocks.DUNA_SANDS.get().defaultBlockState());
        }
    }

    static void carveMoho(ChunkAccess chunk, long worldSeed, CelestialBiomeSource biomeSource) {
        carve(chunk, worldSeed, CelestialTerrainProfile.MOHO, biomeSource,
                1.0F, 52, 5.0F, 1.0F, -1, false,
                HbmBlocks.MOHO_STONE.get().defaultBlockState(), Blocks.LAVA.defaultBlockState());
    }

    private static void carve(ChunkAccess target, long worldSeed, CelestialTerrainProfile profile,
                              CelestialBiomeSource biomeSource, float carvingScale, int depthThreshold,
                              float largeCaveSize, float smallCaveSize, int biomeRestriction, boolean ignoreRestriction,
                              BlockState stone, BlockState lava) {
        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();
        for (int sourceX = targetPos.x - RANGE; sourceX <= targetPos.x + RANGE; sourceX++) {
            for (int sourceZ = targetPos.z - RANGE; sourceZ <= targetPos.z + RANGE; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                generateSource(target, random, sourceX, sourceZ, profile, biomeSource, carvingScale, depthThreshold,
                        largeCaveSize, smallCaveSize, biomeRestriction, ignoreRestriction, stone, lava);
            }
        }
    }

    private static void generateSource(ChunkAccess target, Random random, int sourceX, int sourceZ,
                                       CelestialTerrainProfile profile, CelestialBiomeSource biomeSource,
                                       float carvingScale, int depthThreshold, float largeCaveSize, float smallCaveSize,
                                       int biomeRestriction, boolean ignoreRestriction, BlockState stone, BlockState lava) {
        int count = random.nextInt(random.nextInt(random.nextInt(15) + 1) + 1);
        if (random.nextInt(7) != 0) {
            count = 0;
        }
        for (int index = 0; index < count; index++) {
            double x = sourceX * 16.0D + random.nextInt(16);
            double y = random.nextInt(random.nextInt(120) + 8);
            double z = sourceZ * 16.0D + random.nextInt(16);
            int branches = 1;
            if (random.nextInt(4) == 0) {
                build(target, random.nextLong(), x, y, z, (1.0F + random.nextFloat()) * largeCaveSize,
                        0.0F, 0.0F, -1, -1, 0.5D, profile, biomeSource, carvingScale, depthThreshold,
                        biomeRestriction, ignoreRestriction, stone, lava);
                branches += random.nextInt(4);
            }
            for (int branch = 0; branch < branches; branch++) {
                float yaw = random.nextFloat() * (float) Math.PI * 2.0F;
                float pitch = (random.nextFloat() - 0.5F) * 2.0F / 8.0F;
                float size = random.nextFloat() * 2.0F + random.nextFloat();
                if (random.nextInt(10) == 0) {
                    size *= smallCaveSize * random.nextFloat() * random.nextFloat() * 3.0F + 1.0F;
                }
                build(target, random.nextLong(), x, y, z, size, yaw, pitch, 0, 0, 1.0D,
                        profile, biomeSource, carvingScale, depthThreshold, biomeRestriction, ignoreRestriction,
                        stone, lava);
            }
        }
    }

    private static void build(ChunkAccess target, long seed, double x, double y, double z, float caveSize,
                              float yaw, float pitch, int currentStep, int totalSteps, double caveSizeIncrease,
                              CelestialTerrainProfile profile, CelestialBiomeSource biomeSource,
                              float carvingScale, int depthThreshold, int biomeRestriction, boolean ignoreRestriction,
                              BlockState stone, BlockState lava) {
        ChunkPos chunkPos = target.getPos();
        double centerX = chunkPos.getMinBlockX() + 8.0D;
        double centerZ = chunkPos.getMinBlockZ() + 8.0D;
        float yawVelocity = 0.0F;
        float pitchVelocity = 0.0F;
        Random random = new Random(seed);
        if (totalSteps <= 0) {
            int span = RANGE * 16 - 16;
            totalSteps = span - random.nextInt(span / 4);
        }
        boolean terminal = false;
        if (currentStep == -1) {
            currentStep = totalSteps / 2;
            terminal = true;
        }
        int splitAt = random.nextInt(totalSteps / 2) + totalSteps / 4;
        boolean smoothPitch = random.nextInt(6) == 0;
        PerlinFestival perlin = new PerlinFestival(seed);

        for (; currentStep < totalSteps; currentStep++) {
            double horizontalRadius = 1.5D + Math.sin((double) currentStep * Math.PI / totalSteps) * caveSize;
            double verticalRadius = horizontalRadius * caveSizeIncrease;
            float cosine = (float) Math.cos(pitch);
            float sine = (float) Math.sin(pitch);
            x += Math.cos(yaw) * cosine;
            y += sine;
            z += Math.sin(yaw) * cosine;

            double dynamicScale = 3.0D + Math.sin(currentStep * 4.0D);
            double noiseFactor = perlin.noise(x * dynamicScale, y * dynamicScale, z * dynamicScale);
            if (y < depthThreshold) {
                double widthNoise = perlin.noise(x * 0.1D, y * 0.1D, z * 0.1D);
                double heightNoise = perlin.noise(x * 0.1D, y * 0.2D, z * 0.1D);
                horizontalRadius *= 3.0D + widthNoise;
                verticalRadius *= 2.0D + heightNoise;
                pitch += (float) (noiseFactor * Math.sin(random.nextFloat() * Math.PI));
                yaw += (float) (noiseFactor * Math.sin(random.nextInt() * Math.PI));
            }
            pitch *= smoothPitch ? 0.92F : 0.7F;
            pitch += pitchVelocity * 0.1F;
            yaw += yawVelocity * 0.1F;
            pitchVelocity *= 0.9F;
            yawVelocity *= 0.75F;
            pitchVelocity += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0F;
            yawVelocity += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0F;

            if (!terminal && currentStep == splitAt && caveSize > 1.0F && totalSteps > 0) {
                build(target, random.nextLong(), x, y, z, random.nextFloat() * 0.5F + 0.5F,
                        yaw - (float) Math.PI / 2.0F, pitch / 3.0F, currentStep, totalSteps, 1.0D,
                        profile, biomeSource, carvingScale, depthThreshold, biomeRestriction, ignoreRestriction, stone, lava);
                build(target, random.nextLong(), x, y, z, random.nextFloat() * 0.5F + 0.5F,
                        yaw + (float) Math.PI / 2.0F, pitch / 3.0F, currentStep, totalSteps, 1.0D,
                        profile, biomeSource, carvingScale, depthThreshold, biomeRestriction, ignoreRestriction, stone, lava);
                return;
            }
            if (!terminal && random.nextInt(4) == 0) {
                continue;
            }
            double deltaX = x - centerX;
            double deltaZ = z - centerZ;
            double remaining = totalSteps - currentStep;
            double maximum = caveSize + 18.0F;
            if (deltaX * deltaX + deltaZ * deltaZ - remaining * remaining > maximum * maximum) {
                return;
            }
            if (x < centerX - 16.0D - horizontalRadius * 2.0D || z < centerZ - 16.0D - horizontalRadius * 2.0D
                    || x > centerX + 16.0D + horizontalRadius * 2.0D || z > centerZ + 16.0D + horizontalRadius * 2.0D) {
                continue;
            }

            int minX = Math.max(0, floor(x - horizontalRadius) - chunkPos.getMinBlockX() - 1);
            int maxX = Math.min(16, floor(x + horizontalRadius) - chunkPos.getMinBlockX() + 1);
            int minY = Math.max(1, floor(y - verticalRadius) - 1);
            int maxY = Math.min(248, floor(y + verticalRadius) + 1);
            int minZ = Math.max(0, floor(z - horizontalRadius) - chunkPos.getMinBlockZ() - 1);
            int maxZ = Math.min(16, floor(z + horizontalRadius) - chunkPos.getMinBlockZ() + 1);
            if (containsLiquid(target, chunkPos, minX, maxX, minY, maxY, minZ, maxZ)) {
                continue;
            }

            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int localX = minX; localX < maxX; localX++) {
                double noiseX = perlin.noise((localX + chunkPos.getMinBlockX()) * 0.05D, y * 0.05D, z * 0.05D) * 0.3D;
                double normalizedX = (chunkPos.getMinBlockX() + localX + 0.5D - x) / horizontalRadius + noiseX;
                for (int localZ = minZ; localZ < maxZ; localZ++) {
                    double noiseZ = perlin.noise(x * 0.05D, y * 0.05D, (localZ + chunkPos.getMinBlockZ()) * 0.05D) * 0.3D;
                    double normalizedZ = (chunkPos.getMinBlockZ() + localZ + 0.5D - z) / horizontalRadius + noiseZ;
                    if (normalizedX * normalizedX + normalizedZ * normalizedZ >= 1.0D) {
                        continue;
                    }
                    boolean foundTop = false;
                    for (int sourceY = maxY - 1; sourceY >= minY; sourceY--) {
                        double normalizedY = (sourceY + 0.5D - y) / verticalRadius;
                        if (normalizedY <= -0.7D || (normalizedX * normalizedX + normalizedY * normalizedY + normalizedZ * normalizedZ)
                                * (1.0D + noiseFactor) >= 1.0D) {
                            continue;
                        }
                        int worldX = chunkPos.getMinBlockX() + localX;
                        int worldZ = chunkPos.getMinBlockZ() + localZ;
                        int actualY = sourceY + 1; // Preserve the 1.7 array-index/Y offset.
                        BlockState state = target.getBlockState(pos.set(worldX, actualY, worldZ));
                        if (isTop(state, profile, biomeSource, worldX, worldZ)) {
                            foundTop = true;
                        }
                        double carvingNoise = perlin.noise(x * carvingScale, y * carvingScale, z * carvingScale);
                        double carveNoise = perlin.noise(x * caveSizeIncrease, y * caveSizeIncrease, z * caveSizeIncrease);
                        if ((normalizedX * normalizedX + normalizedY * normalizedY + normalizedZ * normalizedZ) * (1.0D + carveNoise)
                                < 1.0D + carvingNoise
                                && Math.pow(normalizedX, 2.5D) + Math.pow(normalizedZ, 2.2D) < 2.0D) {
                            dig(target, pos, state, worldX, actualY, worldZ, sourceY, foundTop, profile, biomeSource,
                                    biomeRestriction, ignoreRestriction, stone, lava);
                        }
                        // The original generator calls digBlock a second time
                        // unconditionally in this enclosing branch.  Usually
                        // inert after the first call, this is preserved here.
                        dig(target, pos, target.getBlockState(pos.set(worldX, actualY, worldZ)), worldX, actualY, worldZ,
                                sourceY, foundTop, profile, biomeSource, biomeRestriction, ignoreRestriction, stone, lava);
                    }
                }
            }
            if (terminal) {
                break;
            }
        }
    }

    private static void dig(ChunkAccess chunk, BlockPos.MutableBlockPos pos, BlockState state, int x, int actualY, int z,
                            int sourceY, boolean foundTop, CelestialTerrainProfile profile, CelestialBiomeSource source,
                            int restriction, boolean ignoreRestriction, BlockState stone, BlockState lava) {
        int biome = source == null ? 0 : source.legacyDetailBiomeIndex(x, z);
        if (restriction >= 0 && (ignoreRestriction ? biome == restriction : biome != restriction)) {
            return;
        }
        BlockState top = top(profile, biome);
        BlockState filler = filler(profile, biome);
        if (!(state.is(stone.getBlock()) || state.is(top.getBlock()) || state.is(filler.getBlock()) || !state.getFluidState().isEmpty())) {
            return;
        }
        if (sourceY < 10) {
            chunk.setBlockState(pos.set(x, actualY, z), lava, false);
        } else {
            chunk.setBlockState(pos.set(x, actualY, z), Blocks.AIR.defaultBlockState(), false);
            if (foundTop && chunk.getBlockState(pos.set(x, actualY - 1, z)).is(filler.getBlock())) {
                chunk.setBlockState(pos.set(x, actualY - 1, z), top, false);
            }
        }
    }

    private static boolean containsLiquid(ChunkAccess chunk, ChunkPos pos, int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        for (int localX = minX; localX < maxX; localX++) {
            for (int localZ = minZ; localZ < maxZ; localZ++) {
                for (int y = maxY + 1; y >= minY - 1; y--) {
                    if (!chunk.getBlockState(blockPos.set(pos.getMinBlockX() + localX, y, pos.getMinBlockZ() + localZ)).getFluidState().isEmpty()) {
                        return true;
                    }
                    if (y != minY - 1 && localX != minX && localX != maxX - 1 && localZ != minZ && localZ != maxZ - 1) {
                        y = minY;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isTop(BlockState state, CelestialTerrainProfile profile, CelestialBiomeSource source, int x, int z) {
        int biome = source == null ? 0 : source.legacyDetailBiomeIndex(x, z);
        return state.is(top(profile, biome).getBlock());
    }

    private static BlockState top(CelestialTerrainProfile profile, int biome) {
        if (profile == CelestialTerrainProfile.DUNA && (biome == 2 || biome == 4)) {
            return Blocks.SNOW_BLOCK.defaultBlockState();
        }
        if (profile == CelestialTerrainProfile.MOHO && biome == 1) {
            return HbmBlocks.BASALT.get().defaultBlockState();
        }
        return profile == CelestialTerrainProfile.DUNA
                ? HbmBlocks.DUNA_SANDS.get().defaultBlockState()
                : HbmBlocks.MOHO_REGOLITH.get().defaultBlockState();
    }

    private static BlockState filler(CelestialTerrainProfile profile, int biome) {
        if (profile == CelestialTerrainProfile.DUNA) {
            if (biome == 0) {
                return HbmBlocks.DUNA_SANDS.get().defaultBlockState();
            }
            if (biome == 2 || biome == 4) {
                return Blocks.SNOW_BLOCK.defaultBlockState();
            }
            return HbmBlocks.DUNA_ROCK.get().defaultBlockState();
        }
        return biome == 1 ? HbmBlocks.BASALT.get().defaultBlockState() : HbmBlocks.MOHO_REGOLITH.get().defaultBlockState();
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    /** Literal {@code PerlinFestival}, kept local to its sole generator. */
    private static final class PerlinFestival {
        private final int[] permutation = new int[512];

        private PerlinFestival(long seed) {
            Random random = new Random(seed);
            for (int index = 0; index < 256; index++) {
                permutation[index] = index;
            }
            for (int index = 255; index > 0; index--) {
                int swap = random.nextInt(index + 1);
                int value = permutation[swap];
                permutation[swap] = permutation[index];
                permutation[index] = value;
            }
            for (int index = 0; index < 256; index++) {
                permutation[index + 256] = permutation[index];
            }
        }

        private double noise(double x, double y, double z) {
            int x0 = floor(x) & 255;
            int y0 = floor(y) & 255;
            int z0 = floor(z) & 255;
            x -= Math.floor(x);
            y -= Math.floor(y);
            z -= Math.floor(z);
            double u = fade(x);
            double v = fade(y);
            double w = fade(z);
            int a = permutation[x0] + y0;
            int aa = permutation[a] + z0;
            int ab = permutation[a + 1] + z0;
            int b = permutation[x0 + 1] + y0;
            int ba = permutation[b] + z0;
            int bb = permutation[b + 1] + z0;
            return lerp(w, lerp(v, lerp(u, grad(permutation[aa], x, y, z), grad(permutation[ba], x - 1, y, z)),
                            lerp(u, grad(permutation[ab], x, y - 1, z), grad(permutation[bb], x - 1, y - 1, z))),
                    lerp(v, lerp(u, grad(permutation[aa + 1], x, y, z - 1), grad(permutation[ba + 1], x - 1, y, z - 1)),
                            lerp(u, grad(permutation[ab + 1], x, y - 1, z - 1), grad(permutation[bb + 1], x - 1, y - 1, z - 1))));
        }

        private static double fade(double value) { return value * value * value * (value * (value * 6.0D - 15.0D) + 10.0D); }
        private static double lerp(double amount, double a, double b) { return a + amount * (b - a); }
        private static double grad(int hash, double x, double y, double z) {
            int h = hash & 15;
            double u = h < 8 ? x : y;
            double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
            return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
        }
    }
}

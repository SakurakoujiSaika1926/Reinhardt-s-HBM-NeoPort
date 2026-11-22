package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.block.CelestialOreBlock;
import com.reinhardt.hbm.block.DeadPlantBlock;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/**
 * Literal primer-buffer port of the space branch's {@code MapGenBubble}.
 *
 * <p>This is deliberately not a placed feature.  The source generator was a
 * {@code MapGenBaseMeta}: it visited candidate source chunks around the
 * target primer with its own Java {@link Random} stream, then wrote both the
 * oblate reservoir and its surface scar before Forge decoration ran.</p>
 */
final class LegacyCelestialBubbles {
    private static final int FREQUENCY = 100;
    private static final int MIN_SIZE = 8;
    private static final int MAX_SIZE = 16;
    private static final int RANGE = MAX_SIZE / 8 + 1;
    private static final int MIN_Y = 15;
    private static final int Y_RANGE = 25;

    private LegacyCelestialBubbles() {
    }

    static void carve(ChunkAccess target, long worldSeed, CelestialTerrainProfile profile) {
        Reservoir reservoir = Reservoir.forProfile(profile);
        if (reservoir == null) {
            return;
        }

        Random seeder = new Random(worldSeed);
        long xMultiplier = seeder.nextLong();
        long zMultiplier = seeder.nextLong();
        ChunkPos targetPos = target.getPos();
        Random random = new Random();
        for (int sourceX = targetPos.x - RANGE; sourceX <= targetPos.x + RANGE; sourceX++) {
            for (int sourceZ = targetPos.z - RANGE; sourceZ <= targetPos.z + RANGE; sourceZ++) {
                random.setSeed((long) sourceX * xMultiplier ^ (long) sourceZ * zMultiplier ^ worldSeed);
                carveSource(target, random, sourceX, sourceZ, reservoir);
            }
        }
    }

    private static void carveSource(ChunkAccess target, Random random, int sourceX, int sourceZ, Reservoir reservoir) {
        // All seven space-provider bubbles default to one selected source
        // chunk per 100. Tekto had its own WorldConfig setting in 1.7.10.
        // None of these old biomes has the hot-and-dry climate branch.
        int frequency = reservoir.tekto ? HbmConfig.TEKTO_OIL_DEPOSIT_SPAWN_RATE.get() : FREQUENCY;
        if (frequency <= 0 || random.nextInt(frequency) != frequency - 1) {
            return;
        }

        ChunkPos targetPos = target.getPos();
        // These intentionally retain the source's coordinate signs.  The
        // original MapGenBubble works in target-primer-local coordinates.
        int centerX = (targetPos.x - sourceX) * 16 + random.nextInt(16);
        int centerZ = (targetPos.z - sourceZ) * 16 + random.nextInt(16);
        int centerY = random.nextInt(Y_RANGE) + MIN_Y;
        double radius = random.nextInt(MAX_SIZE - MIN_SIZE) + MIN_SIZE;
        double radiusSqr = radius * radius / 2.0D;
        int yMin = Math.max(1, floor(centerY - radius));
        int yMax = Math.min(127, ceil(centerY + radius));

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int localX = 15; localX >= 0; localX--) {
            for (int localZ = 15; localZ >= 0; localZ--) {
                for (int y = yMin; y < yMax; y++) {
                    int worldX = targetPos.getMinBlockX() + localX;
                    int worldZ = targetPos.getMinBlockZ() + localZ;
                    if (!target.getBlockState(pos.set(worldX, y, worldZ)).is(reservoir.replace.getBlock())) {
                        continue;
                    }

                    int x = centerX + localX;
                    int z = centerZ + localZ;
                    int yOffset = centerY - y;
                    double distanceSqr = x * (double) x + z * (double) z + yOffset * (double) yOffset * 3.0D;
                    if (distanceSqr < radiusSqr) {
                        target.setBlockState(pos, reservoir.full, false);
                    }
                }
            }
        }

        // The source makes this always-true roll.  Keep the nextInt(1) call:
        // Java Random advances even for a unit bound, which is observable in
        // the subsequent Gaussian surface pattern.
        if (random.nextInt(1) == 0) {
            addSurfaceSpot(target, random, centerX, centerZ);
        }
    }

    /** Literal {@code MapGenBubble.addSurfaceSpot}, including its old 0..127 scan. */
    private static void addSurfaceSpot(ChunkAccess target, Random random, int centerX, int centerZ) {
        ChunkPos targetPos = target.getPos();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final int spotCount = 150;
        final int spotWidth = 7;

        for (int index = 0; index < spotCount; index++) {
            int offsetX = (int) (random.nextGaussian() * spotWidth);
            int offsetZ = (int) (random.nextGaussian() * spotWidth);
            int localX = offsetX - centerX;
            int localZ = offsetZ - centerZ;
            if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16) {
                continue;
            }

            int worldX = targetPos.getMinBlockX() + localX;
            int worldZ = targetPos.getMinBlockZ() + localZ;
            for (int y = 127; y >= 4; y--) {
                pos.set(worldX, y, worldZ);
                if (!target.getBlockState(pos).canOcclude()) {
                    continue;
                }

                for (int offsetY = 1; offsetY > -3; offsetY--) {
                    pos.set(worldX, y + offsetY, worldZ);
                    BlockState state = target.getBlockState(pos);
                    int distanceSqr = offsetX * offsetX + offsetZ * offsetZ;
                    boolean inner = distanceSqr < (spotWidth / 2) * (spotWidth / 2);
                    if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)) {
                        target.setBlockState(pos, (inner ? HbmBlocks.DIRT_OILY : HbmBlocks.DIRT_DEAD).get().defaultBlockState(), false);
                        if (!inner && offsetY == 0 && random.nextInt(20) == 0) {
                            target.setBlockState(pos.set(worldX, y + 1, worldZ), deadPlant(random), false);
                        }
                        break;
                    }
                    if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(HbmBlocks.ORE_OIL_SAND.get())) {
                        target.setBlockState(pos, state.is(Blocks.RED_SAND)
                                ? HbmBlocks.SAND_DIRTY_RED.get().defaultBlockState()
                                : HbmBlocks.SAND_DIRTY.get().defaultBlockState(), false);
                        break;
                    }
                    if (state.is(Blocks.STONE)) {
                        target.setBlockState(pos, HbmBlocks.STONE_CRACKED.get().defaultBlockState(), false);
                        break;
                    }
                }
                break;
            }
        }

        // ForgeDirection indices 1..5 in the source are UP, NORTH, SOUTH,
        // WEST and EAST.  UP deliberately keeps the X/Z centre unchanged.
        int[] stepX = {0, 0, 0, -1, 1};
        int[] stepZ = {0, -1, 1, 0, 0};
        for (int direction = 0; direction < stepX.length; direction++) {
            int localX = stepX[direction] - centerX;
            int localZ = stepZ[direction] - centerZ;
            if (localX < 0 || localX >= 16 || localZ < 0 || localZ >= 16) {
                continue;
            }

            int worldX = targetPos.getMinBlockX() + localX;
            int worldZ = targetPos.getMinBlockZ() + localZ;
            int solids = 0;
            for (int y = 127; y >= 0; y--) {
                pos.set(worldX, y, worldZ);
                BlockState state = target.getBlockState(pos);
                if (state.isAir()) {
                    continue;
                }
                if (!state.getFluidState().isEmpty()) {
                    break;
                }
                if (!state.canOcclude()) {
                    continue;
                }

                solids++;
                if (direction > 0) {
                    target.setBlockState(pos, HbmBlocks.STONE_CRACKED.get().defaultBlockState(), false);
                    if (solids >= 4) {
                        break;
                    }
                } else {
                    if (solids < 3) {
                        target.setBlockState(pos, Blocks.AIR.defaultBlockState(), false);
                    } else if (solids == 3) {
                        target.setBlockState(pos, HbmBlocks.OIL_SPILL.get().defaultBlockState(), false);
                    } else if (solids < 7) {
                        target.setBlockState(pos, HbmBlocks.STONE_CRACKED.get().defaultBlockState(), false);
                    } else {
                        break;
                    }
                }
            }
        }
    }

    private static BlockState deadPlant(Random random) {
        // Source EnumDeadPlantType order: GENERIC, GRASS, FLOWER, BIGFLOWER,
        // FERN.  The flattened enum's order is intentionally different.
        DeadPlantBlock.Kind kind = switch (random.nextInt(5)) {
            case 0 -> DeadPlantBlock.Kind.GENERIC;
            case 1 -> DeadPlantBlock.Kind.GRASS;
            case 2 -> DeadPlantBlock.Kind.FLOWER;
            case 3 -> DeadPlantBlock.Kind.BIG_FLOWER;
            default -> DeadPlantBlock.Kind.FERN;
        };
        return HbmBlocks.PLANT_DEAD.get().defaultBlockState().setValue(DeadPlantBlock.KIND, kind);
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static int ceil(double value) {
        return (int) Math.ceil(value);
    }

    private record Reservoir(BlockState full, BlockState replace, boolean tekto) {
        private static Reservoir forProfile(CelestialTerrainProfile profile) {
            return switch (profile) {
                case MUN -> celestial(HbmBlocks.ORE_BRINE.get().defaultBlockState(), CelestialOreBlock.HostRock.MUN,
                        HbmBlocks.MOON_ROCK.get().defaultBlockState());
                case DUNA -> new Reservoir(HbmBlocks.ORE_OIL.get().defaultBlockState(), HbmBlocks.DUNA_ROCK.get().defaultBlockState(), false);
                case IKE -> celestial(HbmBlocks.ORE_BRINE.get().defaultBlockState(), CelestialOreBlock.HostRock.IKE,
                        HbmBlocks.IKE_STONE.get().defaultBlockState());
                case EVE -> celestial(HbmBlocks.ORE_GAS.get().defaultBlockState(), CelestialOreBlock.HostRock.EVE,
                        HbmBlocks.EVE_ROCK.get().defaultBlockState());
                case MINMUS -> celestial(HbmBlocks.ORE_BRINE.get().defaultBlockState(), CelestialOreBlock.HostRock.MINMUS,
                        HbmBlocks.MINMUS_STONE.get().defaultBlockState());
                case LAYTHE -> new Reservoir(HbmBlocks.ORE_OIL.get().defaultBlockState(), Blocks.STONE.defaultBlockState(), false);
                case TEKTO -> tekto(HbmBlocks.ORE_TEKTO.get().defaultBlockState(), CelestialOreBlock.HostRock.TEKTO,
                        HbmBlocks.BASALT.get().defaultBlockState());
                default -> null;
            };
        }

        private static Reservoir celestial(BlockState full, CelestialOreBlock.HostRock host, BlockState replace) {
            return new Reservoir(CelestialOreBlock.withHostRock(full, host), replace, false);
        }

        private static Reservoir tekto(BlockState full, CelestialOreBlock.HostRock host, BlockState replace) {
            return new Reservoir(CelestialOreBlock.withHostRock(full, host), replace, true);
        }
    }
}

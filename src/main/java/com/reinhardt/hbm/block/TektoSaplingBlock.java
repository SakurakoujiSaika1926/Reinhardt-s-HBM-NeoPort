package com.reinhardt.hbm.block;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.item.LegacyVariantBlockItem;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The vinyl/PVC saplings and their source TTree growth geometry. */
public final class TektoSaplingBlock extends BushBlock implements BonemealableBlock {
    private static final MapCodec<TektoSaplingBlock> CODEC = simpleCodec(TektoSaplingBlock::new);
    public enum Type implements StringRepresentable {
        VINYL("vinyl"), PVC("pvc");

        private final String name;

        Type(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final EnumProperty<Type> TYPE = EnumProperty.create("type", Type.class);
    private static final VoxelShape SHAPE = box(2.0D, 0.0D, 2.0D, 14.0D, 13.0D, 14.0D);

    public TektoSaplingBlock(Properties properties) {
        super(properties.randomTicks());
        registerDefaultState(stateDefinition.any().setValue(TYPE, Type.VINYL));
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return TektoPlantBlock.isTektoSoil(state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return TektoPlantBlock.isTektoSoil(level.getBlockState(pos.below()));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) >= 9 && random.nextInt(7) == 0) {
            grow(level, random, pos, state);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return state.canSurvive(level, pos);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        grow(level, random, pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        if (this.asItem() instanceof LegacyVariantBlockItem item) {
            return LegacyVariantBlockItem.stackFor(item, state.getValue(TYPE) == Type.VINYL ? 0 : 1);
        }
        return super.getCloneItemStack(level, pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TYPE);
    }

    private static void grow(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        Type type = state.getValue(TYPE);
        int height = type == Type.VINYL ? 5 + random.nextInt(4) : 7 + random.nextInt(5);
        int radius = type == Type.VINYL ? 3 : 4;
        int radiusY = type == Type.VINYL ? 2 : 3;
        int bulbY = pos.getY() + height - 2;
        if (pos.getY() < level.getMinBuildHeight() + 1
                || pos.getY() + height + radiusY + 1 >= level.getMaxBuildHeight()) {
            return;
        }

        // The source removes the sapling only after selecting its generator,
        // then restores it if generation cannot fit.  Check first so a failed
        // bonemeal never consumes the state.
        for (int y = 0; y < height; y++) {
            if (!level.getBlockState(pos.above(y)).canBeReplaced()
                    && !level.getBlockState(pos.above(y)).is(HbmBlocks.SAPLING_PVC.get())) {
                return;
            }
        }
        level.removeBlock(pos, false);
        BlockState log = (type == Type.VINYL ? HbmBlocks.VINYL_LOG : HbmBlocks.PVC_LOG).get().defaultBlockState();
        BlockState leaves = (type == Type.VINYL ? HbmBlocks.PET_LEAVES : HbmBlocks.RUBBER_LEAVES).get().defaultBlockState();
        for (int y = 0; y < height; y++) {
            level.setBlock(pos.above(y), log, Block.UPDATE_CLIENTS);
        }
        for (int dy = -radiusY; dy <= radiusY; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double normalized = (double) dx * dx / (radius * radius)
                            + (double) dy * dy / (radiusY * radiusY)
                            + (double) dz * dz / (radius * radius);
                    BlockPos leafPos = new BlockPos(pos.getX() + dx, bulbY + dy, pos.getZ() + dz);
                    if (normalized <= 1.0D && level.getBlockState(leafPos).isAir()) {
                        level.setBlock(leafPos, leaves, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }
}

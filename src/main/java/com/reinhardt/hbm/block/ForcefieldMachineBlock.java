package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.ForcefieldMachineBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** 1.7.10 {@code MachineForceField}: the spherical entity barrier emitter. */
public final class ForcefieldMachineBlock extends LegacyMachineBlock implements EntityBlock {
    public ForcefieldMachineBlock(BlockBehaviour.Properties properties, Footprint footprint, VoxelShape coreShape) {
        super(properties, footprint, coreShape, ForcefieldMachineBlock::mapOffset);
    }

    private static BlockPos mapOffset(Direction facing, BlockPos offset) {
        int x = offset.getX();
        int y = offset.getY();
        int z = offset.getZ();
        return switch (facing) {
            case SOUTH -> new BlockPos(x, y, z);
            case EAST -> new BlockPos(z, y, -x);
            case NORTH -> new BlockPos(-x, y, -z);
            case WEST -> new BlockPos(-z, y, x);
            case UP, DOWN -> throw new IllegalArgumentException("Forcefield facing must be horizontal: " + facing);
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockState state = this.defaultBlockState().setValue(FACING, facing);
        return this.canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? state : null;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.getRotation(state.getValue(FACING)).rotate(state.getValue(FACING)));
    }

    private static final DustParticleOptions FORCEFIELD_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.0F, 0.0F), 1.0F);

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof ForcefieldMachineBlockEntity forcefield)) {
            return;
        }
        if (forcefield.forcefieldCooldown() > 0) {
            for (int i = 0; i < 4; i++) {
                level.addParticle(ParticleTypes.SMOKE,
                        pos.getX() + random.nextFloat(), pos.getY() + 2.0D,
                        pos.getZ() + random.nextFloat(), 0.0D, 0.0D, 0.0D);
            }
        } else if (forcefield.forcefieldRenderable()) {
            for (int i = 0; i < 4; i++) {
                level.addParticle(forcefield.forcefieldColor() == 0xFF0000 ? ParticleTypes.LAVA : FORCEFIELD_DUST,
                        pos.getX() + random.nextFloat(), pos.getY() + 2.0D,
                        pos.getZ() + random.nextFloat(), 0.0D, 0.0D, 0.0D);
            }
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ForcefieldMachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                BlockEntityType<T> type) {
        if (type != HbmBlockEntities.FORCEFIELD_MACHINE.get() || level.isClientSide) {
            return null;
        }
        return (tickerLevel, tickerPos, tickerState, blockEntity) ->
                ForcefieldMachineBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (ForcefieldMachineBlockEntity) blockEntity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof ForcefieldMachineBlockEntity forcefield) {
            if (!level.isClientSide) {
                player.openMenu((MenuProvider) forcefield);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }
}

package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.RadarMachineBlockEntity;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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

/** 1.7.10 {@code MachineRadar} and {@code MachineRadarLarge}. */
public final class RadarMachineBlock extends LegacyMachineBlock implements EntityBlock {
    private final boolean large;

    public RadarMachineBlock(BlockBehaviour.Properties properties, Footprint footprint, VoxelShape coreShape,
                             boolean large) {
        super(properties, footprint, coreShape, RadarMachineBlock::mapOffset);
        this.large = large;
    }

    public boolean isLarge() {
        return this.large;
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
            case UP, DOWN -> throw new IllegalArgumentException("Radar facing must be horizontal: " + facing);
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

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RadarMachineBlockEntity(pos, state, this.large);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                BlockEntityType<T> type) {
        BlockEntityType<?> expected = this.large
                ? HbmBlockEntities.RADAR_LARGE_MACHINE.get()
                : HbmBlockEntities.RADAR_MACHINE.get();
        if (type != expected) {
            return null;
        }
        // The client half spins the dish; the server half scans.
        return (tickerLevel, tickerPos, tickerState, blockEntity) ->
                RadarMachineBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (RadarMachineBlockEntity) blockEntity);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof RadarMachineBlockEntity radar ? radar.radarRedPower() : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof RadarMachineBlockEntity radar)) {
            return InteractionResult.PASS;
        }
        if (pos.getY() < HbmConfig.RADAR_ALTITUDE.get()) {
            if (level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.reinhardtshbm.radar.altitude")
                        .withStyle(ChatFormatting.RED), false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            player.openMenu((MenuProvider) radar);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

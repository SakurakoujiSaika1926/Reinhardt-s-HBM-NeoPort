package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import com.reinhardt.hbm.item.TransporterLinkerItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmChunkTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Literal footprint of 1.7.10 {@code BlockTransporterRocket}.
 *
 * <p>The old three {@code fillSpace} calls collapse to one complete
 * 4×2×3 platform around the controller.  Its six legacy {@code makeExtra}
 * cells are retained separately by {@link TransporterRocketBlockEntity};
 * they are the only fluid-capability positions.</p>
 */
public final class TransporterRocketBlock extends LargeMachineBlock implements EntityBlock {
    public static final Footprint FOOTPRINT = Footprint.box(-1, 2, 0, 1, -1, 1);

    public TransporterRocketBlock(Properties properties) {
        super(properties, FOOTPRINT, TransporterRocketBlock::mapAuthoredOffset);
    }

    /** Forge's old south-authored multiblock rotation convention. */
    public static BlockPos mapAuthoredOffset(Direction facing, BlockPos offset) {
        return switch (facing) {
            case SOUTH -> offset;
            case EAST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            case NORTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case UP, DOWN -> throw new IllegalArgumentException("Transporter rocket requires a horizontal facing: " + facing);
        };
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransporterRocketBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != HbmBlockEntities.TRANSPORTER_ROCKET.get()) {
            return null;
        }
        return (tickerLevel, tickerPos, tickerState, entity) -> TransporterRocketBlockEntity.tick(
                tickerLevel, tickerPos, tickerState, (TransporterRocketBlockEntity) entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player.isCrouching()) return InteractionResult.PASS;
        if (level.getBlockEntity(pos) instanceof MenuProvider provider && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(provider, buffer -> buffer.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.getItem() instanceof TransporterLinkerItem linker) {
            return switch (linker.useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hitResult))) {
                case SUCCESS, CONSUME, CONSUME_PARTIAL -> ItemInteractionResult.sidedSuccess(level.isClientSide);
                case FAIL -> ItemInteractionResult.FAIL;
                case PASS -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
                default -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            };
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            // Legacy BlockTransporterRocket forced its controller chunk at
            // placement and released it only when that controller was broken.
            HbmChunkTickets.TRANSPORTER_ROCKETS.forceChunk(
                    serverLevel, pos, pos.getX() >> 4, pos.getZ() >> 4, true, true);
            TransporterRocketBlockEntity.invalidatePorts(level, pos, state);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        boolean removed = !state.is(newState.getBlock());
        if (removed && !level.isClientSide && level.getBlockEntity(pos) instanceof TransporterRocketBlockEntity transporter) {
            transporter.unlinkTransporter();
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                HbmChunkTickets.TRANSPORTER_ROCKETS.forceChunk(
                        serverLevel, pos, pos.getX() >> 4, pos.getZ() >> 4, false, true);
            }
            TransporterRocketBlockEntity.invalidatePorts(level, pos, state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        Direction facing = state.getValue(FACING);
        Direction rotated = switch (rotation) {
            case NONE -> facing;
            case CLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.EAST;
                case EAST -> Direction.SOUTH;
                case SOUTH -> Direction.WEST;
                case WEST -> Direction.NORTH;
                default -> throw new IllegalStateException("Transporter rocket has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("Transporter rocket has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("Transporter rocket has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, rotated);
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        Direction facing = state.getValue(FACING);
        Direction mirrored = switch (mirror) {
            case NONE -> facing;
            case LEFT_RIGHT -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST, WEST -> facing;
                default -> throw new IllegalStateException("Transporter rocket has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("Transporter rocket has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

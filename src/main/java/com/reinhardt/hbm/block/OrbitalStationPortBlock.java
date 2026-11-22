package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;

/**
 * Exact 1.7.10 BlockOrbitalStation footprint: getDimensions returned
 * {1, 0, 2, 2, 2, 2}, i.e. the complete 5x2x5 docking-port volume.
 */
public final class OrbitalStationPortBlock extends LargeMachineBlock implements EntityBlock {
    private static final Footprint FOOTPRINT = exactLegacyFootprint();
    private final Kind kind;

    public OrbitalStationPortBlock(Properties properties, Kind kind) {
        super(properties, FOOTPRINT, Shapes.block(), OrbitalStationPortBlock::mapOffset);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (kind == Kind.MAIN || !canPlaceMachineFootprintAt(
                context.getLevel(), context.getClickedPos(), context.getHorizontalDirection(), context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrbitalStationPortBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (type != HbmBlockEntities.ORBITAL_STATION_PORT.get()) {
            return null;
        }
        return (tickerLevel, tickerPos, tickerState, entity) ->
                OrbitalStationPortBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (OrbitalStationPortBlockEntity) entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof OrbitalStationPortBlockEntity port) {
            port.activateEmptyHand(player);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof OrbitalStationPortBlockEntity port) {
            port.activateHeldItem(player, stack);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Exact source check: the outer ring of the 5×2 shell stays usable for placement. */
    boolean acceptsActivation(BlockPos core, BlockPos hit) {
        return Math.abs(core.getX() - hit.getX()) < 2 && Math.abs(core.getZ() - hit.getZ()) < 2;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player,
                                       net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return kind == Kind.MAIN ? 0.0F : super.getDestroyProgress(state, player, level, pos);
    }

    public static void spawnMainPort(ServerLevel level, BlockPos pos) {
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) {
            throw new IllegalArgumentException("Orbital station roots can only be spawned in orbit");
        }
        if (!level.getBlockState(pos).isAir()) {
            return;
        }
        OrbitalStationPortBlock block = (OrbitalStationPortBlock) com.reinhardt.hbm.registry.HbmBlocks.ORBITAL_STATION.get();
        BlockState state = block.defaultBlockState().setValue(FACING, net.minecraft.core.Direction.NORTH);
        for (BlockPos occupied : block.machineOccupiedPositions(pos, net.minecraft.core.Direction.NORTH)) {
            if (!level.getBlockState(occupied).isAir()) {
                throw new IllegalStateException("Cannot place legacy orbital-station root at " + pos
                        + ": occupied at " + occupied);
            }
        }
        level.setBlock(pos, state, UPDATE_ALL);
        block.placeDummies(level, pos, net.minecraft.core.Direction.NORTH, FOOTPRINT, OrbitalStationPortBlock::mapOffset);
    }

    private static BlockPos mapOffset(net.minecraft.core.Direction facing, BlockPos offset) {
        // The port is symmetrical, but the legacy block did persist four
        // facings. Keep an explicit orientation mapping for save compatibility.
        return switch (facing) {
            case NORTH -> offset;
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            case UP, DOWN -> throw new IllegalArgumentException("Orbital station port requires horizontal facing");
        };
    }

    private static Footprint exactLegacyFootprint() {
        LinkedHashSet<BlockPos> positions = new LinkedHashSet<>();
        for (int y = 0; y <= 1; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    positions.add(new BlockPos(x, y, z));
                }
            }
        }
        return new Footprint(java.util.List.copyOf(positions));
    }

    public enum Kind { MAIN, PORT }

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
                default -> throw new IllegalStateException("Orbital station port has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("Orbital station port has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("Orbital station port has non-horizontal facing: " + facing);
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
                default -> throw new IllegalStateException("Orbital station port has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("Orbital station port has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

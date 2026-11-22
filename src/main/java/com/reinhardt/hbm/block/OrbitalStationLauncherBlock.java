package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.OrbitalStationLauncherBlockEntity;
import com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

/** Source {@code BlockOrbitalStationLauncher}: a 5×2×5 orbit-only assembly/docking port. */
public final class OrbitalStationLauncherBlock extends LargeMachineBlock implements EntityBlock {
    private static final Footprint FOOTPRINT = footprint();

    public OrbitalStationLauncherBlock(Properties properties) {
        super(properties, FOOTPRINT, Shapes.block(), OrbitalStationLauncherBlock::mapOffset);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), context.getHorizontalDirection(), context)
                ? defaultBlockState().setValue(FACING, context.getHorizontalDirection()) : null;
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new OrbitalStationLauncherBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != HbmBlockEntities.ORBITAL_STATION_LAUNCHER.get()) return null;
        return (tickerLevel, tickerPos, tickerState, entity) ->
                OrbitalStationLauncherBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (OrbitalStationLauncherBlockEntity) entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return activate(level, pos, player);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        InteractionResult result = activate(level, pos, player);
        return result.consumesAction() ? (level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static InteractionResult activate(Level level, BlockPos pos, Player player) {
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof OrbitalStationLauncherBlockEntity launcher)) return InteractionResult.PASS;
        if (launcher.hasDockedRocket()) {
            launcher.enterCapsule(player);
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(launcher, buffer -> buffer.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof OrbitalStationLauncherBlockEntity launcher) {
            for (int slot = 0; slot < launcher.getContainerSize(); slot++) {
                ItemStack stack = launcher.getItem(slot);
                if (!stack.isEmpty()) popResource(level, pos, stack.copy());
            }
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }

    /** Same central activation strip used by the old launcher and docking port. */
    boolean acceptsActivation(BlockPos core, BlockPos hit) {
        return Math.abs(core.getX() - hit.getX()) < 2 && Math.abs(core.getZ() - hit.getZ()) < 2;
    }

    private static Footprint footprint() {
        LinkedHashSet<BlockPos> result = new LinkedHashSet<>();
        for (int y = 0; y <= 1; y++) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) result.add(new BlockPos(x, y, z));
        return new Footprint(java.util.List.copyOf(result));
    }

    private static BlockPos mapOffset(net.minecraft.core.Direction facing, BlockPos offset) {
        return switch (facing) {
            case NORTH -> offset;
            case EAST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case SOUTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            case UP, DOWN -> throw new IllegalArgumentException("Orbital station launcher requires horizontal facing");
        };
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
                default -> throw new IllegalStateException("Orbital station launcher has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("Orbital station launcher has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("Orbital station launcher has non-horizontal facing: " + facing);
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
                default -> throw new IllegalStateException("Orbital station launcher has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("Orbital station launcher has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

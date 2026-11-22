package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.DysonLauncherBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;

/** Literal irregular footprint and interaction surface of MachineDysonLauncher. */
public final class DysonLauncherBlock extends LargeMachineBlock implements EntityBlock {
    public static final Footprint FOOTPRINT = footprint();

    public DysonLauncherBlock(Properties properties) {
        super(properties, FOOTPRINT, DysonLauncherBlock::mapAuthoredOffset);
    }

    private static Footprint footprint() {
        LinkedHashSet<BlockPos> cells = new LinkedHashSet<>();
        // Exact MachineDysonLauncher#fillSpace calls, authored for SOUTH.
        LegacyMultiblockFootprints.addBox(cells, 6, 14, 6, 0, 14, 1, 0, 6, -5);
        LegacyMultiblockFootprints.addBox(cells, 6, 14, 6, 0, 14, 1, 0, -5, 6);
        LegacyMultiblockFootprints.addBox(cells, 2, 7, 2, 2, 0, 0, 3, 2, 2);
        LegacyMultiblockFootprints.addBox(cells, 1, 6, 1, 2, 0, 0, 3, 3, 3);
        LegacyMultiblockFootprints.addBox(cells, 0, 5, 0, 2, 0, 0, 3, 3, 3);
        LegacyMultiblockFootprints.addBox(cells, -1, 4, -1, 2, 0, 0, 3, 3, 3);
        LegacyMultiblockFootprints.addBox(cells, -2, 3, -2, 2, 0, 0, 3, 2, 2);
        LegacyMultiblockFootprints.addBox(cells, 6, 14, 6, 2, 0, 0, 0, 3, 3);
        LegacyMultiblockFootprints.addBox(cells, 6, 14, 6, 0, 0, 0, 2, 3, 3);
        LegacyMultiblockFootprints.addBox(cells, 5, 13, 5, 2, 0, 0, 2, 10, 5);
        LegacyMultiblockFootprints.addBox(cells, 4, 12, 4, 2, 0, 0, 2, 10, 7);
        LegacyMultiblockFootprints.addBox(cells, 3, 11, 3, 2, 0, 0, 2, 10, 8);
        LegacyMultiblockFootprints.addBox(cells, 2, 10, 2, 2, 0, 0, 2, 10, 9);
        LegacyMultiblockFootprints.addBox(cells, 1, 9, 1, 2, 0, 0, 2, 10, 10);
        LegacyMultiblockFootprints.addBox(cells, 0, 8, 0, 2, 0, 0, 2, 10, 10);
        LegacyMultiblockFootprints.addBox(cells, -1, 7, -1, 2, 0, 0, 2, 10, 10);
        LegacyMultiblockFootprints.addBox(cells, -2, 6, -2, 2, 0, 0, 2, 10, 10);
        LegacyMultiblockFootprints.addBox(cells, -3, 5, -3, 2, 0, 0, 2, 10, 10);
        LegacyMultiblockFootprints.addBox(cells, -4, 4, -4, 2, 0, 0, 2, 9, 9);
        LegacyMultiblockFootprints.addBox(cells, -3, 3, -3, 2, 0, 2, 0, 8, 8);
        LegacyMultiblockFootprints.addBox(cells, -4, 2, -4, 2, 0, 2, 0, 7, 7);
        LegacyMultiblockFootprints.addBox(cells, -7, 2, -7, 1, 0, 0, 0, 6, 6);
        LegacyMultiblockFootprints.addBox(cells, 0, 2, 0, 0, 0, 8, -8, 3, 3);
        LegacyMultiblockFootprints.addBox(cells, 0, 1, 0, 1, 1, 8, -8, 1, 1);
        LegacyMultiblockFootprints.addBox(cells, -7, 0, -7, 1, 0, 0, 0, 4, 4);
        LegacyMultiblockFootprints.addBox(cells, -6, 0, -6, 1, 0, 0, 0, 5, 5);
        LegacyMultiblockFootprints.addBox(cells, -5, 0, -5, 1, 0, 0, 0, 6, 6);
        LegacyMultiblockFootprints.addBox(cells, 0, 0, 0, 3, 0, 7, 0, 2, 2);
        // The legacy makeExtra ports are not necessarily within a fill box.
        for (int index = 0; index <= 4; index++) cells.add(new BlockPos(-2, 0, -index));
        cells.add(new BlockPos(0, 0, -8));
        return LegacyMultiblockFootprints.footprint(cells);
    }

    public static BlockPos mapAuthoredOffset(Direction facing, BlockPos offset) {
        return switch (facing) {
            case SOUTH -> offset;
            case EAST -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            case NORTH -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case WEST -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case UP, DOWN -> throw new IllegalArgumentException("Dyson launcher requires a horizontal facing");
        };
    }

    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(FACING, facing) : null;
    }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DysonLauncherBlockEntity(pos, state); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == HbmBlockEntities.DYSON_LAUNCHER.get() ? (a,b,c,d) -> DysonLauncherBlockEntity.tick(a,b,c,(DysonLauncherBlockEntity)d) : null;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof DysonLauncherBlockEntity launcher && launcher.handleInteraction(player, stack, hand)) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DysonLauncherBlockEntity launcher && launcher.handleInteraction(player, ItemStack.EMPTY, InteractionHand.MAIN_HAND)) return InteractionResult.CONSUME;
        return InteractionResult.sidedSuccess(level.isClientSide);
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
                default -> throw new IllegalStateException("Dyson launcher has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("Dyson launcher has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("Dyson launcher has non-horizontal facing: " + facing);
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
                default -> throw new IllegalStateException("Dyson launcher has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("Dyson launcher has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

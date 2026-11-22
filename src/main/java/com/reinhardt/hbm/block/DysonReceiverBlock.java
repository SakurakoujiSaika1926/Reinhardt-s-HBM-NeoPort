package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.DysonReceiverBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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

/** Literal MachineDysonReceiver body, including its dish and tower dummies. */
public final class DysonReceiverBlock extends LargeMachineBlock implements EntityBlock {
    public static final Footprint FOOTPRINT = footprint();
    public DysonReceiverBlock(Properties properties) { super(properties, FOOTPRINT, DysonLauncherBlock::mapAuthoredOffset); }
    private static Footprint footprint() {
        LinkedHashSet<BlockPos> cells = new LinkedHashSet<>();
        LegacyMultiblockFootprints.addBox(cells, 0, 0, 0, 2, 0, 4, 2, 2, 2);
        LegacyMultiblockFootprints.addBox(cells, 0, 0, 0, 1, 0, 8, -4, 1, 1);
        LegacyMultiblockFootprints.addBox(cells, 0, 0, 0, 4, 0, 4, 0, 1, 1);
        LegacyMultiblockFootprints.addBox(cells, 0, 10, 0, 1, 0, 6, 6, 6, 6);
        LegacyMultiblockFootprints.addBox(cells, 0, 0, 0, 17, 0, 1, 1, 1, 1);
        return LegacyMultiblockFootprints.footprint(cells);
    }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext context) { Direction f=context.getHorizontalDirection().getOpposite(); return canPlaceMachineFootprintAt(context.getLevel(),context.getClickedPos(),f,context)?defaultBlockState().setValue(FACING,f):null; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DysonReceiverBlockEntity(pos,state); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) { return t==HbmBlockEntities.DYSON_RECEIVER.get()?(a,b,c,d)->DysonReceiverBlockEntity.tick(a,b,c,(DysonReceiverBlockEntity)d):null; }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){ if(level.getBlockEntity(pos) instanceof DysonReceiverBlockEntity receiver && receiver.handleInteraction(player,stack)) return ItemInteractionResult.sidedSuccess(level.isClientSide); return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION; }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){ if(!level.isClientSide&&level.getBlockEntity(pos) instanceof DysonReceiverBlockEntity receiver&&receiver.handleInteraction(player,ItemStack.EMPTY))return InteractionResult.CONSUME; return InteractionResult.sidedSuccess(level.isClientSide); }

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
                default -> throw new IllegalStateException("Dyson receiver has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("Dyson receiver has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("Dyson receiver has non-horizontal facing: " + facing);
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
                default -> throw new IllegalStateException("Dyson receiver has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("Dyson receiver has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

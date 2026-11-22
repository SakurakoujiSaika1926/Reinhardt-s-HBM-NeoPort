package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.DysonAnatmogenesisBlockEntity;
import com.reinhardt.hbm.blockentity.DysonHeConverterBlockEntity;
import com.reinhardt.hbm.blockentity.DysonTuConverterBlockEntity;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.ScrewdriverItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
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

/** The three old Dyson beam conversion endpoints. */
public final class DysonConverterBlock extends LargeMachineBlock implements EntityBlock {
    public enum Kind { TU, HE, ANATMOGENESIS }
    private final Kind kind;
    public DysonConverterBlock(Properties properties, Kind kind) { super(properties, footprint(kind), DysonLauncherBlock::mapAuthoredOffset); this.kind=kind; }
    private static Footprint footprint(Kind kind) {
        LinkedHashSet<BlockPos> cells=new LinkedHashSet<>();
        switch(kind){
            case TU -> { LegacyMultiblockFootprints.addBox(cells,0,0,0,2,0,1,6,1,1); cells.add(new BlockPos(0,1,0)); cells.add(new BlockPos(0,2,0)); }
            case HE -> { LegacyMultiblockFootprints.addBox(cells,0,0,0,2,0,4,4,1,1); cells.add(new BlockPos(0,0,-4)); }
            case ANATMOGENESIS -> LegacyMultiblockFootprints.addBox(cells,0,0,0,2,0,5,5,1,1);
        }
        return LegacyMultiblockFootprints.footprint(cells);
    }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext context){Direction f=context.getHorizontalDirection().getOpposite();return canPlaceMachineFootprintAt(context.getLevel(),context.getClickedPos(),f,context)?defaultBlockState().setValue(FACING,f):null;}
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return switch(kind){case TU->new DysonTuConverterBlockEntity(pos,state);case HE->new DysonHeConverterBlockEntity(pos,state);case ANATMOGENESIS->new DysonAnatmogenesisBlockEntity(pos,state);};}
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return switch(kind){case TU->t==HbmBlockEntities.DYSON_CONVERTER_TU.get()?(a,b,c,d)->DysonTuConverterBlockEntity.tick(a,b,c,(DysonTuConverterBlockEntity)d):null;case HE->t==HbmBlockEntities.DYSON_CONVERTER_HE.get()?(a,b,c,d)->DysonHeConverterBlockEntity.tick(a,b,c,(DysonHeConverterBlockEntity)d):null;case ANATMOGENESIS->t==HbmBlockEntities.DYSON_CONVERTER_ANATMOGENESIS.get()?(a,b,c,d)->DysonAnatmogenesisBlockEntity.tick(a,b,c,(DysonAnatmogenesisBlockEntity)d):null;};}
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){if(kind==Kind.ANATMOGENESIS&&level.getBlockEntity(pos) instanceof DysonAnatmogenesisBlockEntity converter){if(stack.getItem() instanceof FluidIdentifierItem){if(!level.isClientSide)converter.selectGas(FluidIdentifierItem.primary(stack));return ItemInteractionResult.sidedSuccess(level.isClientSide);}if(ScrewdriverItem.isScrewdriver(stack)){if(!level.isClientSide){converter.toggleEmitting();ScrewdriverItem.damageTool(stack,level,player,hand);}return ItemInteractionResult.sidedSuccess(level.isClientSide);}}return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;}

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
                default -> throw new IllegalStateException("Dyson converter has non-horizontal facing: " + facing);
            };
            case CLOCKWISE_180 -> switch (facing) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> throw new IllegalStateException("Dyson converter has non-horizontal facing: " + facing);
            };
            case COUNTERCLOCKWISE_90 -> switch (facing) {
                case NORTH -> Direction.WEST;
                case WEST -> Direction.SOUTH;
                case SOUTH -> Direction.EAST;
                case EAST -> Direction.NORTH;
                default -> throw new IllegalStateException("Dyson converter has non-horizontal facing: " + facing);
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
                default -> throw new IllegalStateException("Dyson converter has non-horizontal facing: " + facing);
            };
            case FRONT_BACK -> switch (facing) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                case NORTH, SOUTH -> facing;
                default -> throw new IllegalStateException("Dyson converter has non-horizontal facing: " + facing);
            };
        };
        return state.setValue(FACING, mirrored);
    }
}

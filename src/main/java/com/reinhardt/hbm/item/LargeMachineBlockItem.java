package com.reinhardt.hbm.item;

import com.reinhardt.hbm.block.LargeMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Block item that keeps vanilla behavior for ordinary blocks and anchors
 * multiblock machines by their nearest occupied edge for machine blocks.
 */
public class LargeMachineBlockItem extends BlockItem {
    public LargeMachineBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(getBlock() instanceof LargeMachineBlock machine) || context.getPlayer() == null) {
            return super.useOn(context);
        }

        BlockPlaceContext placeContext = new BlockPlaceContext(context);
        BlockState previewState = machine.getStateForPlacement(placeContext);
        Direction facing = previewState != null && previewState.hasProperty(LargeMachineBlock.FACING)
                ? previewState.getValue(LargeMachineBlock.FACING)
                : placeContext.getHorizontalDirection().getOpposite();
        BlockPos corePos = placeContext.getClickedPos();
        BlockPos alignedCore = LargeMachinePlacement.alignCore(
                context, corePos, facing, machine.machineOccupiedPositions(corePos, facing));
        BlockPlaceContext alignedPlaceContext = LargeMachinePlacement.targetPlaceContext(context, alignedCore);
        Level level = context.getLevel();
        if (!level.getWorldBorder().isWithinBounds(alignedCore)
                || !LargeMachineBlock.canReplaceForMachinePlacement(level, alignedCore, alignedPlaceContext)
                || !machine.canPlaceMachineFootprintAt(level, alignedCore, facing, alignedPlaceContext)) {
            return InteractionResult.FAIL;
        }
        for (BlockPos occupied : machine.machineOccupiedPositions(alignedCore, facing)) {
            if (!level.getWorldBorder().isWithinBounds(occupied)) {
                return InteractionResult.FAIL;
            }
        }
        return place(alignedPlaceContext);
    }
}

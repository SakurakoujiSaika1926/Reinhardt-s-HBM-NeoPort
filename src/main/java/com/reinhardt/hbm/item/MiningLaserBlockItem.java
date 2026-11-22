package com.reinhardt.hbm.item;

import com.reinhardt.hbm.block.MiningLaserBlock;
import com.reinhardt.hbm.blockentity.MiningLaserBlockEntity;
import com.reinhardt.hbm.client.render.MiningLaserItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class MiningLaserBlockItem extends LargeMachineBlockItem {
    public MiningLaserBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(getBlock() instanceof MiningLaserBlock miningLaser)
                || context.getPlayer() == null
                || context.getClickedFace() != Direction.DOWN) {
            return super.useOn(context);
        }

        Level level = context.getLevel();
        BlockPlaceContext originalPlaceContext = new BlockPlaceContext(context);
        Direction facing = originalPlaceContext.getHorizontalDirection().getOpposite();
        BlockPos clickedPos = originalPlaceContext.getClickedPos();
        BlockPos corePos = MiningLaserBlock.legacyCorePos(clickedPos);
        BlockPos alignedCore = LargeMachinePlacement.alignCore(
                context, corePos, facing, MiningLaserBlockEntity.multiblockPositions(corePos));
        BlockPos alignedClickedPos = alignedCore.above();
        BlockPlaceContext adjustedPlaceContext = LargeMachinePlacement.targetPlaceContext(context, alignedClickedPos);

        if (!MiningLaserBlock.canPlaceAt(level, alignedCore, adjustedPlaceContext)) {
            return InteractionResult.FAIL;
        }
        for (BlockPos occupied : MiningLaserBlockEntity.multiblockPositions(alignedCore)) {
            if (!level.getWorldBorder().isWithinBounds(occupied)) {
                return InteractionResult.FAIL;
            }
        }
        return place(adjustedPlaceContext);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private final MiningLaserItemRenderer renderer = new MiningLaserItemRenderer();

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return this.renderer;
            }
        });
    }
}

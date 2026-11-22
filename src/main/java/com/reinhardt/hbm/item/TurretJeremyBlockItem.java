package com.reinhardt.hbm.item;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.TurretChekhovBlock;
import com.reinhardt.hbm.block.TurretJeremyBlock;
import com.reinhardt.hbm.blockentity.TurretChekhovBlockEntity;
import com.reinhardt.hbm.blockentity.TurretJeremyBlockEntity;
import com.reinhardt.hbm.client.render.TurretItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class TurretJeremyBlockItem extends BlockItem {
    public TurretJeremyBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() == null) {
            return super.useOn(context);
        }

        BlockPlaceContext originalPlaceContext = new BlockPlaceContext(context);
        Direction facing = originalPlaceContext.getHorizontalDirection().getOpposite();
        BlockPos corePos = originalPlaceContext.getClickedPos();
        Iterable<BlockPos> occupiedPositions;
        if (getBlock() instanceof TurretJeremyBlock) {
            occupiedPositions = TurretJeremyBlockEntity.occupiedPositions(corePos, facing);
        } else if (getBlock() instanceof TurretChekhovBlock) {
            occupiedPositions = TurretChekhovBlockEntity.occupiedPositions(corePos, facing);
        } else {
            return super.useOn(context);
        }

        BlockPos alignedCore = LargeMachinePlacement.alignCore(context, corePos, facing, occupiedPositions);
        BlockPlaceContext adjustedPlaceContext = LargeMachinePlacement.targetPlaceContext(context, alignedCore);
        Level level = context.getLevel();
        if (!level.getWorldBorder().isWithinBounds(alignedCore)
                || !LargeMachineBlock.canReplaceForMachinePlacement(level, alignedCore, adjustedPlaceContext)) {
            return InteractionResult.FAIL;
        }

        BlockPos checkedCore = alignedCore;
        if (getBlock().getStateForPlacement(adjustedPlaceContext) == null) {
            return InteractionResult.FAIL;
        }
        for (BlockPos occupied : getBlock() instanceof TurretJeremyBlock
                ? TurretJeremyBlockEntity.occupiedPositions(checkedCore, facing)
                : TurretChekhovBlockEntity.occupiedPositions(checkedCore, facing)) {
            if (!level.getWorldBorder().isWithinBounds(occupied)) {
                return InteractionResult.FAIL;
            }
        }
        return place(adjustedPlaceContext);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private final TurretItemRenderer renderer = new TurretItemRenderer();

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return this.renderer;
            }
        });
    }
}

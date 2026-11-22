package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.OrreryBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Literal block shell for 1.7.10 {@code BlockOrrery}.  All visible geometry
 * belongs to the block-entity renderer; the invisible controller still has
 * the old steel-block collision and hardness.
 */
public final class OrreryBlock extends Block implements EntityBlock {
    public OrreryBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrreryBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}

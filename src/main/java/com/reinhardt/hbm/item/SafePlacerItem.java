package com.reinhardt.hbm.item;

import com.reinhardt.hbm.blockentity.SafeBlockEntity;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 测试用保险箱放置器：右键直接摆放一个锁定状态的保险箱，
 * 首次右键即可触发电路解谜界面。
 */
public final class SafePlacerItem extends Item {
    public SafePlacerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).canBeReplaced()
                ? clicked
                : clicked.relative(context.getClickedFace());
        Block block = HbmBlocks.SAFE.get();
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(com.reinhardt.hbm.block.SafeBlock.FACING)) {
            state = state.setValue(com.reinhardt.hbm.block.SafeBlock.FACING, player.getDirection().getOpposite());
        }
        if (!level.getBlockState(pos).canBeReplaced()
                || !level.mayInteract(player, pos)
                || !state.canSurvive(level, pos)) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof SafeBlockEntity safe) {
            // 先确定难度档位，再按该档位的战利品池填充；锁定后 canPlaceItem 会拒绝所有物品。
            safe.setLockMod(0.1D);
            safe.setPins(4);
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                safe.fillCircuitLoot(serverLevel, 2, 5, level.random);
            }
            safe.lock();
            safe.ensureCircuit(level.random);
        }
        return InteractionResult.CONSUME;
    }
}

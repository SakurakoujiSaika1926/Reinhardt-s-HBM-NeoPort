package com.reinhardt.hbm.item;

import com.reinhardt.hbm.block.HbmHeavyDoorBlock;
import com.reinhardt.hbm.client.render.ObjMachineItemRenderer;
import com.reinhardt.hbm.door.HbmDoorDecl;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class HbmHeavyDoorBlockItem extends BlockItem {
    public HbmHeavyDoorBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        if (!(this.getBlock() instanceof HbmHeavyDoorBlock door)
                || door.decl() != HbmDoorDecl.TRANSITION_SEAL) {
            return;
        }
        consumer.accept(new IClientItemExtensions() {
            private final ObjMachineItemRenderer renderer = new ObjMachineItemRenderer();

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return this.renderer;
            }
        });
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (!(this.getBlock() instanceof HbmHeavyDoorBlock doorBlock)) {
            return super.place(context);
        }
        BlockState state = doorBlock.getStateForPlacement(context);
        if (state == null) {
            return InteractionResult.FAIL;
        }
        BlockPos corePos = HbmHeavyDoorBlock.corePosForClicked(
                context.getClickedPos(),
                state.getValue(HbmHeavyDoorBlock.FACING),
                doorBlock.decl()
        );
        return super.place(new CoreContext(context, corePos, state.getValue(HbmHeavyDoorBlock.FACING)));
    }

    private static final class CoreContext extends BlockPlaceContext implements HbmHeavyDoorBlock.PrecomputedDoorPlacement {
        private final Direction facing;

        private CoreContext(BlockPlaceContext original, BlockPos corePos, Direction facing) {
            // Carry the anchor through the hit result: BlockPlaceContext calls
            // canBeReplaced(this) inside its constructor, before this class's
            // fields are assigned, and foreign implementations may read
            // getClickedPos() from there.
            super(original.getLevel(), original.getPlayer(), original.getHand(), original.getItemInHand(),
                    LargeMachinePlacement.retargetedHit(original, corePos));
            this.facing = facing;
        }

        @Override
        public BlockPos getClickedPos() {
            return getHitResult().getBlockPos();
        }

        @Override
        public Direction getHorizontalDirection() {
            // During the superclass constructor this field is still null.
            return this.facing != null ? this.facing : super.getHorizontalDirection();
        }

        @Override
        public Direction hbmDoorFacing() {
            return this.facing != null ? this.facing : super.getHorizontalDirection();
        }

        @Override
        public boolean canPlace() {
            Level level = this.getLevel();
            return level.getBlockState(this.getClickedPos()).canBeReplaced(this);
        }
    }
}

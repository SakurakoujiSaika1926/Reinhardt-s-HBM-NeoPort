package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.AtmosphereEditorBlockEntity;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.ScrewdriverItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Old tool-operated terraform atmosphere editor. */
public final class AtmosphereEditorBlock extends Block implements EntityBlock {
    public AtmosphereEditorBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AtmosphereEditorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == HbmBlockEntities.ATMOSPHERE_EDITOR.get()
                ? (tickerLevel, tickerPos, tickerState, blockEntity) ->
                AtmosphereEditorBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (AtmosphereEditorBlockEntity) blockEntity)
                : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof AtmosphereEditorBlockEntity editor)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof FluidIdentifierItem) {
            if (!level.isClientSide) {
                editor.setFluid(FluidIdentifierItem.primary(stack));
                announceFluid(level, pos, player, editor);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (ScrewdriverItem.isScrewdriver(stack)) {
            if (!level.isClientSide) {
                editor.toggleOn();
                ScrewdriverItem.damageTool(stack, level, player, hand);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (ScrewdriverItem.isHandDrill(stack)) {
            if (!level.isClientSide) {
                editor.adjustThroughput(player.isShiftKeyDown());
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (ScrewdriverItem.isDefuser(stack)) {
            if (!level.isClientSide) {
                editor.toggleEmission();
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static void announceFluid(Level level, BlockPos pos, Player player, AtmosphereEditorBlockEntity editor) {
        player.displayClientMessage(Component.literal("Changed type to ")
                .withStyle(ChatFormatting.YELLOW)
                .append(Component.translatable(editor.fluid().translationKey()))
                .append(Component.literal("!")), false);
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.25F, 1.2F);
    }
}

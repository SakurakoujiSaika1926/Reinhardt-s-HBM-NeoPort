package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.AirVentBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTrait;
import com.reinhardt.hbm.item.FluidIdentifierItem;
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

/**
 * 1.7.10 {@code BlockAirPump}: an atmospheric vent, not the unrelated
 * multi-block {@code machine_intake} compressor.
 */
public class AirVentBlock extends Block implements EntityBlock {
    public AirVentBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirVentBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type
    ) {
        if (type != HbmBlockEntities.AIR_VENT.get()) {
            return null;
        }
        return (tickerLevel, tickerPos, tickerState, blockEntity) -> {
            if (blockEntity instanceof AirVentBlockEntity vent) {
                AirVentBlockEntity.tick(tickerLevel, tickerPos, tickerState, vent);
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult
    ) {
        if (!(stack.getItem() instanceof FluidIdentifierItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        HbmFluidDefinition fluid = FluidIdentifierItem.primary(stack);
        if (!isAtmosphericGas(fluid)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AirVentBlockEntity vent) {
            vent.setAtmosphereFluid(fluid);
            player.displayClientMessage(
                    Component.literal("Changed type to ")
                            .withStyle(ChatFormatting.YELLOW)
                            .append(Component.translatable(fluid.translationKey()))
                            .append(Component.literal("!")),
                    false
            );
            level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.BLOCKS, 0.25F, 1.2F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean isAtmosphericGas(HbmFluidDefinition fluid) {
        // 1.7.10 FT_Gaseous_ART extends FT_Gaseous.  In the modern fluid
        // table that legacy ART marker is represented by EVAPORATES, so
        // cryogenic oxygen and nitrogen remain valid vent gases.
        return fluid.hasTrait(HbmFluidTrait.GASEOUS) || fluid.hasTrait(HbmFluidTrait.EVAPORATES);
    }
}

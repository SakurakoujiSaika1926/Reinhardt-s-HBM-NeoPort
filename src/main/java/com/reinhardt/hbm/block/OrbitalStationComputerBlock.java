package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.OrbitalStationComputerBlockEntity;
import com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity;
import com.reinhardt.hbm.item.VotvDriveItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationTravelController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Exact activation branches from old BlockOrbitalStationComputer. */
public final class OrbitalStationComputerBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public OrbitalStationComputerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrbitalStationComputerBlockEntity(pos, state);
    }

    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                                        BlockEntityType<T> type) {
        if (type != HbmBlockEntities.ORBITAL_STATION_COMPUTER.get()) return null;
        return (tickerLevel, tickerPos, tickerState, entity) ->
                OrbitalStationComputerBlockEntity.tick(tickerLevel, tickerPos, tickerState,
                        (OrbitalStationComputerBlockEntity) entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof OrbitalStationComputerBlockEntity computer)
                || computer.isTravelling()) return InteractionResult.PASS;
        if (computer.hasDrive()) {
            ItemStack recovered = computer.removeDrive();
            if (!player.getInventory().add(recovered)) player.drop(recovered, false);
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(computer, buffer -> buffer.writeBlockPos(pos));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!OrbitalStationPortBlockEntity.isInOrbit(level)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof OrbitalStationComputerBlockEntity computer)
                || computer.isTravelling()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (VotvDriveItem.isDrive(stack)) {
            if (computer.hasDrive()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            OrbitalStationSavedData.CelestialBodyId destination = VotvDriveItem.destination(stack).body();
            if (destination == OrbitalStationSavedData.CelestialBodyId.ORBIT) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            OrbitalStationTravelController.TravelResult result = computer.travelTo(destination, stack);
            if (result != OrbitalStationTravelController.TravelResult.STARTED) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, HbmSoundEvents.UPGRADE_PLUG.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
            return ItemInteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(computer, buffer -> buffer.writeBlockPos(pos));
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof OrbitalStationComputerBlockEntity computer) {
            ItemStack drive = computer.takeDriveForBreak();
            if (!drive.isEmpty()) popResource(level, pos, drive);
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }
}

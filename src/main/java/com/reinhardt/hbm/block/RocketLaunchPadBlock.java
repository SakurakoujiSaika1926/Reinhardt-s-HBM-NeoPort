package com.reinhardt.hbm.block;

import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.blockentity.MachineDummyMenuAccess;
import com.reinhardt.hbm.blockentity.RocketLaunchPadBlockEntity;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Exact static footprint and offset convention of 1.7.10 {@code LaunchPadRocket}. */
public final class RocketLaunchPadBlock extends LargeMachineBlock implements EntityBlock {
    public static final Footprint FOOTPRINT = exactLegacyFootprint();

    public RocketLaunchPadBlock(Properties properties) {
        super(properties, FOOTPRINT, Shapes.block(), RocketLaunchPadBlock::mapAuthoredOffset);
    }

    /** Old models and fillSpace volumes are authored for ForgeDirection.EAST. */
    public static BlockPos mapAuthoredOffset(Direction facing, BlockPos offset) {
        return switch (facing) {
            case EAST -> offset;
            case WEST -> new BlockPos(-offset.getX(), offset.getY(), -offset.getZ());
            case SOUTH -> new BlockPos(-offset.getZ(), offset.getY(), offset.getX());
            case NORTH -> new BlockPos(offset.getZ(), offset.getY(), -offset.getX());
            case UP, DOWN -> throw new IllegalArgumentException("Rocket launch pad requires a horizontal facing: " + facing);
        };
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return canPlaceMachineFootprintAt(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide) {
            // This multiblock uses its own linked proxy block.  Calling
            // LargeMachineBlock#setPlacedBy first would create generic
            // MACHINE_DUMMY cells and replacing those with the rocket-pad
            // proxies triggers MachineDummyBlock#onRemove, which interprets
            // that replacement as destruction of the controller.  The rest
            // of the placement loop would then leave a footprint of orphaned
            // parts and no controller BE for the OBJ renderer.
            placeVisibleParts(level, pos, state.getValue(FACING));
            pushEntitiesOutOfFootprint(level, pos, state.getValue(FACING), FOOTPRINT, placer,
                    RocketLaunchPadBlock::mapAuthoredOffset);
            PowerNetworkManager.markDirty(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState,
                            boolean movedByPiston) {
        if (!movedByPiston && !state.is(newState.getBlock()) && !level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof RocketLaunchPadBlockEntity pad) {
                pad.clearDynamicTower();
                pad.dropContents(level, pos);
            }
            removeVisibleParts(level, pos, state.getValue(FACING));
            PowerNetworkManager.markDirty(level);
        }
        // LargeMachineBlock's generic removal path only targets the invisible
        // MACHINE_DUMMY block.  It therefore leaves these visible proxy cells
        // alone after the explicit removal above, then delegates to Block.
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // The block itself is only the controller; its large legacy OBJ is
        // drawn by RocketLaunchPadBlockEntityRenderer.
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RocketLaunchPadBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                    BlockEntityType<T> type) {
        if (type != HbmBlockEntities.ROCKET_LAUNCH_PAD.get()) return null;
        return (tickerLevel, tickerPos, tickerState, entity) -> RocketLaunchPadBlockEntity.tick(
                tickerLevel, tickerPos, tickerState, (RocketLaunchPadBlockEntity) entity);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        return useFromAccess(state, level, pos, pos, player, hitResult);
    }

    InteractionResult useFromAccess(BlockState state, Level level, BlockPos corePos, BlockPos accessPos,
                                    Player player, BlockHitResult hitResult) {
        // Source LaunchPadRocket refused its GUI in the orbit dimension.
        if (CelestialDimensionEnvironment.forLevel(level)
                .map(environment -> environment == CelestialDimensionEnvironment.ORBIT).orElse(false)
                || player.isCrouching()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(corePos) instanceof MenuProvider provider) {
            serverPlayer.openMenu(provider, buffer -> buffer.writeBlockPos(corePos));
            MachineDummyMenuAccess.record(serverPlayer, accessPos, corePos);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.getRotation(state.getValue(FACING)).rotate(state.getValue(FACING)));
    }

    private static void placeVisibleParts(Level level, BlockPos core, Direction facing) {
        for (BlockPos authored : FOOTPRINT.offsets()) {
            BlockPos target = core.offset(mapAuthoredOffset(facing, authored));
            if (target.equals(core)) continue;
            level.setBlock(target, HbmBlocks.LAUNCH_PAD_ROCKET_PART.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(target) instanceof MachineDummyBlockEntity part) {
                part.setCorePos(core);
            }
        }
    }

    private static void removeVisibleParts(Level level, BlockPos core, Direction facing) {
        MachineDummyBlock.runWithoutCoreDestroy(() -> {
            for (BlockPos authored : FOOTPRINT.offsets()) {
                BlockPos target = core.offset(mapAuthoredOffset(facing, authored));
                if (!target.equals(core)
                        && level.getBlockState(target).is(HbmBlocks.LAUNCH_PAD_ROCKET_PART.get())
                        && level.getBlockEntity(target) instanceof MachineDummyBlockEntity part
                        && part.getCorePos().equals(core)) {
                    level.removeBlock(target, false);
                }
            }
        });
    }

    private static Footprint exactLegacyFootprint() {
        LinkedHashSet<BlockPos> offsets = new LinkedHashSet<>();
        offsets.add(BlockPos.ZERO);
        // Literal LaunchPadRocket#fillSpace calls, expanded using the exact
        // MultiblockHandlerXR EAST-axis convention used by the existing Soyuz port.
        addEastVolume(offsets, 0, 0, 0, 2, 0, 6, 6, 4, 4);
        addEastVolume(offsets, -2, 0, 0, 2, 0, 4, 0, 6, 6);
        addEastVolume(offsets, 2, 0, 0, 2, 0, 0, 4, 6, 6);

        // The source appends twelve three-high service interfaces and one
        // single interface after the main fillSpace body. With an EAST-facing
        // pad, dir.getRotation(UP) is SOUTH: the repeated ports are therefore
        // at negative Z, while the final single port is at positive Z.
        for (int lateral = 1; lateral < 5; lateral++) {
            for (int height = 0; height < 3; height++) {
                offsets.add(new BlockPos(-7, height, -lateral));
            }
        }
        offsets.add(new BlockPos(-7, 0, 3));
        return new Footprint(List.copyOf(new ArrayList<>(offsets)));
    }

    private static void addEastVolume(LinkedHashSet<BlockPos> offsets, int centerX, int centerY, int centerZ,
                                      int up, int down, int north, int south, int west, int east) {
        int minX = centerX - north;
        int maxX = centerX + south;
        int minY = centerY - down;
        int maxY = centerY + up;
        int minZ = centerZ - east;
        int maxZ = centerZ + west;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (x != centerX || y != centerY || z != centerZ) offsets.add(new BlockPos(x, y, z));
                }
            }
        }
    }
}

package com.reinhardt.hbm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.ExcavatorBlock;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.ParticleAcceleratorBlock;
import com.reinhardt.hbm.item.LegacyOffsetBlockItem;
import com.reinhardt.hbm.item.LargeMachinePlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.List;
import java.util.Set;

/** Restores BlockDummyable's placement outline for modern multiblock machines. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class LargeMachinePlacementPreview {
    /** Machine blocks already reported once for a failed preview evaluation. */
    private static final Set<Block> REPORTED_PREVIEW_FAILURES =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private LargeMachinePlacementPreview() {
    }

    private static void warnPreviewFailureOnce(LargeMachineBlock machine, RuntimeException exception) {
        if (REPORTED_PREVIEW_FAILURES.add(machine)) {
            ReinhardtsHBM.LOGGER.warn(
                    "Hid the placement preview for {} because evaluating it threw; the outline is"
                            + " suppressed instead of crashing the client.",
                    BuiltInRegistries.BLOCK.getKey(machine), exception);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        ItemStack stack = minecraft.player.getMainHandItem();
        Item item = stack.getItem();
        if (!(item instanceof BlockItem machineItem)
                || !(machineItem.getBlock() instanceof LargeMachineBlock machine)) {
            return;
        }

        List<BlockPos> positions;
        boolean valid;
        try {
            UseOnContext useContext = new UseOnContext(minecraft.player, InteractionHand.MAIN_HAND, hit);
            BlockPlaceContext placeContext = new BlockPlaceContext(useContext);
            BlockState placementState = machine.getStateForPlacement(placeContext);
            Direction facing = placementFacing(machineItem, placeContext, placementState);
            BlockPos initialCore = initialCore(machineItem, machine, placeContext, facing);
            BlockPos core = LargeMachineBlock.alignCoreEdgeToTarget(
                    initialCore, facing, hit.getBlockPos(), machine.machineOccupiedPositions(initialCore, facing));
            BlockPlaceContext alignedContext = LargeMachinePlacement.targetPlaceContext(useContext, core);
            positions = machine.machineOccupiedPositions(core, facing);
            valid = minecraft.level.getWorldBorder().isWithinBounds(core)
                    && LargeMachineBlock.canReplaceForMachinePlacement(minecraft.level, core, alignedContext)
                    && machine.canPlaceMachineFootprintAt(minecraft.level, core, facing, alignedContext);
            if (valid) {
                for (BlockPos position : positions) {
                    if (!minecraft.level.getWorldBorder().isWithinBounds(position)) {
                        valid = false;
                        break;
                    }
                }
            }
        } catch (RuntimeException exception) {
            // This runs every frame against whatever block the player is
            // looking at, so another mod's placement logic must not be able to
            // crash the renderer. Drop the outline and report it once.
            warnPreviewFailureOnce(machine, exception);
            return;
        }

        if (positions.isEmpty()) {
            return;
        }

        float red = valid ? 0.05F : 1.0F;
        float green = valid ? 1.0F : 0.05F;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose matrix = pose.last();
        drawOuterBounds(lines, matrix, positions, red, green);
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static Direction placementFacing(BlockItem item, BlockPlaceContext context, BlockState placementState) {
        if (item instanceof LegacyOffsetBlockItem legacyItem) {
            return legacyItem.placementFacing(context);
        }
        if (placementState != null && placementState.hasProperty(LargeMachineBlock.FACING)) {
            return placementState.getValue(LargeMachineBlock.FACING);
        }
        return context.getHorizontalDirection().getOpposite();
    }

    private static BlockPos initialCore(BlockItem item, LargeMachineBlock machine,
                                        BlockPlaceContext context, Direction facing) {
        if (item instanceof LegacyOffsetBlockItem legacyItem) {
            return legacyItem.previewCorePos(context, facing);
        }
        if (machine instanceof ExcavatorBlock) {
            return ExcavatorBlock.legacyCorePos(context.getClickedPos(), facing);
        }
        if (machine instanceof ParticleAcceleratorBlock accelerator) {
            return ParticleAcceleratorBlock.legacyCorePos(context.getClickedPos(), accelerator.kind());
        }
        return context.getClickedPos();
    }

    private static void drawOuterBounds(VertexConsumer lines, PoseStack.Pose pose,
                                        Iterable<BlockPos> positions, float red, float green) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : positions) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX() + 1);
            maxY = Math.max(maxY, pos.getY() + 1);
            maxZ = Math.max(maxZ, pos.getZ() + 1);
        }

        double x0 = minX;
        double y0 = minY;
        double z0 = minZ;
        double x1 = maxX;
        double y1 = maxY;
        double z1 = maxZ;

        // One wireframe envelope avoids the per-cell seams that made the old
        // face-by-face outline look like a dense internal grid.
        line(lines, pose, x0, y0, z0, x1, y0, z0, red, green);
        line(lines, pose, x1, y0, z0, x1, y0, z1, red, green);
        line(lines, pose, x1, y0, z1, x0, y0, z1, red, green);
        line(lines, pose, x0, y0, z1, x0, y0, z0, red, green);

        line(lines, pose, x0, y1, z0, x1, y1, z0, red, green);
        line(lines, pose, x1, y1, z0, x1, y1, z1, red, green);
        line(lines, pose, x1, y1, z1, x0, y1, z1, red, green);
        line(lines, pose, x0, y1, z1, x0, y1, z0, red, green);

        line(lines, pose, x0, y0, z0, x0, y1, z0, red, green);
        line(lines, pose, x1, y0, z0, x1, y1, z0, red, green);
        line(lines, pose, x1, y0, z1, x1, y1, z1, red, green);
        line(lines, pose, x0, y0, z1, x0, y1, z1, red, green);
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose,
                             double x0, double y0, double z0, double x1, double y1, double z1,
                             float red, float green) {
        lines.addVertex(pose, (float) x0, (float) y0, (float) z0)
                .setColor(red, green, 0.05F, 1.0F).setNormal(pose, 0.0F, 1.0F, 0.0F);
        lines.addVertex(pose, (float) x1, (float) y1, (float) z1)
                .setColor(red, green, 0.05F, 1.0F).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}

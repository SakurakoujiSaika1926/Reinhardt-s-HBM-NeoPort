package com.reinhardt.hbm.client.debug;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LargeMachineBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * Debug aid for machine orientation drift: draws a machine's collision
 * footprint, its core cell and its renderer bounding box at the same time, and
 * reports both sizes in the action bar.
 *
 * <p>A 90 degree model/footprint mismatch shows up immediately as a render box
 * whose X/Z extents are swapped against the green footprint envelope. Toggle
 * with {@code /rhbmoutline}.
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class MachineOutlineDebug {
    private static boolean enabled;
    private static BlockPos lastReportedPos;

    private MachineOutlineDebug() {
    }

    @SubscribeEvent
    public static void registerClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rhbmoutline")
                .executes(context -> toggle(context.getSource())));
    }

    private static int toggle(CommandSourceStack source) {
        enabled = !enabled;
        lastReportedPos = null;
        source.sendSuccess(() -> Component.translatable(enabled
                ? "command.reinhardtshbm.outline.on"
                : "command.reinhardtshbm.outline.off"), false);
        return enabled ? 1 : 0;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (!enabled || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockEntity blockEntity = minecraft.level.getBlockEntity(hit.getBlockPos());
        if (blockEntity == null) {
            return;
        }
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof LargeMachineBlock machine)
                || !state.hasProperty(LargeMachineBlock.FACING)) {
            return;
        }

        Direction facing = state.getValue(LargeMachineBlock.FACING);
        BlockPos corePos = blockEntity.getBlockPos();
        List<BlockPos> cells = machine.machineOccupiedPositions(corePos, facing);
        if (cells.isEmpty()) {
            return;
        }
        AABB renderBounds = rendererBounds(minecraft, blockEntity);

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose matrix = pose.last();

        // Green: the collision footprint the machine will actually occupy.
        box(lines, matrix, envelope(cells), 0.05F, 1.0F, 0.05F);
        // Red: the core cell, so anchoring errors are visible on their own.
        box(lines, matrix, new AABB(corePos).inflate(0.005D), 1.0F, 0.1F, 0.1F);
        // Yellow: the renderer's own bounding box.
        if (renderBounds != null) {
            box(lines, matrix, renderBounds.inflate(0.01D), 1.0F, 0.9F, 0.1F);
        }

        pose.popPose();
        buffers.endBatch(RenderType.lines());

        report(minecraft, machine, corePos, facing, cells, renderBounds);
    }

    private static void report(Minecraft minecraft, LargeMachineBlock machine, BlockPos corePos, Direction facing,
                               List<BlockPos> cells, @Nullable AABB renderBounds) {
        if (corePos.equals(lastReportedPos)) {
            return;
        }
        lastReportedPos = corePos;
        AABB footprint = envelope(cells);
        String footprintSize = size(footprint.maxX - footprint.minX, footprint.maxY - footprint.minY,
                footprint.maxZ - footprint.minZ);
        String renderSize = renderBounds == null ? "none"
                : size(renderBounds.maxX - renderBounds.minX, renderBounds.maxY - renderBounds.minY,
                renderBounds.maxZ - renderBounds.minZ);
        String text = machineId(machine) + " [" + facing.getName().toLowerCase(Locale.ROOT) + "]"
                + " footprint " + footprintSize + " | render " + renderSize
                + (renderBounds == null ? "" : swapHint(footprint, renderBounds));
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.literal(text), true);
        }
    }

    /** Flags the classic 90 degree symptom: X and Z extents exchanged between the two boxes. */
    private static String swapHint(AABB footprint, AABB renderBounds) {
        double footprintX = footprint.maxX - footprint.minX;
        double footprintZ = footprint.maxZ - footprint.minZ;
        double renderX = renderBounds.maxX - renderBounds.minX;
        double renderZ = renderBounds.maxZ - renderBounds.minZ;
        boolean swapped = Math.abs(footprintX - renderZ) < 0.51D && Math.abs(footprintZ - renderX) < 0.51D
                && Math.abs(footprintX - renderX) > 0.51D;
        return swapped ? "  <-- X/Z swapped, likely 90 degrees off" : "";
    }

    private static String size(double x, double y, double z) {
        return String.format(Locale.ROOT, "%.1fx%.1fx%.1f", x, y, z);
    }

    private static String machineId(LargeMachineBlock machine) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(machine).getPath();
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static AABB rendererBounds(Minecraft minecraft, BlockEntity blockEntity) {
        BlockEntityRenderer<BlockEntity> renderer = (BlockEntityRenderer<BlockEntity>)
                (BlockEntityRenderer<?>) minecraft.getBlockEntityRenderDispatcher().getRenderer(blockEntity);
        return renderer == null ? null : renderer.getRenderBoundingBox(blockEntity);
    }

    private static AABB envelope(List<BlockPos> cells) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : cells) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX() + 1);
            maxY = Math.max(maxY, pos.getY() + 1);
            maxZ = Math.max(maxZ, pos.getZ() + 1);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static void box(VertexConsumer lines, PoseStack.Pose pose, AABB bounds,
                            float red, float green, float blue) {
        double x0 = bounds.minX;
        double y0 = bounds.minY;
        double z0 = bounds.minZ;
        double x1 = bounds.maxX;
        double y1 = bounds.maxY;
        double z1 = bounds.maxZ;
        line(lines, pose, x0, y0, z0, x1, y0, z0, red, green, blue);
        line(lines, pose, x1, y0, z0, x1, y0, z1, red, green, blue);
        line(lines, pose, x1, y0, z1, x0, y0, z1, red, green, blue);
        line(lines, pose, x0, y0, z1, x0, y0, z0, red, green, blue);
        line(lines, pose, x0, y1, z0, x1, y1, z0, red, green, blue);
        line(lines, pose, x1, y1, z0, x1, y1, z1, red, green, blue);
        line(lines, pose, x1, y1, z1, x0, y1, z1, red, green, blue);
        line(lines, pose, x0, y1, z1, x0, y1, z0, red, green, blue);
        line(lines, pose, x0, y0, z0, x0, y1, z0, red, green, blue);
        line(lines, pose, x1, y0, z0, x1, y1, z0, red, green, blue);
        line(lines, pose, x1, y0, z1, x1, y1, z1, red, green, blue);
        line(lines, pose, x0, y0, z1, x0, y1, z1, red, green, blue);
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose,
                             double x0, double y0, double z0, double x1, double y1, double z1,
                             float red, float green, float blue) {
        lines.addVertex(pose, (float) x0, (float) y0, (float) z0)
                .setColor(red, green, blue, 1.0F).setNormal(pose, 0.0F, 1.0F, 0.0F);
        lines.addVertex(pose, (float) x1, (float) y1, (float) z1)
                .setColor(red, green, blue, 1.0F).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}

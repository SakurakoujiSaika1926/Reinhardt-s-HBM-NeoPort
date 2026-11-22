package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.OrbusMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderOrbus}. The mesh table and beam
 * sweep stay in {@link LegacyMachineBlockEntityRenderer}; this adapter supplies
 * the synced fill fraction and fluid colour.
 */
public final class OrbusMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<OrbusMachineBlockEntity> {
    public OrbusMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(OrbusMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderOrbusMachine(
                machine.getBlockState(), partialTick, machine.fillFraction(), machine.fluidColor(),
                machine.clientRenderGameTime(), poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(OrbusMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.orbusRenderBounds(machine.getBlockPos(), machine.getBlockState());
    }
}

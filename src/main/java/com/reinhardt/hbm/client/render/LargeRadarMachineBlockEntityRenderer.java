package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.RadarMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for 1.7.10 {@code RenderRadarLarge}: the fixed platform and its dish. */
public final class LargeRadarMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RadarMachineBlockEntity> {
    public LargeRadarMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RadarMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderLargeRadarMachine(
                machine.getBlockState(), machine.radarRotation(partialTick),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(RadarMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.largeRadarRenderBounds(machine.getBlockPos());
    }
}

package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.RadarMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for 1.7.10 {@code RenderRadar}: the small dish. */
public final class RadarMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RadarMachineBlockEntity> {
    public RadarMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RadarMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderRadarMachine(
                machine.getBlockState(), machine.radarRotation(partialTick),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(RadarMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.radarRenderBounds(machine.getBlockPos());
    }
}

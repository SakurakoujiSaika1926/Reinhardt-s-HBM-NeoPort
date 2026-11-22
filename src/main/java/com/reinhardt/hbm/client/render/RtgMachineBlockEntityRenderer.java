package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.RtgMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderRTG}. The geometry lives in
 * {@link LegacyMachineBlockEntityRenderer}'s static mesh cache; this class only
 * feeds it the machine's own connector snapshot.
 */
public final class RtgMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RtgMachineBlockEntity> {
    public RtgMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RtgMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderRtgParts(
                machine.getBlockState(),
                machine.renderNeighborSnapshot().connectorMask(),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(RtgMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.rtgRenderBounds(machine.getBlockPos());
    }
}

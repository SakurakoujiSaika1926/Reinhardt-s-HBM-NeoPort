package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.RadiolysisMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for 1.7.10 {@code RenderRadiolysis}; the mesh is static. */
public final class RadiolysisMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RadiolysisMachineBlockEntity> {
    public RadiolysisMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RadiolysisMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderRadiolysisMachine(
                machine.getBlockState(), poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(RadiolysisMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.radiolysisRenderBounds(
                machine.getBlockPos(), machine.getBlockState());
    }
}

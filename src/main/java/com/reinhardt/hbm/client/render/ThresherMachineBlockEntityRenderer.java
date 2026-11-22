package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.ThresherMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderThresher}. The mesh table stays in
 * {@link LegacyMachineBlockEntityRenderer}; this adapter supplies the synced
 * arm angle, wheel spin and working state.
 */
public final class ThresherMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<ThresherMachineBlockEntity> {
    public ThresherMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ThresherMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderThresherMachine(
                machine.getBlockState(),
                partialTick,
                machine.thresherAngle(partialTick),
                machine.thresherSpin(partialTick),
                machine.thresherOn(),
                machine.clientRenderGameTime(),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(ThresherMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.thresherRenderBounds(machine.getBlockPos(), machine.getBlockState());
    }
}

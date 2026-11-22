package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.ForcefieldMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderMachineForceField}. The mesh table
 * and sphere tessellation stay in {@link LegacyMachineBlockEntityRenderer};
 * this adapter forwards the immutable render snapshot.
 */
public final class ForcefieldMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<ForcefieldMachineBlockEntity> {
    public ForcefieldMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ForcefieldMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderForcefieldMachine(
                machine.getBlockState(), machine.renderSnapshot(),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(ForcefieldMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.forcefieldRenderBounds(
                machine.getBlockPos(), machine.renderSnapshot());
    }
}

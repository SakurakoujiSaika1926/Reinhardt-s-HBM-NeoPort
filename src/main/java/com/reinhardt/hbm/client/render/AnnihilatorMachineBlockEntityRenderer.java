package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.AnnihilatorMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for 1.7.10 {@code RenderAnnihilator}; animation is time-driven. */
public final class AnnihilatorMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<AnnihilatorMachineBlockEntity> {
    public AnnihilatorMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(AnnihilatorMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderAnnihilatorMachine(
                machine.getBlockState(), poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(AnnihilatorMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.annihilatorRenderBounds(
                machine.getBlockPos(), machine.getBlockState());
    }
}

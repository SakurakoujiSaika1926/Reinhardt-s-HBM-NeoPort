package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.PrecisionAssemblerMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderPrecAss}. The mesh table, arm
 * hierarchy and recipe-icon capture stay in
 * {@link LegacyMachineBlockEntityRenderer}; this adapter forwards the machine
 * and its published render snapshot.
 */
public final class PrecisionAssemblerMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<PrecisionAssemblerMachineBlockEntity> {
    public PrecisionAssemblerMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PrecisionAssemblerMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderPrecisionAssemblerMachine(
                machine, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(PrecisionAssemblerMachineBlockEntity machine) {
        AABB machineBounds = LegacyMachineBlockEntityRenderer.precisionAssemblerRenderBounds(
                machine.getBlockPos(), machine.precisionIconRenderSnapshot().state());
        return machineBounds.minmax(machine.precisionIconRenderSnapshot().bounds());
    }
}

package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.TurbofanMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderTurbofan}. The mesh table and the
 * blade/afterburner animation stay in {@link LegacyMachineBlockEntityRenderer};
 * this adapter supplies the interpolated spin and afterburner state.
 */
public final class TurbofanMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<TurbofanMachineBlockEntity> {
    public TurbofanMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(TurbofanMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderTurbofanMachine(
                machine.getBlockState(), machine.turbofanSpin(partialTick),
                machine.turbofanAfterburner() > 0, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(TurbofanMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.turbofanRenderBounds(
                machine.getBlockPos(), machine.getBlockState());
    }
}

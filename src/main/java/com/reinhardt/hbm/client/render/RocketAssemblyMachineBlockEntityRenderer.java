package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.RocketAssemblyMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for 1.7.10 {@code RenderRocketAssembly} (the VAB preview). */
public final class RocketAssemblyMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RocketAssemblyMachineBlockEntity> {
    public RocketAssemblyMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RocketAssemblyMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderRocketAssemblyMachine(
                machine, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(RocketAssemblyMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.rocketAssemblyRenderBounds(machine.getBlockPos());
    }
}

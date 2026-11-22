package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.MissileAssemblyMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for 1.7.10 {@code RenderMissileAssembly}. */
public final class MissileAssemblyMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<MissileAssemblyMachineBlockEntity> {
    public MissileAssemblyMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(MissileAssemblyMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderMissileAssemblyMachine(
                machine, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(MissileAssemblyMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.missileAssemblyRenderBounds(machine.getBlockPos(), machine.getBlockState());
    }
}

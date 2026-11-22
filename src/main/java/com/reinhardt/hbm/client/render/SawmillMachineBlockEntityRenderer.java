package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.SawmillMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderSawmill}. The mesh table stays in
 * {@link LegacyMachineBlockEntityRenderer}; this adapter supplies the synced
 * blade rotation, its speed and the blade presence.
 */
public final class SawmillMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<SawmillMachineBlockEntity> {
    public SawmillMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(SawmillMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderSawmillMachine(
                machine.getBlockState(),
                partialTick,
                machine.rotation(),
                machine.rotationSpeed(),
                machine.hasBlade(),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(SawmillMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.sawmillRenderBounds(machine.getBlockPos(), machine.getBlockState());
    }
}

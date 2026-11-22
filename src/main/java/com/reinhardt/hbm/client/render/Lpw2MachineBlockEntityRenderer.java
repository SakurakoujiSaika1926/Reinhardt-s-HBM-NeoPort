package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.Lpw2MachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderLPW2}. The animated assembly stays
 * in {@link LegacyMachineBlockEntityRenderer}'s static mesh cache; this class
 * only supplies the machine clock and the authored bounds.
 */
public final class Lpw2MachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<Lpw2MachineBlockEntity> {
    public Lpw2MachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(Lpw2MachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderLpw2Machine(
                machine.getBlockState(),
                machine.clientRenderGameTime() + partialTick,
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(Lpw2MachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.lpw2RenderBounds(machine.getBlockPos(), machine.getBlockState());
    }
}

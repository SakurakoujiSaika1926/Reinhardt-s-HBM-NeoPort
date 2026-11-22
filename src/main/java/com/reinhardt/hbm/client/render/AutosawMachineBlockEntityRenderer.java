package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.AutosawMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderAutosaw}. The mesh table stays in
 * {@link LegacyMachineBlockEntityRenderer}; this adapter supplies the synced
 * sweep pose, blade spin and working state.
 */
public final class AutosawMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<AutosawMachineBlockEntity> {
    public AutosawMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(AutosawMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderAutosawMachine(
                machine.getBlockState(),
                partialTick,
                machine.autosawYaw(partialTick),
                machine.autosawPitch(partialTick),
                machine.autosawSpin(partialTick),
                machine.audioWorking(),
                machine.clientRenderGameTime(),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(AutosawMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.autosawRenderBounds(machine.getBlockPos());
    }
}

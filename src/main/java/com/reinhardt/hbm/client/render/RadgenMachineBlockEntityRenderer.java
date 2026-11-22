package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.RadgenMachineBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderRadGen}. The mesh table stays in
 * {@link LegacyMachineBlockEntityRenderer}; this adapter supplies the synced
 * on-state so the rotor only spins while the generator is producing.
 */
public final class RadgenMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RadgenMachineBlockEntity> {
    public RadgenMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RadgenMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        LegacyMachineBlockEntityRenderer.renderRadgenMachine(
                machine.getBlockState(), partialTick, machine.radgenOn(), machine.clientRenderGameTime(),
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(RadgenMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.radgenRenderBounds(machine.getBlockPos(), machine.getBlockState());
    }
}

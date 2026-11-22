package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.PyroOvenMachineBlockEntity;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

/**
 * Dedicated renderer for 1.7.10 {@code RenderPyroOven}. The mesh table and the
 * slider/fan animation stay in {@link LegacyMachineBlockEntityRenderer}; this
 * adapter supplies the interpolated animation and the world light of the
 * block above the oven.
 */
public final class PyroOvenMachineBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<PyroOvenMachineBlockEntity> {
    public PyroOvenMachineBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PyroOvenMachineBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        int worldLight = machine.getLevel() == null ? packedLight
                : LevelRenderer.getLightColor(machine.getLevel(), machine.getBlockPos().above(1));
        LegacyMachineBlockEntityRenderer.renderPyroOvenMachine(
                machine.getBlockState(), machine.pyroAnimation(partialTick), worldLight,
                poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(PyroOvenMachineBlockEntity machine) {
        return LegacyMachineBlockEntityRenderer.pyroOvenRenderBounds(
                machine.getBlockPos(), machine.getBlockState());
    }
}

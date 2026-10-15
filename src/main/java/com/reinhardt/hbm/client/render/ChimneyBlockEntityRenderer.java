package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.ChimneyBlockEntity;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

public class ChimneyBlockEntityRenderer implements LongRangeBlockEntityRenderer<ChimneyBlockEntity> {
    private static final ModelResourceLocation BRICK = MachineModelRenderer.standalone("block/chimney_brick");
    private static final ModelResourceLocation INDUSTRIAL = MachineModelRenderer.standalone("block/chimney_industrial");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final AABB BRICK_LOCAL_BOUNDS = RenderBounds.localFloatVertices(
            BlockPos.ZERO, -1.0F, 0.0F, -1.0F, 2.0F, 13.0F, 2.0F
    );
    private static final AABB INDUSTRIAL_LOCAL_BOUNDS = RenderBounds.localFloatVertices(
            BlockPos.ZERO, -1.0F, 0.0F, -1.0F, 2.0F, 23.0F, 2.0F
    );

    public ChimneyBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BRICK);
        event.register(INDUSTRIAL);
    }

    @Override
    public void render(ChimneyBlockEntity chimney, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = chimney.getBlockState();
        if (state.is(HbmBlocks.CHIMNEY_INDUSTRIAL.get())) {
            renderIndustrialChimney(state, poseStack, bufferSource, packedLight, packedOverlay);
        } else {
            renderBrickChimney(state, poseStack, bufferSource, packedLight, packedOverlay);
        }
    }

    @Override
    public AABB getRenderBoundingBox(ChimneyBlockEntity blockEntity) {
        // Exact face-used OBJ extrema after the legacy 180-degree core pivot.
        if (blockEntity.getBlockState().is(HbmBlocks.CHIMNEY_INDUSTRIAL.get())) {
            return industrialChimneyRenderBounds(blockEntity.getBlockPos());
        }
        return brickChimneyRenderBounds(blockEntity.getBlockPos());
    }

    private static void renderBrickChimney(BlockState state, PoseStack poseStack,
                                           MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyLegacyChimneyTransform(poseStack);
        STATIC_MESHES.renderCutoutNoCull(BRICK, poseStack, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderIndustrialChimney(BlockState state, PoseStack poseStack,
                                                MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyLegacyChimneyTransform(poseStack);
        STATIC_MESHES.renderCutoutNoCull(INDUSTRIAL, poseStack, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    /**
     * Direct equivalent of the legacy TESR's {@code translate(0.5, 0, 0.5)}
     * followed by a 180-degree Y rotation.  The ported OBJ coordinates are
     * half a block positive on X/Z, so the final local translation restores
     * the original mesh origin rather than rotating around the wrong corner.
     */
    private static void applyLegacyChimneyTransform(PoseStack poseStack) {
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-0.5F, 0.0F, -0.5F);
    }

    private static AABB brickChimneyRenderBounds(BlockPos pos) {
        return BRICK_LOCAL_BOUNDS.move(pos);
    }

    private static AABB industrialChimneyRenderBounds(BlockPos pos) {
        return INDUSTRIAL_LOCAL_BOUNDS.move(pos);
    }
}

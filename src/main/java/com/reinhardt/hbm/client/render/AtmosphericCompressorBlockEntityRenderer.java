package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.block.AtmosphericCompressorBlock;
import com.reinhardt.hbm.blockentity.AtmosphericCompressorBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Literal modern pose port of {@code RenderAtmosphericCompressor}. */
public final class AtmosphericCompressorBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<AtmosphericCompressorBlockEntity> {
    private static final ModelResourceLocation BODY = MachineModelRenderer.standalone("block/machine_atmo_vent_body");
    private static final ModelResourceLocation FAN = MachineModelRenderer.standalone("block/machine_atmo_vent_fan");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    public AtmosphericCompressorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BODY);
        event.register(FAN);
    }

    @Override
    public void render(AtmosphericCompressorBlockEntity compressor, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = compressor.getBlockState();
        if (!state.hasProperty(AtmosphericCompressorBlock.FACING)) {
            return;
        }
        poseStack.pushPose();
        applyLegacyWorldPose(poseStack, state.getValue(AtmosphericCompressorBlock.FACING));
        STATIC_MESHES.render(BODY, poseStack, state, packedLight, packedOverlay);
        poseStack.pushPose();
        // The fan is not centered at the OBJ origin.  These are the exact
        // RenderAtmosphericCompressor pivot translations.
        poseStack.translate(-0.19D, 0.0D, 0.19D);
        poseStack.mulPose(Axis.YN.rotationDegrees(compressor.rotation(partialTick)));
        poseStack.translate(0.19D, 0.0D, -0.19D);
        MachineModelRenderer.renderUnculled(MachineModelRenderer.model(FAN), poseStack,
                bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AtmosphericCompressorBlockEntity compressor) {
        // Exact TileEntityAtmosphericCompressor#getRenderBoundingBox.
        return new AABB(compressor.getBlockPos().getX() - 1.0D, compressor.getBlockPos().getY(),
                compressor.getBlockPos().getZ() - 1.0D, compressor.getBlockPos().getX() + 2.0D,
                compressor.getBlockPos().getY() + 10.0D, compressor.getBlockPos().getZ() + 2.0D);
    }

    static void applyLegacyWorldPose(PoseStack poseStack, Direction facing) {
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        switch (facing) {
            case NORTH -> poseStack.translate(0.0D, 0.0D, -1.0D);
            case SOUTH -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
                poseStack.translate(1.0D, 0.0D, 0.0D);
            }
            case WEST -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                poseStack.translate(1.0D, 0.0D, -1.0D);
            }
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalArgumentException("Atmospheric compressor facing must be horizontal: " + facing);
        }
    }
}

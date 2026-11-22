package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.block.AirScrubberBlock;
import com.reinhardt.hbm.blockentity.AirScrubberBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Renders the untouched legacy Base/Fan model parts with the old rotations. */
public final class AirScrubberBlockEntityRenderer implements LongRangeBlockEntityRenderer<AirScrubberBlockEntity> {
    private static final ModelResourceLocation BASE = MachineModelRenderer.standalone("block/air_scrubber_base");
    private static final ModelResourceLocation FAN = MachineModelRenderer.standalone("block/air_scrubber_fan");

    public AirScrubberBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BASE);
        event.register(FAN);
    }

    @Override
    public void render(AirScrubberBlockEntity scrubber, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = scrubber.getBlockState();
        Direction facing = state.getValue(AirScrubberBlock.FACING);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        applyFacing(poseStack, facing);
        MachineModelRenderer.renderUnculled(MachineModelRenderer.model(BASE), poseStack,
                bufferSource, state, packedLight, packedOverlay);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(scrubber.rotation(partialTick)));
        MachineModelRenderer.renderUnculled(MachineModelRenderer.model(FAN), poseStack,
                bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AirScrubberBlockEntity scrubber) {
        return new AABB(scrubber.getBlockPos().getX(), scrubber.getBlockPos().getY(), scrubber.getBlockPos().getZ(),
                scrubber.getBlockPos().getX() + 1.0D, scrubber.getBlockPos().getY() + 2.0D,
                scrubber.getBlockPos().getZ() + 1.0D);
    }

    private static void applyFacing(PoseStack poseStack, Direction facing) {
        // 1.7.10 first rotated 180 degrees, then applied metadata 2/4/3/5.
        switch (facing) {
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case NORTH -> { }
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case UP, DOWN -> throw new IllegalStateException("Air scrubber has a vertical facing");
        }
    }
}

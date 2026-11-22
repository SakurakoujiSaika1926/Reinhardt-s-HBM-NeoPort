package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Exact pose/animation port of 1.7.10 {@code RenderTransporterRocket}. */
public final class TransporterRocketBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<TransporterRocketBlockEntity> {
    private static final ModelResourceLocation BASE = MachineModelRenderer.standalone("block/transporter_rocket_base");
    private static final ModelResourceLocation PIPE = MachineModelRenderer.standalone("block/transporter_rocket_pipe");
    private static final ModelResourceLocation ROCKET = MachineModelRenderer.standalone("block/transporter_rocket_miner");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    public TransporterRocketBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BASE);
        event.register(PIPE);
        event.register(ROCKET);
    }

    @Override
    public void render(TransporterRocketBlockEntity pad, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = pad.getBlockState();
        Direction facing = transporterFacing(state);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        applyLegacyFacing(poseStack, facing);
        STATIC_MESHES.render(BASE, poseStack, state, packedLight, packedOverlay);

        poseStack.pushPose();
        float engage = Mth.clamp(pipeEngage(pad, partialTick), 0.0F, 1.0F);
        poseStack.translate(0.0D, 0.75D, -0.75D);
        poseStack.mulPose(Axis.XP.rotationDegrees(engage * -30.0F));
        poseStack.translate(0.0D, -0.75D, 0.75D);
        STATIC_MESHES.render(PIPE, poseStack, state, packedLight, packedOverlay);
        poseStack.popPose();

        if (pad.launchTicks() < 100) {
            poseStack.pushPose();
            float y = 0.75F + Mth.clamp(pad.launchTicks() + (pad.hasRocket() ? -partialTick : partialTick), 0.0F, 200.0F);
            poseStack.translate(0.0D, y, 0.0D);
            STATIC_MESHES.render(ROCKET, poseStack, state, packedLight, packedOverlay);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TransporterRocketBlockEntity pad) {
        // The rocket is literally translated as high as 200 blocks by the
        // old TESR, so the renderer has to own that complete culling volume.
        BlockPos pos = pad.getBlockPos();
        return new AABB(pos.getX() - 2.0D, pos.getY(), pos.getZ() - 2.0D,
                pos.getX() + 3.0D, pos.getY() + 203.0D, pos.getZ() + 3.0D);
    }

    private static float pipeEngage(TransporterRocketBlockEntity pad, float interpolation) {
        if (pad.launchTicks() >= 0) return !pad.hasRocket() ? (pad.launchTicks() + interpolation) * 0.25F : 1.0F;
        return 1.0F - (-pad.launchTicks() - 1.0F + interpolation) * 0.25F;
    }

    private static Direction transporterFacing(BlockState state) {
        if (!state.hasProperty(LargeMachineBlock.FACING)) {
            throw new IllegalStateException("Transporter rocket block state is missing its facing property: " + state);
        }
        Direction facing = state.getValue(LargeMachineBlock.FACING);
        if (facing.getAxis().isVertical()) {
            throw new IllegalStateException("Transporter rocket has vertical facing: " + facing);
        }
        return facing;
    }

    private static void applyLegacyFacing(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case NORTH -> { }
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalStateException("Transporter rocket has vertical facing");
        }
    }
}

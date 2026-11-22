package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.block.AtmosphericEmitterBlock;
import com.reinhardt.hbm.blockentity.AtmosphericEmitterBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Literal modern pose port of {@code RenderAtmosphericEmitter}. */
public final class AtmosphericEmitterBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<AtmosphericEmitterBlockEntity> {
    private static final ModelResourceLocation BASE = MachineModelRenderer.standalone("block/machine_atmo_emitter_base");
    private static final ModelResourceLocation FAN = MachineModelRenderer.standalone("block/machine_atmo_emitter_fan");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    public AtmosphericEmitterBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BASE);
        event.register(FAN);
    }

    @Override
    public void render(AtmosphericEmitterBlockEntity emitter, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = emitter.getBlockState();
        if (!state.hasProperty(AtmosphericEmitterBlock.FACING)) {
            return;
        }
        poseStack.pushPose();
        applyLegacyWorldPose(poseStack, state.getValue(AtmosphericEmitterBlock.FACING));
        STATIC_MESHES.render(BASE, poseStack, state, packedLight, packedOverlay);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YN.rotationDegrees(emitter.fan(partialTick)));
        MachineModelRenderer.renderUnculled(MachineModelRenderer.model(FAN), poseStack,
                bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AtmosphericEmitterBlockEntity emitter) {
        // Exact TileEntityAtmosphericEmitter#getRenderBoundingBox.
        return new AABB(emitter.getBlockPos().getX() - 1.0D, emitter.getBlockPos().getY(),
                emitter.getBlockPos().getZ() - 1.0D, emitter.getBlockPos().getX() + 2.0D,
                emitter.getBlockPos().getY() + 3.0D, emitter.getBlockPos().getZ() + 2.0D);
    }

    static void applyLegacyWorldPose(PoseStack poseStack, Direction facing) {
        poseStack.translate(0.5D, 0.0D, 0.5D);
        switch (facing) {
            case NORTH -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case EAST -> { }
            case UP, DOWN -> throw new IllegalArgumentException("Atmospheric emitter facing must be horizontal: " + facing);
        }
        poseStack.translate(-0.5D, 0.0D, 0.5D);
    }
}

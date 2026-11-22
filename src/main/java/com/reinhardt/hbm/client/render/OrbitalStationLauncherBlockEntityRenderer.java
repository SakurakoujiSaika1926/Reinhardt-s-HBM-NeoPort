package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.OrbitalStationLauncherBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * The launcher is rendered by the same legacy TESR as the orbital port.  Only
 * its texture differs; the original uses the shared Port and ArmZP OBJ groups
 * and renders a constructed rocket below the port separately.
 */
public final class OrbitalStationLauncherBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<OrbitalStationLauncherBlockEntity> {
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final ModelResourceLocation PORT_MODEL = MachineModelRenderer.standalone("block/orbital_station_launcher_static");
    private static final ModelResourceLocation ARM_MODEL = MachineModelRenderer.standalone("block/orbital_station_launcher_arm");
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/models/machines/docking_port_launcher.png");

    public OrbitalStationLauncherBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(PORT_MODEL);
        event.register(ARM_MODEL);
    }

    @Override
    public void render(OrbitalStationLauncherBlockEntity launcher, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = launcher.getBlockState();
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.0F, 0.5F);
        applyLegacyRotation(poseStack, state.getValue(LargeMachineBlock.FACING));
        STATIC_MESHES.renderStandaloneTexture(PORT_MODEL, TEXTURE, poseStack, state, packedLight, packedOverlay);
        for (int arm = 0; arm < 4; arm++) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -1.75F, -2.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-launcher.armRotation(partialTick)));
            poseStack.translate(0.0F, 1.75F, 2.0F);
            STATIC_MESHES.renderStandaloneTexture(ARM_MODEL, TEXTURE, poseStack, state, packedLight, packedOverlay);
            poseStack.popPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        }
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(OrbitalStationLauncherBlockEntity launcher) {
        BlockPos pos = launcher.getBlockPos();
        return new AABB(pos.getX() - 2.0D, pos.getY() - 2.0D, pos.getZ() - 2.0D,
                pos.getX() + 3.0D, pos.getY() + 3.0D, pos.getZ() + 3.0D);
    }

    private static void applyLegacyRotation(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case NORTH -> { }
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalStateException("Orbital station launcher has vertical facing");
        }
    }
}

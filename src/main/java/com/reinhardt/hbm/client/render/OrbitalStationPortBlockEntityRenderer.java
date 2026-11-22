package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.OrbitalStationPortBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Exact source transform of {@code RenderOrbitalStation}.  The 1.7.10
 * renderer drew the port body once, then drew the single {@code ArmZP} OBJ
 * group four times while rotating the pose 90 degrees around Y.  Keeping
 * that split is significant: the other three arm groups in the source OBJ
 * are not rendered by the legacy renderer and must not become static copies.
 */
public final class OrbitalStationPortBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<OrbitalStationPortBlockEntity> {
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final ModelResourceLocation PORT_MODEL = MachineModelRenderer.standalone("block/orbital_station_port_static");
    private static final ModelResourceLocation ARM_MODEL = MachineModelRenderer.standalone("block/orbital_station_port_arm");
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/models/machines/docking_port.png");

    public OrbitalStationPortBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(PORT_MODEL);
        event.register(ARM_MODEL);
    }

    @Override
    public void render(OrbitalStationPortBlockEntity port, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = port.getBlockState();
        poseStack.pushPose();
        poseStack.translate(0.5F, 1.0F, 0.5F);
        applyLegacyRotation(poseStack, state.getValue(LargeMachineBlock.FACING));
        STATIC_MESHES.renderStandaloneTexture(PORT_MODEL, TEXTURE, poseStack, state, packedLight, packedOverlay);
        // RenderOrbitalStation: render ArmZP about the same hinge four times,
        // then turn the parent pose 90° for the next side.  RenderOrbitalStation
        // applies the interpolated arm angle with a negative X rotation.
        for (int arm = 0; arm < 4; arm++) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -1.75F, -2.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-port.armRotation(partialTick)));
            poseStack.translate(0.0F, 1.75F, 2.0F);
            STATIC_MESHES.renderStandaloneTexture(ARM_MODEL, TEXTURE, poseStack, state, packedLight, packedOverlay);
            poseStack.popPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        }
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(OrbitalStationPortBlockEntity port) {
        // RenderOrbitalStation deliberately advertised a five-block cube
        // around the core.  The source arm vertices extend below the core
        // origin, so a simple 5x2x5 footprint bound would cull it too early.
        int x = port.getBlockPos().getX();
        int y = port.getBlockPos().getY();
        int z = port.getBlockPos().getZ();
        return new AABB(x - 2.0D, y - 2.0D, z - 2.0D, x + 3.0D, y + 3.0D, z + 3.0D);
    }

    private static void applyLegacyRotation(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case NORTH -> { }
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalStateException("Orbital station port has vertical facing");
        }
    }
}

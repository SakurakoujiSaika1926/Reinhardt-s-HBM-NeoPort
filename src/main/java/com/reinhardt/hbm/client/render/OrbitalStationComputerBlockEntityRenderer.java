package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.OrbitalStationComputerBlock;
import com.reinhardt.hbm.blockentity.OrbitalStationComputerBlockEntity;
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
 * Direct client counterpart of {@code RenderOrbitalStationComputer}: the
 * legacy OBJ base is always visible, while its drive group appears only after
 * a VOTV drive has been accepted by the computer.
 */
public final class OrbitalStationComputerBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<OrbitalStationComputerBlockEntity> {
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final ModelResourceLocation BASE_MODEL =
            MachineModelRenderer.standalone("block/orbital_station_computer_base");
    private static final ModelResourceLocation DRIVE_MODEL =
            MachineModelRenderer.standalone("block/orbital_station_computer_drive");
    private static final ResourceLocation TEXTURE =
            ReinhardtsHBM.id("textures/models/machines/spaceship_computer.png");

    public OrbitalStationComputerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BASE_MODEL);
        event.register(DRIVE_MODEL);
    }

    @Override
    public void render(OrbitalStationComputerBlockEntity computer, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = computer.getBlockState();
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        applyLegacyRotation(poseStack, state.getValue(OrbitalStationComputerBlock.FACING));
        STATIC_MESHES.renderStandaloneTexture(BASE_MODEL, TEXTURE, poseStack, state, packedLight, packedOverlay);
        if (computer.hasDrive()) {
            STATIC_MESHES.renderStandaloneTexture(DRIVE_MODEL, TEXTURE, poseStack, state, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(OrbitalStationComputerBlockEntity computer) {
        BlockPos pos = computer.getBlockPos();
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0D, pos.getY() + 2.0D, pos.getZ() + 1.0D);
    }

    private static void applyLegacyRotation(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case NORTH -> { }
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalStateException("Orbital station computer has vertical facing");
        }
    }
}

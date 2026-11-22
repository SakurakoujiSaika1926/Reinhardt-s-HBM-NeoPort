package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.block.AlgaeFilmBlock;
import com.reinhardt.hbm.blockentity.AlgaeFilmBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Renders the original algae-film OBJ at its old centered block-space origin. */
public final class AlgaeFilmBlockEntityRenderer implements BlockEntityRenderer<AlgaeFilmBlockEntity> {
    private static final ModelResourceLocation MODEL = MachineModelRenderer.standalone("block/algae_film_world");

    public AlgaeFilmBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
    }

    @Override
    public void render(AlgaeFilmBlockEntity film, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = film.getBlockState();
        Direction facing = state.getValue(AlgaeFilmBlock.FACING);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        switch (facing) {
            // Match the 1.7.10 renderer: metadata 2 (north) was the unrotated OBJ.
            case NORTH -> { }
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalStateException("Algae film has a vertical facing");
        }
        MachineModelRenderer.renderUnculled(MachineModelRenderer.model(MODEL), poseStack,
                bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
    }
}

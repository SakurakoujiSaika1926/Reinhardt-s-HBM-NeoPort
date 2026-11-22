package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.blockentity.MilkReformerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Renders the original six-block-tall milker OBJ over its 3x3 dummy footprint. */
public final class MilkReformerBlockEntityRenderer implements LongRangeBlockEntityRenderer<MilkReformerBlockEntity> {
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final ModelResourceLocation MODEL = MachineModelRenderer.standalone("block/machine_milk_reformer_world");

    public MilkReformerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
    }

    @Override
    public void render(MilkReformerBlockEntity reformer, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = reformer.getBlockState();
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        STATIC_MESHES.render(MODEL, poseStack, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(MilkReformerBlockEntity reformer) {
        return new AABB(
                reformer.getBlockPos().getX() - 1.5D,
                reformer.getBlockPos().getY(),
                reformer.getBlockPos().getZ() - 1.5D,
                reformer.getBlockPos().getX() + 2.5D,
                reformer.getBlockPos().getY() + 6.5D,
                reformer.getBlockPos().getZ() + 2.5D
        );
    }
}

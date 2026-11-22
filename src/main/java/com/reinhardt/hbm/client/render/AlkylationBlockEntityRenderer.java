package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.AlkylationBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class AlkylationBlockEntityRenderer implements LongRangeBlockEntityRenderer<AlkylationBlockEntity> {
    private static final ModelResourceLocation MODEL = MachineModelRenderer.standalone("block/machine_alkylation");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final AABB[] LOCAL_BOUNDS = buildBounds();

    public AlkylationBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
    }

    @Override
    public void render(AlkylationBlockEntity machine, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = machine.getBlockState();
        Direction facing = state.getValue(LargeMachineBlock.FACING);
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(switch (facing) {
            case NORTH -> com.mojang.math.Axis.YP.rotationDegrees(0.0F);
            case WEST -> com.mojang.math.Axis.YP.rotationDegrees(90.0F);
            case SOUTH -> com.mojang.math.Axis.YP.rotationDegrees(180.0F);
            case EAST -> com.mojang.math.Axis.YP.rotationDegrees(270.0F);
            case UP, DOWN -> throw new IllegalStateException("Alkylation unit facing must be horizontal");
        });
        STATIC_MESHES.render(MODEL, poseStack, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AlkylationBlockEntity machine) {
        Direction facing = machine.getBlockState().getValue(LargeMachineBlock.FACING);
        return LOCAL_BOUNDS[facing.ordinal()].move(machine.getBlockPos());
    }

    private static AABB[] buildBounds() {
        AABB[] bounds = new AABB[Direction.values().length];
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            PoseStack poseStack = new PoseStack();
            poseStack.translate(0.5F, 0.0F, 0.5F);
            poseStack.mulPose(switch (facing) {
                case NORTH -> com.mojang.math.Axis.YP.rotationDegrees(0.0F);
                case WEST -> com.mojang.math.Axis.YP.rotationDegrees(90.0F);
                case SOUTH -> com.mojang.math.Axis.YP.rotationDegrees(180.0F);
                case EAST -> com.mojang.math.Axis.YP.rotationDegrees(270.0F);
                case UP, DOWN -> throw new IllegalStateException("Alkylation unit facing must be horizontal");
            });
            bounds[facing.ordinal()] = RenderBounds.transformedBox(
                    net.minecraft.core.BlockPos.ZERO, poseStack,
                    -1.5001F, 0.0F, -2.5001F, 1.5001F, 4.0F, 2.5001F);
        }
        return bounds;
    }
}

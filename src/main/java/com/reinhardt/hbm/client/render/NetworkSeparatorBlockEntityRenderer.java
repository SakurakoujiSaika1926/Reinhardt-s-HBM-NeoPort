package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.NetworkSeparatorBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/** Dedicated renderer for the original network separator OBJ. */
public final class NetworkSeparatorBlockEntityRenderer implements LongRangeBlockEntityRenderer<NetworkSeparatorBlockEntity> {
    private static final ResourceLocation MODEL = ReinhardtsHBM.id("models/obj/network/network_separator.obj");
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/models/network/network_separator.png");
    private static final EntityObjMesh MESH = EntityObjMesh.load(MODEL);
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final AABB[] LOCAL_BOUNDS = buildBounds();

    public NetworkSeparatorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(NetworkSeparatorBlockEntity separator, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = separator.getBlockState().getValue(LargeMachineBlock.FACING);
        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(rotation(facing)));
        MESH.renderCachedAll(STATIC_MESHES, TEXTURE, pose, packedLight,
                OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
    }

    public static void renderItem(ItemDisplayContext context, PoseStack pose,
                                  MultiBufferSource buffers, int packedLight, int packedOverlay) {
        pose.pushPose();
        pose.translate(0.5D, -3.0D / 16.0D, 0.5D);
        pose.scale(5.0F / 16.0F, 5.0F / 16.0F, 5.0F / 16.0F);
        MESH.renderCachedAll(STATIC_MESHES, TEXTURE, pose, packedLight,
                OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
    }

    private static float rotation(Direction facing) {
        return switch (facing) {
            case NORTH -> 90.0F;
            case WEST -> 180.0F;
            case SOUTH -> 270.0F;
            case EAST -> 0.0F;
            case UP, DOWN -> 0.0F;
        };
    }

    private static AABB[] buildBounds() {
        AABB[] bounds = new AABB[Direction.values().length];
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST}) {
            PoseStack pose = new PoseStack();
            pose.translate(0.5D, 0.0D, 0.5D);
            pose.mulPose(Axis.YP.rotationDegrees(rotation(facing)));
            bounds[facing.ordinal()] = RenderBounds.transformedBox(
                    BlockPos.ZERO, pose,
                    -0.5F, 0.0F, -1.5F, 0.5F, 2.0F, 1.5F);
        }
        return bounds;
    }

    @Override
    public AABB getRenderBoundingBox(NetworkSeparatorBlockEntity separator) {
        Direction facing = separator.getBlockState().getValue(LargeMachineBlock.FACING);
        return LOCAL_BOUNDS[facing.ordinal()].move(separator.getBlockPos());
    }
}

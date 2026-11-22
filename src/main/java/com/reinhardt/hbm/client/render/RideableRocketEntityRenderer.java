package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.entity.RideableRocketEntity;
import com.reinhardt.hbm.item.RideableRocketData;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Renders the same assembled part hierarchy used by the old pad/VAB preview. */
public final class RideableRocketEntityRenderer extends EntityRenderer<RideableRocketEntity> {
    public RideableRocketEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RideableRocketEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        RideableRocketData rocket = RideableRocketData.read(entity.rocketStack());
        if (rocket != null) {
            poseStack.pushPose();
            poseStack.translate(0.0D, -entity.getBbHeight() * 0.5D, 0.0D);
            MissileMultipartRenderer.renderRideableRocket(Blocks.IRON_BLOCK.defaultBlockState(), poseStack, buffers,
                    packedLight, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, rocket, true);
            poseStack.popPose();
        }
        super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public boolean shouldRender(RideableRocketEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(entity,
                new AABB(-2.0D, 0.0D, -2.0D, 2.0D, entity.getBbHeight() + 1.0D, 2.0D)
                        .move(entity.getX(), entity.getY(), entity.getZ()),
                frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(RideableRocketEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

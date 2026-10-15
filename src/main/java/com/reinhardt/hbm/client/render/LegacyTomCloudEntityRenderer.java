package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyTomCloudEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/** Direct geometry port of 1.7.10 RenderCloudTom's expanding, textured cone. */
public final class LegacyTomCloudEntityRenderer extends EntityRenderer<LegacyTomCloudEntity> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/entity/tomblast.png");
    private static final int SEGMENTS = 16;

    public LegacyTomCloudEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacyTomCloudEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        float scale = entity.age(partialTick);
        float textureMotion = -((Minecraft.getInstance().player == null
                ? entity.tickCount
                : Minecraft.getInstance().player.tickCount) + partialTick) * 0.05F;
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();
        float angle = (float) (Math.PI * 2.0D / SEGMENTS);

        for (int segment = 0; segment < SEGMENTS; segment++) {
            float segmentAngle = angle * segment;
            float nextAngle = segmentAngle + angle;
            for (int layer = 0; layer < 5; layer++) {
                float modifier = 1.0F - layer * 0.025F;
                float height = 20.0F + layer * 10.0F;
                // RenderCloudTom calculated 1D / 0 for the first UV strip.
                // Modern vertex buffers require finite values; zero is the
                // corresponding clamped texture coordinate.
                float offset = layer == 0 ? 0.0F : 1.0F / layer;
                float x0 = (float) Math.cos(segmentAngle) * scale * modifier;
                float z0 = (float) Math.sin(segmentAngle) * scale * modifier;
                float x1 = (float) Math.cos(nextAngle) * scale * modifier;
                float z1 = (float) Math.sin(nextAngle) * scale * modifier;

                vertex(consumer, pose, matrix, x0, height, z0, 0.0F, 1.0F + offset + textureMotion, 0);
                vertex(consumer, pose, matrix, x0, -20.0F, z0, 0.0F, offset + textureMotion, 255);
                vertex(consumer, pose, matrix, x1, -20.0F, z1, 1.0F, offset + textureMotion, 255);
                vertex(consumer, pose, matrix, x1, height, z1, 1.0F, 1.0F + offset + textureMotion, 0);
            }
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(LegacyTomCloudEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        double radius = entity.maxAge();
        AABB bounds = new AABB(entity.getX() - radius, entity.getY() - 20.0D, entity.getZ() - radius,
                entity.getX() + radius, entity.getY() + 60.0D, entity.getZ() + radius);
        return EntityRenderBounds.shouldRender(entity, bounds, frustum, cameraX, cameraY, cameraZ);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, Matrix4f matrix,
                               float x, float y, float z, float u, float v, int alpha) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(255, 255, 255, alpha)
                .setUv(u, v)
                .setOverlay(0)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyTomCloudEntity entity) {
        return TEXTURE;
    }
}

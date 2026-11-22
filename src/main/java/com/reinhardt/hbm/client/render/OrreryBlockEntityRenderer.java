package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.OrreryBlockEntity;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Exact geometry layout from {@code RenderOrrery}/{@code OrreryPronter}.
 * Planet coordinates deliberately use the old X/Z/Y component order because
 * the pre-flattening tessellator did the same swap when rendering its model
 * view.
 */
public final class OrreryBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<OrreryBlockEntity> {
    static final ResourceLocation KERBOL = texture("kerbol");
    private static final double ORRERY_MAX_RADIUS = 20_000.0D;

    public OrreryBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(OrreryBlockEntity orrery, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (orrery.getLevel() == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);

        // Old RenderOrrery enables additive blending and forces lightmap
        // 240,240.  RenderType.eyes is the existing modern bridge for that
        // exact full-bright/additive standalone-texture pass.
        renderTexturedCube(poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay,
                KERBOL, 0.375F, 0.625F);

        double sunRadius = LegacySolarSystem.require("kerbol").radiusKm();
        poseStack.scale((float) (1.0D / Math.min(sunRadius, ORRERY_MAX_RADIUS)),
                (float) (1.0D / Math.min(sunRadius, ORRERY_MAX_RADIUS)),
                (float) (1.0D / Math.min(sunRadius, ORRERY_MAX_RADIUS)));
        for (LegacySolarSystem.OrreryMetric metric : LegacySolarSystem.orreryMetrics(
                orrery.getLevel().getGameTime(), partialTick)) {
            renderBody(metric, poseStack, bufferSource, packedOverlay);
        }
        poseStack.popPose();
    }

    private static void renderBody(LegacySolarSystem.OrreryMetric metric, PoseStack poseStack,
                                   MultiBufferSource bufferSource, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(metric.x(), metric.z(), metric.y());
        double radius = metric.body().radiusKm();
        if (radius < 2_000.0D) {
            radius = (radius / 63.0D) * (radius / 63.0D) + 1_000.0D;
        }
        poseStack.scale((float) radius, (float) radius, (float) radius);
        renderTexturedCube(poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay,
                texture(metric.body().name()), 0.0F, 1.0F);
        poseStack.popPose();

        float[] color = metric.body().color();
        VertexConsumer lines = bufferSource.getBuffer(RenderType.lines());
        java.util.List<LegacySolarSystem.OrreryVector> path = metric.orbitalPath();
        for (int index = 1; index < path.size(); index++) {
            line(lines, poseStack.last(), path.get(index - 1), path.get(index), color);
        }
        if (!path.isEmpty()) {
            line(lines, poseStack.last(), path.get(path.size() - 1), path.get(0), color);
        }
    }

    private static void line(VertexConsumer consumer, PoseStack.Pose pose,
                             LegacySolarSystem.OrreryVector from, LegacySolarSystem.OrreryVector to,
                             float[] color) {
        int red = Math.round(color[0] * 255.0F);
        int green = Math.round(color[1] * 255.0F);
        int blue = Math.round(color[2] * 255.0F);
        lineVertex(consumer, pose, from.x(), from.z(), from.y(), red, green, blue);
        lineVertex(consumer, pose, to.x(), to.z(), to.y(), red, green, blue);
    }

    private static void lineVertex(VertexConsumer consumer, PoseStack.Pose pose,
                                   double x, double y, double z, int red, int green, int blue) {
        consumer.addVertex(pose, (float) x, (float) y, (float) z)
                .setColor(red, green, blue, 255)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    static void renderTexturedCube(PoseStack poseStack, MultiBufferSource bufferSource,
                                   int packedLight, int packedOverlay, ResourceLocation texture,
                                   float uvMinimum, float uvMaximum) {
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.eyes(texture));
        PoseStack.Pose pose = poseStack.last();
        float minimum = -0.5F;
        float maximum = 0.5F;
        face(consumer, pose, packedLight, packedOverlay,
                minimum, maximum, minimum, maximum, maximum, minimum, maximum, minimum, minimum,
                minimum, minimum, minimum, uvMinimum, uvMaximum, 0.0F, 0.0F, -1.0F);
        face(consumer, pose, packedLight, packedOverlay,
                minimum, maximum, maximum, minimum, maximum, minimum, minimum, minimum, minimum,
                minimum, minimum, maximum, uvMinimum, uvMaximum, -1.0F, 0.0F, 0.0F);
        face(consumer, pose, packedLight, packedOverlay,
                maximum, maximum, maximum, minimum, maximum, maximum, minimum, minimum, maximum,
                maximum, minimum, maximum, uvMinimum, uvMaximum, 0.0F, 0.0F, 1.0F);
        face(consumer, pose, packedLight, packedOverlay,
                maximum, maximum, minimum, maximum, maximum, maximum, maximum, minimum, maximum,
                maximum, minimum, minimum, uvMinimum, uvMaximum, 1.0F, 0.0F, 0.0F);
        face(consumer, pose, packedLight, packedOverlay,
                minimum, minimum, minimum, maximum, minimum, minimum, maximum, minimum, maximum,
                minimum, minimum, maximum, uvMinimum, uvMaximum, 0.0F, -1.0F, 0.0F);
        face(consumer, pose, packedLight, packedOverlay,
                maximum, maximum, minimum, minimum, maximum, minimum, minimum, maximum, maximum,
                maximum, maximum, maximum, uvMinimum, uvMaximum, 0.0F, 1.0F, 0.0F);
    }

    private static void face(VertexConsumer consumer, PoseStack.Pose pose, int packedLight, int packedOverlay,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float uvMinimum, float uvMaximum, float normalX, float normalY, float normalZ) {
        vertex(consumer, pose, packedLight, packedOverlay, ax, ay, az, uvMaximum, uvMaximum, normalX, normalY, normalZ);
        vertex(consumer, pose, packedLight, packedOverlay, bx, by, bz, uvMinimum, uvMaximum, normalX, normalY, normalZ);
        vertex(consumer, pose, packedLight, packedOverlay, cx, cy, cz, uvMinimum, uvMinimum, normalX, normalY, normalZ);
        vertex(consumer, pose, packedLight, packedOverlay, dx, dy, dz, uvMaximum, uvMinimum, normalX, normalY, normalZ);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, int packedLight, int packedOverlay,
                               float x, float y, float z, float u, float v,
                               float normalX, float normalY, float normalZ) {
        Matrix4f matrix = pose.pose();
        consumer.addVertex(matrix, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, normalX, normalY, normalZ);
    }

    static ResourceLocation texture(String body) {
        return ReinhardtsHBM.id("textures/misc/space/" + body + ".png");
    }

    @Override
    public AABB getRenderBoundingBox(OrreryBlockEntity orrery) {
        // Literal BlockOrrery.TileEntityOrrery#getRenderBoundingBox values.
        return new AABB(orrery.getBlockPos().getX() - 49.0D, orrery.getBlockPos().getY() - 19.0D,
                orrery.getBlockPos().getZ() - 49.0D, orrery.getBlockPos().getX() + 50.0D,
                orrery.getBlockPos().getY() + 20.0D, orrery.getBlockPos().getZ() + 50.0D);
    }

    @Override
    public int getViewDistance() {
        // 1.7.10's getMaxRenderDistanceSquared returns 65536.
        return 256;
    }
}

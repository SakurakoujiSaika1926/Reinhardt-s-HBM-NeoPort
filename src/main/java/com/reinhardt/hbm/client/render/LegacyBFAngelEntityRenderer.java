package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyBFAngelEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Faithful RenderBFA transform and six independently animated wing groups. */
public final class LegacyBFAngelEntityRenderer extends EntityRenderer<LegacyBFAngelEntity> {
    private static final EntityObjMesh MODEL = EntityObjMesh.load(
            ReinhardtsHBM.id("models/obj/entity/balefire_angel.obj"));
    private static final double BODY_CENTER_RADIUS = Math.sqrt(1.0D + 2.4D * 2.4D + 1.0D);
    private static final double FLASH_CENTER_RADIUS = Math.sqrt(1.0D + 3.2D * 3.2D + 1.0D);
    private static final double VISUAL_RADIUS = Math.max(
            MODEL.maximumFaceRadius(0.0D, 0.0D, 0.0D) * 2.0D + BODY_CENTER_RADIUS,
            FLASH_CENTER_RADIUS + Math.hypot(11.2D, 1.6D));
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/entity/bfa_body.png");
    private static final RenderType FLASH = RenderType.create(
            "reinhardtshbm_bfa_flash", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES, 4096, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.MAIN_TARGET)
                    .createCompositeState(false));

    public LegacyBFAngelEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacyBFAngelEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        double time = entity.tickCount + partialTick;
        double cy0 = Math.sin(time * 0.3D % (Math.PI * 2.0D));
        double cy1 = Math.sin(time * 0.25D % (Math.PI * 2.0D) - Math.PI * 0.2D);
        double cy2 = Math.sin(time * 0.3D % (Math.PI * 2.0D) - Math.PI * 0.4D);
        poseStack.pushPose();
        poseStack.translate(0.0D, 1.0D, 0.0D);
        float renderYaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float renderPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(-renderYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(renderPitch));
        renderFlash(poseStack, bufferSource.getBuffer(FLASH), (float) ((time + partialTick) * 0.06D));

        poseStack.pushPose();
        poseStack.scale(2.0F, 2.0F, 2.0F);
        poseStack.translate(0.5D, 0.2D, 0.5D);
        poseStack.translate(0.0D, 0.5D, 0.0D);
        var consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        MODEL.renderGroup("eye", poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
        MODEL.renderGroup("body", poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
        renderWing(poseStack, bufferSource, "wingL1", cy0 * 2.0D, cy0 * 20.0D, false);
        renderWing(poseStack, bufferSource, "wingR1", cy0 * -2.0D, cy0 * -20.0D, false);
        renderWing(poseStack, bufferSource, "wingL2", cy1 * 5.0D, cy1 * 20.0D, false);
        renderWing(poseStack, bufferSource, "wingR2", cy1 * -5.0D, cy1 * -20.0D, false);
        renderWing(poseStack, bufferSource, "wingL3", cy1 * 5.0D, cy2 * 20.0D, true);
        renderWing(poseStack, bufferSource, "wingR3", cy1 * -5.0D, cy2 * -20.0D, true);
        poseStack.popPose();
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void renderWing(PoseStack poseStack, MultiBufferSource source, String group,
                                   double roll, double yaw, boolean pitchAxis) {
        poseStack.pushPose();
        poseStack.mulPose((pitchAxis ? Axis.XP : Axis.ZP).rotationDegrees((float) roll));
        poseStack.mulPose(Axis.YP.rotationDegrees((float) yaw));
        MODEL.renderGroup(group, poseStack, source.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                LightTexture.FULL_BRIGHT, 0, 0xFFFFFFFF);
        poseStack.popPose();
    }

    private static void renderFlash(PoseStack poseStack, VertexConsumer consumer, float seed) {
        java.util.Random random = new java.util.Random(425L);
        poseStack.pushPose();
        poseStack.translate(1.0D, 2.2D, 1.0D);
        for (int index = 0; index < 64; index++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * 360.0F + seed));
            poseStack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F + seed));
            poseStack.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * 360.0F + seed));
            float height = (random.nextFloat() * 20.0F + 15.0F) * 0.32F;
            float radius = (random.nextFloat() * 2.0F + 3.0F) * 0.32F;
            float[][] points = {
                    {0.0F, 0.0F, 0.0F},
                    {-0.866F * radius, height, -0.5F * radius},
                    {0.866F * radius, height, -0.5F * radius},
                    {0.0F, height, radius}
            };
            triangle(consumer, poseStack, points[0], points[1], points[2]);
            triangle(consumer, poseStack, points[0], points[2], points[3]);
            triangle(consumer, poseStack, points[0], points[3], points[1]);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer consumer, PoseStack poseStack, float x, float y, float z,
                               float red, float green, float blue, float alpha) {
        consumer.addVertex(poseStack.last(), x, y, z)
                .setColor(red, green, blue, alpha);
    }

    private static void triangle(VertexConsumer consumer, PoseStack poseStack, float[] a, float[] b, float[] c) {
        vertex(consumer, poseStack, a[0], a[1], a[2], 1.0F, 0.6F, 0.6F, 0.32F);
        vertex(consumer, poseStack, b[0], b[1], b[2], 0.1F, 0.6F, 0.1F, 0.0F);
        vertex(consumer, poseStack, c[0], c[1], c[2], 0.1F, 0.6F, 0.1F, 0.0F);
    }

    @Override
    public boolean shouldRender(LegacyBFAngelEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        var bounds = EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), VISUAL_RADIUS);
        return EntityRenderBounds.shouldRender(entity, bounds, frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyBFAngelEntity entity) {
        return TEXTURE;
    }
}

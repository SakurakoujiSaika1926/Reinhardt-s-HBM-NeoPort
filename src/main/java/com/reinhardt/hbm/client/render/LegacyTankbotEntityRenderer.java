package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyTankbotEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Direct group-by-group OBJ port of {@code RenderTankbot.ModelTankbot}.
 * The articulated chassis is not replaceable by a static item-model render:
 * every leg and the independently aimed turret had an authored transform in
 * the Space Travel source branch.
 */
public final class LegacyTankbotEntityRenderer extends EntityRenderer<LegacyTankbotEntity> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/entity/robtex.png");
    private static final EntityObjMesh MESH =
            EntityObjMesh.load(ReinhardtsHBM.id("models/obj/entity/tankbot.obj"));
    private static final double MAXIMUM_LOCAL_RADIUS = maximumAnimatedRadius();

    public LegacyTankbotEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacyTankbotEntity entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource bufferSource, int packedLight) {
        pose.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        // RenderLivingBase's normalization, followed verbatim by the source
        // ModelTankbot X-rotation, origin offset and twofold model scale.
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0D, -1.5078125D, 0.0D);
        pose.mulPose(Axis.XP.rotationDegrees(180.0F));
        pose.translate(0.0D, -1.5D, 0.0D);
        pose.scale(2.0F, 2.0F, 2.0F);

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        float cycle = entity.walkAnimation.position(partialTick);
        double cy2 = Math.sin(cycle % (Math.PI * 2.0D) - Math.PI);
        double cy3 = Math.sin(cycle % (Math.PI * 2.0D) - Math.PI * 0.75D);
        part("body", pose, consumer, packedLight);

        renderLeg("front2", 0.25D, 0.625D, 0.0625D,
                10.0D - cy3 * 10.0D, Axis.YP, cy2 * -2.0D, Axis.ZP, pose, consumer, packedLight);
        renderLeg("front1", 0.25D, 0.625D, 0.4375D,
                cy3 - cy2 * 10.0D, Axis.YP, cy2 - cy3 * -2.0D, Axis.ZP, pose, consumer, packedLight);
        renderLeg("back1", 0.25D, 0.625D, 0.9375D,
                cy3 - cy2 * 10.0D, Axis.YP, cy2 - cy3 * -2.0D, Axis.ZP, pose, consumer, packedLight);
        renderLeg("back2", 0.25D, 0.625D, 0.9375D,
                cy2 - cy3 * 5.0D, Axis.YP, cy2 * 2.0D, Axis.XP, pose, consumer, packedLight);

        pose.pushPose();
        // ModelTankbot used -headTargetYaw + rotationYawHead, then -90°.
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        pose.mulPose(Axis.YP.rotationDegrees(-entity.turretYaw(partialTick) + headYaw));
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        part("head", pose, consumer, packedLight);
        part("barrelbottom", pose, consumer, packedLight);
        part("barreltop", pose, consumer, packedLight);
        pose.popPose();
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(LegacyTankbotEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(
                entity, visualBounds(entity), frustum, cameraX, cameraY, cameraZ);
    }

    private static AABB visualBounds(LegacyTankbotEntity entity) {
        return EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), MAXIMUM_LOCAL_RADIUS);
    }

    private static double maximumAnimatedRadius() {
        double maximum = MESH.maximumFaceRadius(0.0D, 0.0D, 0.0D);
        maximum = Math.max(maximum, rotatedLegRadius(0.25D, 0.625D, 0.0625D));
        maximum = Math.max(maximum, rotatedLegRadius(0.25D, 0.625D, 0.4375D));
        maximum = Math.max(maximum, rotatedLegRadius(0.25D, 0.625D, 0.9375D));
        // Every local leg rotation preserves the vertex-to-pivot distance;
        // the source applies its final uniform x2 scale and leaves an exact
        // 1/128-block root-origin offset.
        double unitRoundoff = 0x1.0p-24;
        double gamma96 = 96.0D * unitRoundoff / (1.0D - 96.0D * unitRoundoff);
        return Math.nextUp((2.0D * maximum + 1.0D / 128.0D) * (1.0D + gamma96));
    }

    private static double rotatedLegRadius(double pivotX, double pivotY, double pivotZ) {
        return Math.sqrt(pivotX * pivotX + pivotY * pivotY + pivotZ * pivotZ)
                + MESH.maximumFaceRadius(pivotX, pivotY, pivotZ);
    }

    private static void renderLeg(String name, double pivotX, double pivotY, double pivotZ,
                                  double firstAngle, Axis firstAxis, double secondAngle, Axis secondAxis,
                                  PoseStack pose, VertexConsumer consumer, int light) {
        pose.pushPose();
        pose.translate(pivotX, pivotY, pivotZ);
        pose.mulPose(firstAxis.rotationDegrees((float) firstAngle));
        pose.mulPose(secondAxis.rotationDegrees((float) secondAngle));
        pose.translate(-pivotX, -pivotY, -pivotZ);
        part(name + "foot", pose, consumer, light);
        part(name + "leg", pose, consumer, light);
        part(name + "knee", pose, consumer, light);
        pose.popPose();
    }

    private static void part(String name, PoseStack pose, VertexConsumer consumer, int light) {
        MESH.renderGroup(name, pose, consumer, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                0xFFFFFFFF);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyTankbotEntity entity) {
        return TEXTURE;
    }
}

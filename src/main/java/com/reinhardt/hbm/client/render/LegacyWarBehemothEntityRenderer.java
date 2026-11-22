package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyWarBehemothEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Literal OBJ/group transform port of the Space Travel War Behemoth model. */
public final class LegacyWarBehemothEntityRenderer extends EntityRenderer<LegacyWarBehemothEntity> {
    private static final ResourceLocation BODY = ReinhardtsHBM.id("textures/entity/wm_body.png");
    private static final ResourceLocation EYE = ReinhardtsHBM.id("textures/entity/wm_eye.png");
    private static final ResourceLocation HELMET = ReinhardtsHBM.id("textures/entity/wm_helmet.png");
    private static final ResourceLocation LEG = ReinhardtsHBM.id("textures/entity/wm_leg.png");
    private static final ResourceLocation KNEE = ReinhardtsHBM.id("textures/entity/wm_knee.png");
    private static final ResourceLocation HIP = ReinhardtsHBM.id("textures/entity/wm_hip.png");
    private static final EntityObjMesh MESH =
            EntityObjMesh.load(ReinhardtsHBM.id("models/obj/entity/war_machine.obj"));
    private static final double MAXIMUM_LEG_CHAIN_TRANSLATION = Math.sqrt(8.5D * 8.5D + 0.5D * 0.5D)
            + Math.sqrt(8.6D * 8.6D + 0.5D * 0.5D) + 1.8D
            + Math.sqrt(6.7D * 6.7D + 0.5D * 0.5D) * 2.0D + 5.6D
            + Math.sqrt(1.0D + 0.5D * 0.5D);
    private static final double MAXIMUM_VISUAL_RADIUS = maximumVisualRadius();

    public LegacyWarBehemothEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacyWarBehemothEntity entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource bufferSource, int packedLight) {
        pose.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(0.0D, -1.5078125D, 0.0D);
        // ModelBehemoth.render and renderModel setup, exactly in source order.
        pose.mulPose(Axis.XP.rotationDegrees(180.0F));
        pose.translate(0.0D, -1.5D, 0.0D);
        pose.scale(1.2F, 1.2F, 1.2F);
        pose.translate(0.0D, -0.5D, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(-180.0F));

        renderUpperBody(entity, partialTick, pose, bufferSource, packedLight);

        double walkCycle = entity.walkAnimation.position(partialTick);
        double stepTime = walkCycle * 0.25D;
        double leftFootY = Math.max(Math.sin(stepTime) * 5.5D - 2.0D, 7.0D);
        double leftFootX = Math.sin(stepTime) * 2.5D + 5.0D;
        double leftFootZ = Math.cos(stepTime) * 2.5D + 1.5D;
        double rightFootY = Math.max(Math.sin(stepTime + Math.PI) * 5.5D - 4.0D, 7.0D);
        double rightFootX = Math.sin(stepTime + Math.PI) * 2.5D + 5.0D;
        double rightFootZ = Math.cos(stepTime + Math.PI) * 2.5D + 1.5D;

        renderLegIk("right", rightFootX, rightFootY, rightFootZ, pose, bufferSource, packedLight);
        renderLegIk("left", leftFootX, leftFootY, leftFootZ, pose, bufferSource, packedLight);
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(LegacyWarBehemothEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(
                entity, visualBounds(entity), frustum, cameraX, cameraY, cameraZ);
    }

    private static AABB visualBounds(LegacyWarBehemothEntity entity) {
        return EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), MAXIMUM_VISUAL_RADIUS);
    }

    private static double maximumVisualRadius() {
        // The source's nested leg IK has no translation derived from the
        // animated target; target values select rotations only. Summing its
        // literal pivot translations thus bounds every legal pose. The upper
        // body pivots total less than this chain, and all later rotations are
        // norm-preserving.
        double rootScale = 1.2D;
        double rootOriginOffset = 0.5921875D;
        double unitRoundoff = 0x1.0p-24;
        double gamma160 = 160.0D * unitRoundoff / (1.0D - 160.0D * unitRoundoff);
        return Math.nextUp((rootScale * (MESH.maximumFaceRadius(0.0D, 0.0D, 0.0D)
                + MAXIMUM_LEG_CHAIN_TRANSLATION) + rootOriginOffset) * (1.0D + gamma160));
    }

    private static void renderUpperBody(LegacyWarBehemothEntity entity, float partialTick, PoseStack pose,
                                        MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.0D, 8.6D, 0.5D);
        pose.mulPose(Axis.XP.rotationDegrees(-entity.cannonPitch(partialTick)));
        pose.translate(0.0D, -8.7D, -0.5D);
        VertexConsumer body = buffers.getBuffer(RenderType.entityCutoutNoCull(BODY));
        part("body", pose, body, light);
        part("hatch1", pose, body, light);
        part("hatch2", pose, body, light);
        part("gun", pose, body, light);
        part("helmet", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HELMET)), light);
        part("eye", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(EYE)), light);
        pose.popPose();
    }

    /** ModelBehemoth#renderLegIK, including its nonstandard original IK math. */
    private static void renderLegIk(String leg, double targetFootX, double targetFootY, double targetFootZ,
                                    PoseStack pose, MultiBufferSource buffers, int light) {
        double thighLength = 6.0D;
        double shinLength = 8.0D;
        double deltaX = targetFootX;
        double deltaY = targetFootY - 8.5D;
        double deltaZ = targetFootZ - 1.5D;
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        double cosKneeAngle = (thighLength * thighLength + shinLength * shinLength - distance * distance)
                / (2.0D * thighLength * shinLength);
        double kneeAngle = Math.acos(cosKneeAngle);
        double hipAngle = Math.atan2(deltaY, deltaX)
                - Math.atan2(shinLength * Math.sin(kneeAngle), thighLength + shinLength * Math.cos(kneeAngle));
        boolean right = "right".equals(leg);

        pose.pushPose();
        pose.translate(0.0D, 8.5D, 0.5D);
        pose.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(hipAngle)));
        pose.translate(0.0D, -8.6D, -0.5D);
        part(right ? "hip_right" : "hip_left", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HIP)), light);
        pose.translate(0.0D, 8.6D, 0.5D);

        pose.pushPose();
        pose.translate(0.0D, -1.8D, 0.0D);
        pose.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(kneeAngle)));
        pose.translate(0.0D, -6.7D, -0.5D);
        part(right ? "knee_right" : "knee_left", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(KNEE)), light);
        pose.translate(0.0D, 6.7D, 0.5D);
        pose.translate(0.0D, -5.6D, 0.0D);
        pose.mulPose(Axis.XP.rotationDegrees((float) (cosKneeAngle * (-90.0D / Math.PI))));
        pose.translate(0.0D, -1.0D, -0.5D);
        part(right ? "leg_right" : "leg_left", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(LEG)), light);
        pose.popPose();
        pose.popPose();
    }

    private static void part(String name, PoseStack pose, VertexConsumer consumer, int light) {
        MESH.renderGroup(name, pose, consumer, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyWarBehemothEntity entity) {
        return BODY;
    }
}

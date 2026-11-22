package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyCombatDropPodEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Source OBJ draw path for the falling capsule and animated opened hatches. */
public final class LegacyCombatDropPodEntityRenderer extends EntityRenderer<LegacyCombatDropPodEntity> {
    private static final EntityObjMesh MODEL = EntityObjMesh.load(
            ReinhardtsHBM.id("models/obj/entity/combat_drop_pod.obj"));
    private static final double MODEL_RADIUS = MODEL.maximumFaceRadius(0.0D, 0.0D, 0.0D);

    public LegacyCombatDropPodEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacyCombatDropPodEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        ResourceLocation texture = getTextureLocation(entity);
        var consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        if (!entity.landed()) {
            MODEL.renderAll(poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
        } else {
            // The source block renderer translates to block center + 1.25, then
            // applies its position-seeded tilt; landing stores that same origin.
            poseStack.translate(0.5D, 0.0D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees((float) entity.yawJitter()));
            poseStack.mulPose(Axis.XP.rotationDegrees((float) entity.pitchJitter()));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) entity.rollJitter()));
            MODEL.renderGroup("bomb", poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
            float hatchOne = entity.hatchOne();
            float hatchTwo = entity.hatchTwo();
            poseStack.pushPose();
            poseStack.translate(0.0D, hatchOne * 0.013D, hatchOne * 0.01D);
            poseStack.mulPose(Axis.XP.rotationDegrees(hatchOne));
            MODEL.renderGroup("hatch1", poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
            poseStack.popPose();
            poseStack.pushPose();
            poseStack.translate(0.0D, -hatchTwo * 0.013D, -hatchOne * 0.01D);
            poseStack.mulPose(Axis.XP.rotationDegrees(hatchTwo));
            MODEL.renderGroup("hatch2", poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(LegacyCombatDropPodEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        double hatchOne = Math.abs(entity.hatchOne());
        double hatchTwo = Math.abs(entity.hatchTwo());
        double hatchOneOffset = Math.hypot(hatchOne * 0.013D, hatchOne * 0.01D);
        double hatchTwoOffset = Math.hypot(hatchTwo * 0.013D, hatchOne * 0.01D);
        double hatchOffset = Math.max(hatchOneOffset, hatchTwoOffset);
        double renderRadius = MODEL_RADIUS + Math.sqrt(0.5D) + hatchOffset;
        var bounds = EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), renderRadius);
        return EntityRenderBounds.shouldRender(entity, bounds, frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyCombatDropPodEntity entity) {
        String color = switch (entity.color()) {
            case 1 -> "red";
            case 2 -> "yellow";
            default -> "white";
        };
        return ReinhardtsHBM.id("textures/models/bombs/combat_drop_pod." + color + ".png");
    }
}

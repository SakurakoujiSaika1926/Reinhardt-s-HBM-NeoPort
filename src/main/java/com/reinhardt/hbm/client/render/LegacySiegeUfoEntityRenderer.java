package com.reinhardt.hbm.client.render;

import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacySiegeUfoEntity;
import com.reinhardt.hbm.entity.SiegeTier;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Keeps RenderSiegeUFO's authored size, y offset, spin, and tier skin. */
public final class LegacySiegeUfoEntityRenderer extends EntityRenderer<LegacySiegeUfoEntity> {
    private static final EntityObjMesh MODEL = EntityObjMesh.load(
            ReinhardtsHBM.id("models/obj/entity/mini_ufo.obj"));
    private static final double VISUAL_RADIUS = MODEL.maximumFaceRadius(0.0D, 0.0D, 0.0D) + 0.25D;

    public LegacySiegeUfoEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacySiegeUfoEntity entity, float yaw, float partialTick,
                       com.mojang.blaze3d.vertex.PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.25D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 5.0F));
        if (entity.isDeadOrDying()) {
            poseStack.mulPose(Axis.XP.rotationDegrees((entity.deathTime + partialTick) * 3.5355F));
            poseStack.mulPose(Axis.ZP.rotationDegrees((entity.deathTime + partialTick) * 3.5355F));
        } else if (entity.hurtTime > 0) {
            float wobble = (float) Math.sin((entity.tickCount + partialTick) * 0.5D)
                    * (entity.hurtTime - partialTick);
            poseStack.mulPose(Axis.XP.rotationDegrees(wobble));
        }
        MODEL.renderAll(poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(entity))),
                packedLight, 0, 0xFFFFFFFF);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(LegacySiegeUfoEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        var bounds = EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), VISUAL_RADIUS);
        return EntityRenderBounds.shouldRender(entity, bounds, frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacySiegeUfoEntity entity) {
        SiegeTier tier = entity.tier();
        return ReinhardtsHBM.id("textures/entity/ufo_siege_" + tier.textureKey() + ".png");
    }
}

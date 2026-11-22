package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.BoxcarEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** Literal EntityBoxcar branch of RenderBoxcar, including its authored offset. */
public final class BoxcarEntityRenderer extends EntityRenderer<BoxcarEntity> {
    private static final ResourceLocation MODEL_LOCATION = ReinhardtsHBM.id("models/entity/boxcar.obj");
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/entity/boxcar.png");
    private static final EntityObjMesh MODEL = EntityObjMesh.load(MODEL_LOCATION);
    private static final AABB LOCAL_VISUAL_BOUNDS = buildLocalVisualBounds();

    public BoxcarEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(BoxcarEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.0D, -1.5D);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        MODEL.renderAll(poseStack, bufferSource.getBuffer(RenderType.entityCutout(TEXTURE)),
                packedLight, 0, 0xFFFFFFFF);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(BoxcarEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(entity,
                EntityRenderBounds.moveToEntity(LOCAL_VISUAL_BOUNDS, entity),
                frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(BoxcarEntity entity) {
        return TEXTURE;
    }

    private static AABB buildLocalVisualBounds() {
        PoseStack poseStack = new PoseStack();
        poseStack.translate(0.0D, 0.0D, -1.5D);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        EntityRenderBounds.FloatBuilder bounds = new EntityRenderBounds.FloatBuilder();
        MODEL.includeAllFacePositions(poseStack, bounds);
        return bounds.buildLocal();
    }
}

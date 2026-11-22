package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.ZirnoxDebrisEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;

import java.util.EnumMap;
import java.util.Map;

public final class ZirnoxDebrisEntityRenderer extends EntityRenderer<ZirnoxDebrisEntity> {
    private static final float DIAGONAL_AXIS = 0.5773502691896258F;
    private static final Map<ZirnoxDebrisEntity.DebrisType, EntityObjMesh> MESHES = createMeshes();
    private static final Map<ZirnoxDebrisEntity.DebrisType, ResourceLocation> TEXTURES = createTextures();
    private static final Map<ZirnoxDebrisEntity.DebrisType, Double> VISUAL_RADII = createVisualRadii();

    public ZirnoxDebrisEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.25F;
    }

    @Override
    public void render(ZirnoxDebrisEntity debris, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        ZirnoxDebrisEntity.DebrisType type = debris.debrisType();
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.125D, 0.0D);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f(
                (float) Math.toRadians(debris.getId() % 360), 0.0F, 1.0F, 0.0F)));
        float rot = debris.lastRot + (debris.rot - debris.lastRot) * partialTick;
        poseStack.mulPose(new Quaternionf(new AxisAngle4f(
                (float) Math.toRadians(rot), DIAGONAL_AXIS, DIAGONAL_AXIS, DIAGONAL_AXIS)));

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURES.get(type)));
        MESHES.get(type).renderAll(poseStack, consumer, packedLight, 0, 0xFFFFFFFF);
        poseStack.popPose();
        super.render(debris, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(ZirnoxDebrisEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        double radius = VISUAL_RADII.get(entity.debrisType());
        return EntityRenderBounds.shouldRender(entity,
                EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), radius),
                frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(ZirnoxDebrisEntity entity) {
        return TEXTURES.get(entity.debrisType());
    }

    static synchronized void invalidateBounds() {
        VISUAL_RADII.clear();
        VISUAL_RADII.putAll(createVisualRadii());
    }

    private static Map<ZirnoxDebrisEntity.DebrisType, EntityObjMesh> createMeshes() {
        Map<ZirnoxDebrisEntity.DebrisType, EntityObjMesh> meshes = new EnumMap<>(ZirnoxDebrisEntity.DebrisType.class);
        meshes.put(ZirnoxDebrisEntity.DebrisType.BLANK, mesh("models/zirnox/deb_blank.obj"));
        meshes.put(ZirnoxDebrisEntity.DebrisType.ELEMENT, mesh("models/zirnox/deb_element.obj"));
        meshes.put(ZirnoxDebrisEntity.DebrisType.SHRAPNEL, mesh("models/zirnox/deb_shrapnel.obj"));
        meshes.put(ZirnoxDebrisEntity.DebrisType.GRAPHITE, mesh("models/projectiles/deb_graphite.obj"));
        meshes.put(ZirnoxDebrisEntity.DebrisType.CONCRETE, mesh("models/zirnox/deb_concrete.obj"));
        meshes.put(ZirnoxDebrisEntity.DebrisType.EXCHANGER, mesh("models/zirnox/deb_exchanger.obj"));
        return meshes;
    }

    private static Map<ZirnoxDebrisEntity.DebrisType, ResourceLocation> createTextures() {
        Map<ZirnoxDebrisEntity.DebrisType, ResourceLocation> textures = new EnumMap<>(ZirnoxDebrisEntity.DebrisType.class);
        ResourceLocation zirnox = ReinhardtsHBM.id("textures/models/zirnox.png");
        textures.put(ZirnoxDebrisEntity.DebrisType.BLANK, zirnox);
        textures.put(ZirnoxDebrisEntity.DebrisType.ELEMENT,
                ReinhardtsHBM.id("textures/models/machines/zirnox_deb_element.png"));
        textures.put(ZirnoxDebrisEntity.DebrisType.SHRAPNEL, zirnox);
        textures.put(ZirnoxDebrisEntity.DebrisType.GRAPHITE,
                ReinhardtsHBM.id("textures/block/block_graphite.png"));
        textures.put(ZirnoxDebrisEntity.DebrisType.CONCRETE,
                ReinhardtsHBM.id("textures/models/zirnox_destroyed.png"));
        textures.put(ZirnoxDebrisEntity.DebrisType.EXCHANGER, zirnox);
        return textures;
    }

    private static Map<ZirnoxDebrisEntity.DebrisType, Double> createVisualRadii() {
        Map<ZirnoxDebrisEntity.DebrisType, Double> radii = new EnumMap<>(ZirnoxDebrisEntity.DebrisType.class);
        for (Map.Entry<ZirnoxDebrisEntity.DebrisType, EntityObjMesh> entry : MESHES.entrySet()) {
            radii.put(entry.getKey(), entry.getValue().maximumFaceRadius(0.0D, 0.0D, 0.0D) + 0.125D);
        }
        return radii;
    }

    private static EntityObjMesh mesh(String path) {
        return EntityObjMesh.load(ReinhardtsHBM.id(path));
    }
}

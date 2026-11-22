package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacySiegeCraftEntity;
import com.reinhardt.hbm.entity.SiegeTier;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Original 7-by-1 craft mesh, health-colored coils, spin, and lock-on beam. */
public final class LegacySiegeCraftEntityRenderer extends EntityRenderer<LegacySiegeCraftEntity> {
    private static final RenderType GLOW = RenderType.create(
            "reinhardtshbm_siege_craft_glow", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES, 4096, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.MAIN_TARGET)
                    .createCompositeState(false));
    private static final RenderType BEAM = RenderType.create(
            "reinhardtshbm_siege_craft_beam", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 4096, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.MAIN_TARGET)
                    .createCompositeState(false));
    private static final EntityObjMesh MODEL = EntityObjMesh.load(
            ReinhardtsHBM.id("models/obj/entity/siege_ufo.obj"));
    private static final double MODEL_RADIUS = MODEL.maximumFaceRadius(0.0D, 0.0D, 0.0D) + 0.5D;

    public LegacySiegeCraftEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacySiegeCraftEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.5D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 5.0F));
        if (entity.isDeadOrDying()) {
            float tilt = (entity.deathTime + partialTick) * 3.5355F;
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.mulPose(Axis.ZP.rotationDegrees(tilt));
        }
        ResourceLocation texture = getTextureLocation(entity);
        MODEL.renderGroup("UFO", poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture)),
                packedLight, 0, 0xFFFFFFFF);
        float health = entity.getHealth() / entity.getMaxHealth();
        int red = (int) (255.0F * (1.0F - health));
        int green = (int) (255.0F * health);
        MODEL.renderGroupPositionColorTriangles("Coils", poseStack,
                bufferSource.getBuffer(GLOW), 0xFF000000 | red << 16 | green << 8);
        if (entity.beamActive()) {
            Vec3 lock = entity.lockPosition().subtract(entity.position());
            renderBeam(poseStack, bufferSource.getBuffer(BEAM), lock,
                    (entity.tickCount + partialTick) * 0.15F);
        }
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void renderBeam(PoseStack poseStack, VertexConsumer consumer, Vec3 direction, float phase) {
        if (direction.lengthSqr() < 1.0E-6D) return;
        Vec3 axis = direction.normalize();
        Vec3 side = axis.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (side.lengthSqr() < 1.0E-6D) side = axis.cross(new Vec3(1.0D, 0.0D, 0.0D));
        side = side.normalize().scale(0.08D + Math.sin(phase) * 0.015D);
        Vec3 up = axis.cross(side).normalize().scale(side.length());
        Vec3 a = side.add(up);
        Vec3 b = side.subtract(up);
        Vec3 c = a.scale(-1.0D);
        Vec3 d = b.scale(-1.0D);
        float r = 0.25F + 0.15F * (float) Math.sin(phase);
        float g = 0.45F + 0.15F * (float) Math.cos(phase);
        quad(consumer, poseStack, Vec3.ZERO, a, direction, c, r, g, 1.0F);
        quad(consumer, poseStack, Vec3.ZERO, b, direction, d, r, g, 1.0F);
    }

    private static void quad(VertexConsumer consumer, PoseStack poseStack, Vec3 origin, Vec3 p1,
                             Vec3 end, Vec3 p2, float r, float g, float b) {
        vertex(consumer, poseStack, origin, r, g, b);
        vertex(consumer, poseStack, p1, r, g, b);
        vertex(consumer, poseStack, end.add(p1), r, g, b);
        vertex(consumer, poseStack, end, r, g, b);
        vertex(consumer, poseStack, origin, r, g, b);
        vertex(consumer, poseStack, end, r, g, b);
        vertex(consumer, poseStack, end.add(p2), r, g, b);
        vertex(consumer, poseStack, p2, r, g, b);
    }

    private static void vertex(VertexConsumer consumer, PoseStack poseStack, Vec3 point, float r, float g, float b) {
        consumer.addVertex(poseStack.last(), (float) point.x, (float) point.y, (float) point.z)
                .setColor(r, g, b, 0.85F);
    }

    @Override
    public boolean shouldRender(LegacySiegeCraftEntity entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        double centerY = entity.getY() + 0.5D;
        var modelBounds = EntityRenderBounds.radius(entity.getX(), centerY, entity.getZ(), MODEL_RADIUS);
        var renderBounds = modelBounds;
        if (entity.beamActive()) {
            double beamLength = entity.lockPosition().subtract(entity.position()).length();
            var beamBounds = EntityRenderBounds.radius(entity.getX(), centerY, entity.getZ(), beamLength + 0.12D);
            renderBounds = modelBounds.minmax(beamBounds);
        }
        return EntityRenderBounds.shouldRender(entity, renderBounds, modelBounds,
                frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacySiegeCraftEntity entity) {
        SiegeTier tier = entity.tier();
        return ReinhardtsHBM.id("textures/entity/siege_craft_" + tier.textureKey() + ".png");
    }
}

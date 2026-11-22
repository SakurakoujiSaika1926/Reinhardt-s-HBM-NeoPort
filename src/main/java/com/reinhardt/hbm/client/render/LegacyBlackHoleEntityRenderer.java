package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyBlackHoleEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Exact modern draw path for 1.7.10's {@code RenderBlackHole}.
 *
 * <p>The old renderer has three distinct variants: an ordinary black hole has
 * an orange accretion disc and opposing jets, while the raging variant has the
 * red vortex instead. They share the authored icosphere core. Keeping these
 * paths separate matters: rendering an ordinary black hole as a blue vortex
 * loses both its silhouette and the visual warning for the missile effect.</p>
 */
public final class LegacyBlackHoleEntityRenderer extends EntityRenderer<LegacyBlackHoleEntity> {
    private static final ResourceLocation CORE_MODEL =
            ReinhardtsHBM.id("models/entity/death_blast_sphere.obj");
    private static final ResourceLocation CORE_TEXTURE =
            ReinhardtsHBM.id("textures/models/blackhole.png");
    private static final ResourceLocation SWIRL_TEXTURE =
            ReinhardtsHBM.id("textures/entity/bhole.png");
    private static final ResourceLocation DISC_TEXTURE =
            ReinhardtsHBM.id("textures/entity/bhole_disc.png");
    private static final EntityObjMesh CORE_MESH = EntityObjMesh.load(CORE_MODEL);

    private static final RenderType CORE_TYPE = RenderType.entityTranslucentEmissive(CORE_TEXTURE);
    private static final RenderType DISC_TYPE = RenderType.entityTranslucentEmissive(DISC_TEXTURE);
    private static final RenderType SWIRL_TYPE = RenderType.entityTranslucentEmissive(SWIRL_TEXTURE);
    private static final RenderType ADDITIVE_DISC_TYPE = texturedAdditive(
            "reinhardtshbm_black_hole_disc_additive", DISC_TEXTURE);
    private static final RenderType ADDITIVE_SWIRL_TYPE = texturedAdditive(
            "reinhardtshbm_black_hole_swirl_additive", SWIRL_TEXTURE);
    private static final RenderType JET_TYPE = RenderType.create(
            "reinhardtshbm_black_hole_jet",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES,
            1536,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.MAIN_TARGET)
                    .createCompositeState(false));

    private static final int SEGMENTS = 16;
    private static final int DISC_STEPS = 15;
    private static final double JET_RADIUS = Math.sqrt(100.25D);

    public LegacyBlackHoleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(LegacyBlackHoleEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float size = Math.abs(entity.size());
        if (size <= 0.0F) {
            return;
        }

        poseStack.pushPose();
        renderCore(poseStack, bufferSource.getBuffer(CORE_TYPE), size);
        if (entity.isRaging()) {
            renderSwirl(entity, partialTick, poseStack,
                    bufferSource.getBuffer(SWIRL_TYPE), bufferSource.getBuffer(ADDITIVE_SWIRL_TYPE), size);
        } else {
            renderDisc(entity, partialTick, poseStack,
                    bufferSource.getBuffer(DISC_TYPE), bufferSource.getBuffer(ADDITIVE_DISC_TYPE), size);
        }
        renderJets(entity, poseStack, bufferSource.getBuffer(JET_TYPE), size);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(LegacyBlackHoleEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(
                entity, visualBounds(entity), frustum, cameraX, cameraY, cameraZ);
    }

    /**
     * The jet tips are (±0.5, ±10, ±0.5) before the two authored disc
     * rotations. Their Euclidean radius is {@link #JET_RADIUS}; every other
     * submitted primitive is smaller, and rotations preserve that radius.
     */
    private static AABB visualBounds(LegacyBlackHoleEntity entity) {
        // Two authored float quaternion transforms compose the jet pose.
        // gamma(64) bounds the complete float matrix/vector path, including
        // its final float-to-double conversion for the frustum test.
        double unitRoundoff = 0x1.0p-24;
        double gamma64 = 64.0D * unitRoundoff / (1.0D - 64.0D * unitRoundoff);
        double extent = Math.nextUp(Math.abs(entity.size()) * JET_RADIUS * (1.0D + gamma64));
        return EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), extent);
    }

    private static void renderCore(PoseStack poseStack, VertexConsumer consumer, float size) {
        poseStack.pushPose();
        poseStack.scale(size, size, size);
        CORE_MESH.renderAll(poseStack, consumer, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        poseStack.popPose();
    }

    /** Literal {@code RenderBlackHole.renderDisc}: 15 separately rotating rings. */
    private static void renderDisc(LegacyBlackHoleEntity entity, float partialTick, PoseStack poseStack,
                                   VertexConsumer normal, VertexConsumer additive, float size) {
        poseStack.pushPose();
        orientDisc(entity, poseStack);
        for (int step = 0; step < DISC_STEPS; step++) {
            poseStack.pushPose();
            float degrees = -((entity.tickCount + partialTick % 360.0F)
                    * (float) Math.pow(step + 1, 1.25D));
            poseStack.mulPose(Axis.YP.rotationDegrees(degrees));
            float innerRadius = (3.0F - step * 0.175F) * size;
            int[] color = discColor(step);
            renderRing(poseStack, normal, innerRadius, innerRadius * 2.0F,
                    color[0], color[1], color[2], 255, color[0], color[1], color[2], 0,
                    0.25F, 0.5F);
            renderRing(poseStack, additive, innerRadius, innerRadius * 2.0F,
                    255, 255, 255, 191, 255, 255, 255, 0, 0.25F, 0.5F);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** Literal {@code RenderBlackHole.renderSwirl}: solid centre, then a fade to radius six. */
    private static void renderSwirl(LegacyBlackHoleEntity entity, float partialTick, PoseStack poseStack,
                                    VertexConsumer normal, VertexConsumer additive, float size) {
        poseStack.pushPose();
        orientDisc(entity, poseStack);
        poseStack.mulPose(Axis.YP.rotationDegrees(-(entity.tickCount + partialTick % 360.0F) * 5.0F));

        int red = 0xE8;
        int green = 0x39;
        int blue = 0x0D;
        float centre = 0.9F * size;
        float innerEdge = 3.0F * size;
        float outerEdge = 6.0F * size;

        renderRing(poseStack, normal, centre, innerEdge,
                0, 0, 0, 255, red, green, blue, 255, 0.25F / 3.0F, 0.25F);
        renderRing(poseStack, additive, centre, innerEdge,
                0, 0, 0, 255, 255, 255, 255, 64, 0.25F / 3.0F, 0.25F);
        renderRing(poseStack, normal, innerEdge, outerEdge,
                red, green, blue, 255, red, green, blue, 0, 0.25F, 0.5F);
        renderRing(poseStack, additive, innerEdge, outerEdge,
                255, 255, 255, 64, 255, 255, 255, 0, 0.25F, 0.5F);
        poseStack.popPose();
    }

    /** Literal {@code RenderBlackHole.renderJets}: two white, additive cone fans. */
    private static void renderJets(LegacyBlackHoleEntity entity, PoseStack poseStack,
                                   VertexConsumer consumer, float size) {
        poseStack.pushPose();
        orientDisc(entity, poseStack);
        PoseStack.Pose pose = poseStack.last();
        for (int direction : new int[]{-1, 1}) {
            for (int segment = 0; segment < 12; segment++) {
                double angle = Math.PI / 6.0D * -direction * segment;
                double nextAngle = Math.PI / 6.0D * -direction * (segment + 1);
                consumer.addVertex(pose, 0.0F, 0.0F, 0.0F).setColor(255, 255, 255, 89);
                consumer.addVertex(pose, (float) (Math.cos(angle) * 0.5D * size), 10.0F * direction * size,
                        (float) (Math.sin(angle) * 0.5D * size)).setColor(255, 255, 255, 0);
                consumer.addVertex(pose, (float) (Math.cos(nextAngle) * 0.5D * size), 10.0F * direction * size,
                        (float) (Math.sin(nextAngle) * 0.5D * size)).setColor(255, 255, 255, 0);
            }
        }
        poseStack.popPose();
    }

    private static void orientDisc(LegacyBlackHoleEntity entity, PoseStack poseStack) {
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getId() % 90 - 45));
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getId() % 360));
    }

    private static void renderRing(PoseStack poseStack, VertexConsumer consumer,
                                   float innerRadius, float outerRadius,
                                   int innerRed, int innerGreen, int innerBlue, int innerAlpha,
                                   int outerRed, int outerGreen, int outerBlue, int outerAlpha,
                                   float innerUvRadius, float outerUvRadius) {
        PoseStack.Pose pose = poseStack.last();
        for (int segment = 0; segment < SEGMENTS; segment++) {
            float angle = (float) (Math.PI * 2.0D * segment / SEGMENTS);
            float nextAngle = (float) (Math.PI * 2.0D * (segment + 1) / SEGMENTS);
            float x0 = Mth.cos(angle);
            float z0 = Mth.sin(angle);
            float x1 = Mth.cos(nextAngle);
            float z1 = Mth.sin(nextAngle);
            vertex(consumer, pose, x0 * innerRadius, 0.0F, z0 * innerRadius,
                    0.5F + x0 * innerUvRadius, 0.5F + z0 * innerUvRadius,
                    innerRed, innerGreen, innerBlue, innerAlpha);
            vertex(consumer, pose, x0 * outerRadius, 0.0F, z0 * outerRadius,
                    0.5F + x0 * outerUvRadius, 0.5F + z0 * outerUvRadius,
                    outerRed, outerGreen, outerBlue, outerAlpha);
            vertex(consumer, pose, x1 * outerRadius, 0.0F, z1 * outerRadius,
                    0.5F + x1 * outerUvRadius, 0.5F + z1 * outerUvRadius,
                    outerRed, outerGreen, outerBlue, outerAlpha);
            vertex(consumer, pose, x1 * innerRadius, 0.0F, z1 * innerRadius,
                    0.5F + x1 * innerUvRadius, 0.5F + z1 * innerUvRadius,
                    innerRed, innerGreen, innerBlue, innerAlpha);
        }
    }

    private static int[] discColor(int iteration) {
        if (iteration < 5) {
            return new int[]{255, Math.round((0.125F + iteration * 0.1F) * 255.0F), 0};
        }
        if (iteration == 5) {
            return new int[]{255, 255, 0};
        }
        int step = iteration - 6;
        return new int[]{
                clampByte((1.0F - step / 9.0F) * 255.0F),
                clampByte((1.0F - step / 9.0F) * 255.0F),
                clampByte(step / 5.0F * 255.0F)
        };
    }

    private static RenderType texturedAdditive(String name, ResourceLocation texture) {
        return RenderType.create(
                name,
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1536,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                        .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .setOutputState(RenderStateShard.MAIN_TARGET)
                        .createCompositeState(false));
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               int red, int green, int blue, int alpha) {
        consumer.addVertex(pose, x, y, z)
                .setColor(clampByte(red), clampByte(green), clampByte(blue), clampByte(alpha))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private static int clampByte(float value) {
        return Mth.clamp(Math.round(value), 0, 255);
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyBlackHoleEntity entity) {
        return CORE_TEXTURE;
    }
}

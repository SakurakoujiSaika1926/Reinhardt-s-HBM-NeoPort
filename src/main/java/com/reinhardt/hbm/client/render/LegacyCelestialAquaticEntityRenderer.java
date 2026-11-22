package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyDepthSquidEntity;
import com.reinhardt.hbm.entity.LegacyScrapFishEntity;
import com.reinhardt.hbm.entity.LegacyScutterfishEntity;
import com.reinhardt.hbm.entity.LegacyScuttlecrabEntity;
import com.reinhardt.hbm.entity.LegacySifterEelEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Source OBJ renderer shared by Laythe's five water-creature entity ids.
 *
 * <p>The meshes, per-variant texture selection, transforms and every animated
 * OBJ group are copied from the space branch rather than substituting vanilla
 * fish/squid models.  This deliberately stays a direct OBJ renderer: the
 * source models use independently-authored groups, not a skeletal hierarchy.</p>
 */
public final class LegacyCelestialAquaticEntityRenderer<T extends LivingEntity> extends EntityRenderer<T> {
    public enum Kind {
        SCUTTERFISH("scutterfish", 3.0078125D),
        SCUTTLECRAB("scuttlecrab", 3.0078125D + 2.0D * Math.sqrt(0.125D * 0.125D + 0.5625D * 0.5625D + 0.3125D * 0.3125D)),
        DEPTH_SQUID("depthsquid", 2.5078125D + 1.8D),
        SCRAPFISH("scrapfish", 3.0078125D + 0.625D),
        SIFTER_EEL("siftereel", 3.0078125D + 1.0D);

        private final EntityObjMesh mesh;
        private final double visualRadius;

        Kind(String meshName, double maximumPivotTranslation) {
            mesh = EntityObjMesh.load(ReinhardtsHBM.id("models/obj/entity/" + meshName + ".obj"));
            // The authored outer body yaw preserves distance. The additive
            // term is the exact sum of the root translations and the largest
            // legal animated pivot excursion for this source model.
            double unitRoundoff = 0x1.0p-24;
            double gamma128 = 128.0D * unitRoundoff / (1.0D - 128.0D * unitRoundoff);
            visualRadius = Math.nextUp((mesh.maximumFaceRadius(0.0D, 0.0D, 0.0D)
                    + maximumPivotTranslation) * (1.0D + gamma128));
        }
    }

    private final Kind kind;

    public LegacyCelestialAquaticEntityRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context);
        this.kind = kind;
        shadowRadius = kind == Kind.SCUTTERFISH ? 0.3F : 0.5F;
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        // RenderLivingBase's rotation/normalisation before the source model.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0D, -1.5078125D, 0.0D);

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture(entity)));
        if (kind == Kind.DEPTH_SQUID) {
            // ModelDepthSquid placed the authored mesh one block above the
            // RenderLiving origin; all other source models used this pair.
            poseStack.translate(0.0D, 1.0D, 0.0D);
        } else {
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
            poseStack.translate(0.0D, -1.5D, 0.0D);
        }

        float limbSwing = entity.walkAnimation.position(partialTick);
        float headYaw = Mth.wrapDegrees(Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot) - bodyYaw);
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        switch (kind) {
            case SCUTTERFISH -> renderScutter(limbSwing, headYaw, pitch, poseStack, consumer, packedLight);
            case SCUTTLECRAB -> renderCrab(limbSwing, headYaw, pitch, poseStack, consumer, packedLight);
            case DEPTH_SQUID -> renderDepthSquid((LegacyDepthSquidEntity) entity, limbSwing, partialTick,
                    poseStack, consumer, packedLight);
            case SCRAPFISH -> renderScrapFish(limbSwing, headYaw, pitch, poseStack, consumer, packedLight);
            case SIFTER_EEL -> renderSifterEel(limbSwing, headYaw, pitch, poseStack, consumer, packedLight);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(T entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(
                entity, visualBounds(entity), frustum, cameraX, cameraY, cameraZ);
    }

    private AABB visualBounds(T entity) {
        return EntityRenderBounds.radius(entity.getX(), entity.getY(), entity.getZ(), kind.visualRadius);
    }

    /** Exact ModelScutter group transforms. */
    private void renderScutter(float swing, float headYaw, float pitch, PoseStack pose,
                               VertexConsumer consumer, int light) {
        double cy0 = wave(swing, 0.0D);
        double cy1 = wave(swing, 0.2D);
        double cy2 = wave(swing, 0.4D);
        double cy3 = wave(swing, 0.6D);
        part("body", pose, consumer, light);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(headYaw));
        part("head", pose, consumer, light);
        pose.popPose();
        rotatePart("leftfin1", Axis.ZP, cy0 * 20.0D, pose, consumer, light);
        rotatePart("rightfin1", Axis.ZP, -cy0 * 20.0D, pose, consumer, light);
        rotatePart("leftfin2", Axis.ZP, cy1 * 20.0D, pose, consumer, light);
        rotatePart("rightfin2", Axis.ZP, -cy1 * 20.0D, pose, consumer, light);
        rotatePart("leftfin3", Axis.ZP, cy2 * 20.0D, pose, consumer, light);
        rotatePart("rightfin3", Axis.ZP, -cy2 * 20.0D, pose, consumer, light);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees((float) (cy1 * 10.0D)));
        pose.mulPose(Axis.XP.rotationDegrees((float) (-cy2 * 5.0D)));
        part("tailmeat", pose, consumer, light);
        pose.mulPose(Axis.XP.rotationDegrees((float) (-cy3 * 5.0D)));
        part("tailthin", pose, consumer, light);
        pose.popPose();
    }

    /** Exact ModelSifterEel group transforms. */
    private void renderSifterEel(float swing, float headYaw, float pitch, PoseStack pose,
                                 VertexConsumer consumer, int light) {
        double cy0 = wave(swing, 0.0D);
        double cy1 = wave(swing, 0.2D);
        double cy2 = wave(swing, 0.4D);
        double cy3 = wave(swing, 0.6D);
        double cy4 = wave(swing, 0.9D);
        double cy5 = wave(swing, 1.2D);
        double cy6 = wave(swing, 1.5D);
        double cy7 = wave(swing, 1.9D);
        pose.pushPose();
        pose.translate(0.0D, 0.0D, -0.5D);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(headYaw));
        pose.translate(0.0D, 0.0D, 0.5D);
        part("Head", pose, consumer, light);
        part("Jaw", pose, consumer, light);
        pose.popPose();
        rotatePart("FinL", Axis.XP, cy0 * 20.0D, pose, consumer, light);
        rotatePart("FinR", Axis.XP, -cy0 * 20.0D, pose, consumer, light);
        pose.pushPose();
        part("Body1", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (cy1 * 10.0D)));
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy2 * 2.0D)));
        part("Dorsal1", pose, consumer, light);
        part("Body2", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy3 * 2.0D)));
        part("Dorsal2", pose, consumer, light);
        part("Dorsal3", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy4 * 6.0D)));
        part("Body3", pose, consumer, light);
        part("Ventral1", pose, consumer, light);
        part("Ventral2", pose, consumer, light);
        part("Ventral3", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy5 * 4.0D)));
        part("Dorsal4", pose, consumer, light);
        part("Ventral4", pose, consumer, light);
        part("Body4", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy6 * 6.0D)));
        part("Body5", pose, consumer, light);
        part("Body6", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy7 * 5.0D)));
        part("Tail", pose, consumer, light);
        pose.popPose();
    }

    /** Exact ModelScrapFish group transforms. */
    private void renderScrapFish(float swing, float headYaw, float pitch, PoseStack pose,
                                 VertexConsumer consumer, int light) {
        double cy0 = wave(swing, 0.0D);
        double cy1 = wave(swing, 0.2D);
        double cy2 = wave(swing, 0.4D);
        double cy3 = wave(swing, 0.6D);
        double cy4 = wave(swing, 0.8D);
        double cy5 = wave(swing, 1.0D);
        part("Body", pose, consumer, light);
        pose.pushPose();
        pose.translate(0.0D, 0.0D, -0.3125D);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(headYaw));
        pose.translate(0.0D, 0.0D, 0.3125D);
        part("Head", pose, consumer, light);
        pose.popPose();
        rotatePart("FinL", Axis.XP, cy0 * 20.0D, pose, consumer, light);
        rotatePart("FinR", Axis.XP, -cy0 * 20.0D, pose, consumer, light);
        rotatePart("VentralFL", Axis.XP, cy1 * 20.0D, pose, consumer, light);
        rotatePart("VentralFR", Axis.XP, -cy1 * 20.0D, pose, consumer, light);
        rotatePart("VentralBL", Axis.XP, cy2 * 20.0D, pose, consumer, light);
        rotatePart("VentralBR", Axis.XP, -cy2 * 20.0D, pose, consumer, light);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees((float) (cy3 * 10.0D)));
        part("Dorsal", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (cy4 * 6.0D)));
        part("Tail", pose, consumer, light);
        pose.mulPose(Axis.YP.rotationDegrees((float) (cy5 * 4.0D)));
        part("TailFin", pose, consumer, light);
        pose.popPose();
    }

    /** Exact ModelScuttlecrab group transforms. */
    private void renderCrab(float swing, float headYaw, float pitch, PoseStack pose,
                            VertexConsumer consumer, int light) {
        double cy0 = wave(swing * 6.0F, 0.0D);
        double cy1 = wave(swing * 6.0F, 0.4D);
        double cy2 = wave(swing * 6.0F, 0.8D);
        double cy3 = wave(swing * 6.0F, 1.2D);
        double cy4 = wave(swing * 6.0F, 1.6D);
        part("Body", pose, consumer, light);
        eye("EyeL", -0.125D, headYaw, pitch, pose, consumer, light);
        eye("EyeR", 0.125D, headYaw, pitch, pose, consumer, light);
        part("ClawL", pose, consumer, light);
        part("ClawR", pose, consumer, light);
        rotatePart("LegL1", Axis.ZP, cy0 * 8.0D, pose, consumer, light);
        rotatePart("LegL2", Axis.ZP, cy1 * 8.0D, pose, consumer, light);
        rotatePart("LegL3", Axis.ZP, cy2 * 8.0D, pose, consumer, light);
        rotatePart("LegL4", Axis.ZP, cy3 * 8.0D, pose, consumer, light);
        rotatePart("LegR1", Axis.ZP, -cy1 * 8.0D, pose, consumer, light);
        rotatePart("LegR2", Axis.ZP, -cy2 * 8.0D, pose, consumer, light);
        rotatePart("LegR3", Axis.ZP, -cy3 * 8.0D, pose, consumer, light);
        rotatePart("LegR4", Axis.ZP, -cy4 * 8.0D, pose, consumer, light);
    }

    /** Exact ModelDepthSquid group transforms using its inherited squid state. */
    private void renderDepthSquid(LegacyDepthSquidEntity squid, float swing, float partialTick, PoseStack pose,
                                  VertexConsumer consumer, int light) {
        double cy0 = wave(swing, 0.0D);
        double cy1 = wave(swing, 0.4D);
        float tentacleAngle = Mth.lerp(partialTick, squid.oldTentacleAngle, squid.tentacleAngle);
        float squidPitch = Mth.lerp(partialTick, squid.xBodyRotO, squid.xBodyRot);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(squidPitch));
        part("Body", pose, consumer, light);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees((float) (cy1 * 20.0D)));
        pose.mulPose(Axis.YP.rotationDegrees((float) (cy0 * 10.0D)));
        part("FinL", pose, consumer, light);
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees((float) (cy1 * 20.0D)));
        pose.mulPose(Axis.YP.rotationDegrees((float) (-cy0 * 10.0D)));
        part("FinR", pose, consumer, light);
        pose.popPose();
        for (int index = 0; index < 8; index++) {
            pose.pushPose();
            pose.translate(0.0D, -0.9D, 0.0D);
            pose.mulPose(Axis.YP.rotationDegrees(index * -45.0F));
            pose.mulPose(Axis.XP.rotationDegrees(tentacleAngle * Mth.RAD_TO_DEG));
            pose.translate(0.0D, 0.9D, 0.0D);
            part("T0", pose, consumer, light);
            pose.popPose();
        }
        pose.popPose();
    }

    private void eye(String name, double x, float headYaw, float pitch, PoseStack pose,
                     VertexConsumer consumer, int light) {
        pose.pushPose();
        pose.translate(x, 0.5625D, -0.3125D);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.YP.rotationDegrees(headYaw));
        pose.translate(-x, -0.5625D, 0.3125D);
        part(name, pose, consumer, light);
        pose.popPose();
    }

    private void rotatePart(String name, Axis axis, double degrees, PoseStack pose,
                            VertexConsumer consumer, int light) {
        pose.pushPose();
        pose.mulPose(axis.rotationDegrees((float) degrees));
        part(name, pose, consumer, light);
        pose.popPose();
    }

    private void part(String name, PoseStack pose, VertexConsumer consumer, int light) {
        kind.mesh.renderGroup(name, pose, consumer, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }

    private static double wave(float swing, double phasePi) {
        return Math.sin(swing % (Math.PI * 2.0D) - Math.PI * phasePi);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture(entity);
    }

    private static ResourceLocation texture(LivingEntity entity) {
        if (entity instanceof LegacyScutterfishEntity) {
            return ReinhardtsHBM.id("textures/entity/scutterfish.png");
        }
        if (entity instanceof LegacyScuttlecrabEntity crab) {
            return ReinhardtsHBM.id("textures/entity/scuttlecrab_"
                    + crab.getVariant().name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }
        if (entity instanceof LegacyDepthSquidEntity squid) {
            return ReinhardtsHBM.id("textures/entity/depthsquid_"
                    + squid.getVariant().name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }
        if (entity instanceof LegacyScrapFishEntity fish) {
            return ReinhardtsHBM.id("textures/entity/scrapfish_"
                    + fish.getVariant().name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }
        if (entity instanceof LegacySifterEelEntity eel) {
            return ReinhardtsHBM.id("textures/entity/siftereel_"
                    + eel.getVariant().name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }
        throw new IllegalArgumentException("Unexpected celestial aquatic entity: " + entity.getType());
    }
}
